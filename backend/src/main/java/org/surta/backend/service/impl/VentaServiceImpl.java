package org.surta.backend.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.surta.backend.security.UsuarioActual;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.VentaMapper;
import org.surta.backend.repository.*;
import org.surta.backend.service.FiadoService;
import org.surta.backend.service.VentaService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VentaServiceImpl implements VentaService {

    private final VentaRepository ventas;
    private final ProductoRepository productos;
    private final TurnoCajaRepository turnos;
    private final UsuarioRepository usuarios;
    private final MovimientoInventarioRepository movimientos;
    private final FiadoService fiadoService;
    private final ClienteRepository clientes;

    /** Múltiplo al que se redondea el total hacia abajo (0 o 1 = sin redondeo). */
    @Value("${pos.zona:America/Bogota}")
    private String zona;

    @Value("${pos.redondeo:50}")
    private long redondeoA;

    @Override
    @Transactional
    public VentaResponse registrar(UUID usuarioId, VentaRequest request) {
        var existente = ventas.findById(request.id());
        if (existente.isPresent()) return VentaMapper.toResponse(existente.get());

        // Bloquea el turno: si se está cerrando, espera y luego ya no lo encuentra abierto.
        TurnoCaja turno = turnos.findAbiertoForUpdate()
                .orElseThrow(() -> new ReglaNegocioException("No se puede vender sin abrir la caja"));
        // Cualquier venta puede ir a nombre de un cliente (para su historial); el fiado lo exige.
        if (request.clienteId() != null && !clientes.existsById(request.clienteId()))
            throw new RecursoNoEncontradoException("Cliente", request.clienteId());

        Instant ahora = Instant.now();
        Venta venta = new Venta();
        venta.setId(request.id());
        venta.setFecha(ahora);
        venta.setUsuarioId(usuarioId);
        venta.setTurnoCajaId(turno.getId());

        long subtotal = 0;
        for (VentaRequest.Linea l : request.lineas()) {
            // Bloqueo: dos cajas vendiendo el mismo producto no se pisan.
            Producto p = productos.findByIdForUpdate(l.productoId())
                    .filter(Producto::isActivo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Producto", l.productoId()));
            // El precio lo pone el backend; solo en «Varios» (precio libre) lo escribe la caja.
            if (p.isPrecioLibre() && l.precioUnitario() == null)
                throw new ReglaNegocioException("Escriba el precio de «" + p.getNombre() + "»");
            if (!p.isPrecioLibre() && (l.precioUnitario() != null || l.descripcion() != null))
                throw new ReglaNegocioException("El precio de «" + p.getNombre() + "» no se puede cambiar en la venta");
            boolean empaque = l.modalidadOUnidad() == ModalidadVenta.EMPAQUE;
            if (empaque && !p.isPermiteMenudeo())
                throw new ReglaNegocioException("«" + p.getNombre() + "» no se vende por empaque");
            if (empaque && l.cantidad().stripTrailingZeros().scale() > 0)
                throw new ReglaNegocioException("Los empaques se venden completos: la cantidad debe ser entera");
            if (!empaque && !p.isPrecioLibre() && p.getUnidad() == UnidadMedida.UND
                    && l.cantidad().stripTrailingZeros().scale() > 0)
                throw new ReglaNegocioException("«" + p.getNombre() + "» se vende por unidades: la cantidad debe ser entera");
            // Con empaque: precio y costo son del empaque, y al inventario salen todas sus unidades.
            int porEmpaque = empaque ? p.getUnidadesPorEmpaque() : 1;
            long precio = p.isPrecioLibre() ? l.precioUnitario() : empaque ? p.getPrecioEmpaque() : p.getPrecioVenta();
            long costo = p.costoParaCantidad(BigDecimal.valueOf(porEmpaque));
            BigDecimal unidades = l.cantidad().multiply(BigDecimal.valueOf(porEmpaque));
            long sub = l.cantidad().multiply(BigDecimal.valueOf(precio))
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();

            DetalleVenta d = new DetalleVenta();
            d.setId(UUID.randomUUID());
            d.setProductoId(p.getId());
            d.setDescripcion(l.descripcion() == null || l.descripcion().isBlank() ? null : l.descripcion().trim());
            d.setCantidad(l.cantidad());
            d.setPrecioUnitario(precio);
            d.setCostoUnitario(costo);
            d.setSubtotal(sub);
            d.setModalidad(l.modalidadOUnidad());
            if (empaque) {
                d.setUnidadesPorEmpaque(porEmpaque);
                d.setNombreEmpaque(p.getNombreEmpaque());
            }
            venta.agregarDetalle(d);
            subtotal += sub;

            // Se puede vender sin stock: el stock queda negativo. «Varios» no lleva inventario.
            if (!p.isPrecioLibre())
                movimientos.save(movimiento(p.getId(), usuarioId, TipoMovimiento.VENTA, unidades.negate(),
                        p.getCosto(), ahora, "venta:" + venta.getId()));
        }

        long total = redondeoA > 1 ? subtotal - subtotal % redondeoA : subtotal;
        // Redondear hacia abajo dejaría en $0 una venta pequeña, que no se podría cobrar: se cobra el mínimo.
        if (total == 0 && subtotal > 0) total = redondeoA;
        venta.setSubtotal(subtotal);
        venta.setRedondeo(total - subtotal);
        venta.setTotal(total);

        long pagado = 0;
        long fiado = 0;
        for (VentaRequest.PagoRequest pr : request.pagos()) {
            if (pr.medio() == MedioPago.FIADO) {
                if (request.clienteId() == null) throw new ReglaNegocioException("Para fiar hay que elegir el vecino");
                if (fiado > 0) throw new ReglaNegocioException("Solo puede haber un pago con fiado por venta");
                fiado = pr.monto();
            }
            Pago pago = new Pago();
            pago.setId(UUID.randomUUID());
            pago.setMedio(pr.medio());
            pago.setMonto(pr.monto());
            if (pr.medio() == MedioPago.EFECTIVO) {
                long recibido = pr.recibido() == null ? pr.monto() : pr.recibido();
                if (recibido < pr.monto()) throw new ReglaNegocioException("El efectivo recibido no alcanza");
                pago.setRecibido(recibido);
                pago.setCambio(recibido - pr.monto());
            }
            venta.agregarPago(pago);
            pagado += pr.monto();
        }
        if (pagado != total)
            throw new ReglaNegocioException("Los pagos ($" + pagado + ") no cuadran con el total ($" + total + ")");

        venta.setClienteId(request.clienteId());
        Venta guardada = ventas.save(venta);
        // Después de guardar (el cargo apunta a la venta); si no se autoriza, la transacción deshace todo.
        if (fiado > 0) fiadoService.cargar(request.clienteId(), venta.getId(), fiado, usuarioId, request.autorizacion());
        return VentaMapper.toResponse(guardada);
    }

    @Override
    public VentaResponse obtener(UUID id) {
        return VentaMapper.toResponse(buscarEntidad(id));
    }

    @Override
    public List<VentaResponse> delDia(LocalDate fecha) {
        ZoneId z = ZoneId.of(zona);
        Instant desde = fecha.atStartOfDay(z).toInstant();
        // Between incluye los dos extremos: se corta un microsegundo antes de la medianoche siguiente.
        Instant hasta = fecha.plusDays(1).atStartOfDay(z).toInstant().minus(1, ChronoUnit.MICROS);
        return ventas.findByFechaBetweenOrderByFechaDesc(desde, hasta).stream().map(VentaMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public VentaResponse anular(UUID usuarioId, UUID ventaId, AnularVentaRequest request) {
        Usuario u = usuarios.findById(usuarioId).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", usuarioId));
        if (!u.esDueno()) throw new ReglaNegocioException("Solo el dueño puede anular ventas");

        // Bloqueo: una segunda anulación simultánea espera y luego ve la venta ya anulada.
        Venta v = ventas.findByIdForUpdate(ventaId).orElseThrow(() -> new RecursoNoEncontradoException("Venta", ventaId));
        if (v.getEstado() == EstadoVenta.ANULADA) throw new ReglaNegocioException("La venta ya está anulada");

        Instant ahora = Instant.now();
        v.anular(usuarioId, request.motivo(), ahora);
        // Devuelve exactamente lo que movió la venta («Varios» no movió inventario, así que no se devuelve nada).
        for (MovimientoInventario m : movimientos.findByReferencia("venta:" + v.getId())) {
            movimientos.save(movimiento(m.getProductoId(), usuarioId, TipoMovimiento.AJUSTE, m.getCantidad().negate(),
                    null, ahora, "anulacion:" + v.getId()));
        }
        fiadoService.revertir(v.getId(), usuarioId);
        log.info("auditoria accion=anular_venta venta={} total={} usuario={}", v.getId(), v.getTotal(), UsuarioActual.describir());
        return VentaMapper.toResponse(v);
    }

    private Venta buscarEntidad(UUID id) {
        return ventas.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Venta", id));
    }

    private static MovimientoInventario movimiento(UUID productoId, UUID usuarioId, TipoMovimiento tipo,
                                                   BigDecimal cantidad, Long costo, Instant fecha, String referencia) {
        return new MovimientoInventario(UUID.randomUUID(), productoId, null, usuarioId, tipo, cantidad,
                costo, fecha, referencia, null);
    }
}
