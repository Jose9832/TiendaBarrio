package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.AbonoRequest;
import org.surta.backend.dto.request.LoginRequest;
import org.surta.backend.dto.response.MovimientoFiadoResponse;
import org.surta.backend.exception.AutorizacionRequeridaException;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.MovimientoFiadoMapper;
import org.surta.backend.repository.ClienteRepository;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.repository.TurnoCajaRepository;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.service.AuthService;
import org.surta.backend.service.FiadoService;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FiadoServiceImpl implements FiadoService {

    private final ClienteRepository clientes;
    private final MovimientoFiadoRepository movimientos;
    private final UsuarioRepository usuarios;
    private final TurnoCajaRepository turnos;
    private final AuthService authService;

    @Value("${pos.fiado.dias-mora:30}")
    private long diasMora;

    @Override
    @Transactional
    public void cargar(UUID clienteId, UUID ventaId, long monto, UUID vendedorId, LoginRequest autorizacion) {
        // Bloqueo: dos cajas fiándole al mismo vecino a la vez no pasan el límite entre las dos.
        Cliente c = clientes.findByIdForUpdate(clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cliente", clienteId));
        if (c.isBloqueado()) throw new ReglaNegocioException(c.getNombre() + " tiene el fiado bloqueado");

        Instant ahora = Instant.now();
        EstadoFiado e = EstadoFiado.calcular(movimientos.findByClienteIdOrderByFechaAsc(clienteId), ahora);

        String motivo = null;
        if (e.saldo() + monto > c.getLimiteFiado())
            motivo = "El fiado pasa el límite de " + c.getNombre() + " (debe $" + e.saldo()
                    + ", límite $" + c.getLimiteFiado() + ")";
        else if (e.atrasado(diasMora))
            motivo = c.getNombre() + " lleva " + e.diasSinAbonar() + " días sin abonar";

        UUID autorizadoPor = null;
        if (motivo != null) autorizadoPor = autorizar(vendedorId, autorizacion, motivo);

        movimientos.save(new MovimientoFiado(UUID.randomUUID(), clienteId, TipoMovimientoFiado.CARGO, monto, null,
                ventaId, vendedorId, autorizadoPor, ahora, null));
    }

    /** El dueño vendiendo se autoriza a sí mismo; un cajero necesita la clave del dueño. */
    private UUID autorizar(UUID vendedorId, LoginRequest autorizacion, String motivo) {
        if (usuarios.findById(vendedorId).map(Usuario::esDueno).orElse(false)) return vendedorId;
        if (autorizacion == null) throw new AutorizacionRequeridaException(motivo + ". Necesita autorización del dueño");
        return authService.verificarDueno(autorizacion);
    }

    @Override
    @Transactional
    public void revertir(UUID ventaId, UUID usuarioId) {
        Instant ahora = Instant.now();
        for (MovimientoFiado cargo : movimientos.findByVentaIdAndTipo(ventaId, TipoMovimientoFiado.CARGO)) {
            clientes.findByIdForUpdate(cargo.getClienteId()); // bloqueo: el saldo no cambia mientras se revierte
            // Solo se devuelve lo que aún debe: no existe «saldo a favor». Si ya abonó parte, esa plata
            // la devuelve el dueño aparte (p. ej. con una salida de caja).
            long saldo = movimientos.saldo(cargo.getClienteId());
            long reverso = Math.min(cargo.getMonto(), Math.max(0, saldo));
            if (reverso == 0) continue;
            String nota = reverso == cargo.getMonto() ? "Anulación de la venta"
                    : "Anulación de la venta: ya había abonado $" + (cargo.getMonto() - reverso) + ", devolvérselo aparte";
            // ABONO sin medio: devuelve la deuda pero no cuenta como abono del vecino ni entra a caja.
            movimientos.save(new MovimientoFiado(UUID.randomUUID(), cargo.getClienteId(), TipoMovimientoFiado.ABONO,
                    reverso, null, ventaId, usuarioId, null, ahora, nota));
        }
    }

    @Override
    @Transactional
    public MovimientoFiadoResponse abonar(UUID clienteId, UUID usuarioId, AbonoRequest request) {
        var existente = movimientos.findById(request.id());
        if (existente.isPresent()) return MovimientoFiadoMapper.toResponse(existente.get());

        if (request.medio() == MedioPago.FIADO) throw new ReglaNegocioException("Un abono no se puede pagar con fiado");
        // El efectivo entra al cajón: sin caja abierta no cuadraría el cierre. Se bloquea el turno
        // antes que al vecino, en el mismo orden que la venta fiada, para que no se esperen entre sí.
        if (request.medio() == MedioPago.EFECTIVO && turnos.findAbiertoForUpdate().isEmpty())
            throw new ReglaNegocioException("Para recibir un abono en efectivo hay que abrir la caja");
        Cliente c = clientes.findByIdForUpdate(clienteId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cliente", clienteId));
        long saldo = movimientos.saldo(clienteId);
        if (request.monto() > saldo)
            throw new ReglaNegocioException(c.getNombre() + " debe $" + saldo + "; el abono no puede ser mayor");

        MovimientoFiado abono = new MovimientoFiado(request.id(), clienteId, TipoMovimientoFiado.ABONO,
                request.monto(), request.medio().name(), null, usuarioId, null, Instant.now(), request.nota());
        return MovimientoFiadoMapper.toResponse(movimientos.save(abono));
    }

    @Override
    public List<MovimientoFiadoResponse> movimientos(UUID clienteId) {
        if (!clientes.existsById(clienteId)) throw new RecursoNoEncontradoException("Cliente", clienteId);
        return movimientos.findByClienteIdOrderByFechaDesc(clienteId).stream()
                .map(MovimientoFiadoMapper::toResponse).toList();
    }
}
