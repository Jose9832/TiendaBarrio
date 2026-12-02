package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.SalidaCaja;
import org.surta.backend.domain.TurnoCaja;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.request.SalidaCajaRequest;
import org.surta.backend.dto.response.SalidaCajaResponse;
import org.surta.backend.dto.response.TurnoCajaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.SalidaCajaMapper;
import org.surta.backend.mapper.TurnoCajaMapper;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.repository.SalidaCajaRepository;
import org.surta.backend.repository.TurnoCajaRepository;
import org.surta.backend.repository.VentaRepository;
import org.surta.backend.service.CajaService;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CajaServiceImpl implements CajaService {

    private final TurnoCajaRepository turnos;
    private final VentaRepository ventas;
    private final SalidaCajaRepository salidas;
    private final MovimientoFiadoRepository abonos;

    @Override
    @Transactional
    public TurnoCajaResponse abrir(UUID usuarioId, AbrirCajaRequest request) {
        // El índice único uq_turno_abierto cubre la carrera entre dos aperturas (sale 409).
        if (turnos.findByCerradoEnIsNull().isPresent()) throw new ReglaNegocioException("Ya hay una caja abierta");
        TurnoCaja t = new TurnoCaja();
        t.setId(UUID.randomUUID());
        t.setUsuarioId(usuarioId);
        t.setAbiertoEn(Instant.now());
        t.setBase(request.base());
        return TurnoCajaMapper.toResponse(turnos.save(t));
    }

    @Override
    public TurnoCajaResponse actual() {
        TurnoCaja t = turnoAbierto();
        return TurnoCajaMapper.toResponse(t, efectivoEnCaja(t));
    }

    @Override
    @Transactional
    public TurnoCajaResponse cerrar(CerrarCajaRequest request) {
        // Bloqueado: las ventas, salidas y abonos en curso terminan antes, y entran en el esperado.
        TurnoCaja t = turnoAbiertoBloqueado();
        t.cerrar(Instant.now(), efectivoEnCaja(t), request.efectivoContado());
        return TurnoCajaMapper.toResponse(t);
    }

    @Override
    @Transactional
    public SalidaCajaResponse registrarSalida(UUID usuarioId, SalidaCajaRequest request) {
        var existente = salidas.findById(request.id());
        if (existente.isPresent()) return SalidaCajaMapper.toResponse(existente.get());

        // Bloqueado: dos salidas a la vez no pasan juntas el efectivo disponible.
        TurnoCaja t = turnoAbiertoBloqueado();
        long disponible = efectivoEnCaja(t);
        if (request.monto() > disponible)
            throw new ReglaNegocioException("En la caja solo hay $" + disponible + "; no se pueden sacar $" + request.monto());
        return SalidaCajaMapper.toResponse(salidas.save(new SalidaCaja(request.id(), t.getId(), usuarioId,
                request.monto(), request.motivo().trim(), Instant.now())));
    }

    @Override
    public List<SalidaCajaResponse> salidas() {
        return salidas.findByTurnoCajaIdOrderByFechaDesc(turnoAbierto().getId()).stream()
                .map(SalidaCajaMapper::toResponse).toList();
    }

    /** Lo que debería haber en el cajón: base + efectivo de ventas + abonos en efectivo − salidas. */
    private long efectivoEnCaja(TurnoCaja t) {
        return t.getBase() + ventas.efectivoCobradoEnTurno(t.getId())
                + abonos.efectivoAbonadoDesde(t.getAbiertoEn()) - salidas.totalSalidas(t.getId());
    }

    private TurnoCaja turnoAbierto() {
        return turnos.findByCerradoEnIsNull().orElseThrow(() -> new ReglaNegocioException("La caja está cerrada"));
    }

    private TurnoCaja turnoAbiertoBloqueado() {
        return turnos.findAbiertoForUpdate().orElseThrow(() -> new ReglaNegocioException("La caja está cerrada"));
    }
}
