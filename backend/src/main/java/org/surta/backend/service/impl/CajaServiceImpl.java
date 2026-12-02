package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.TurnoCaja;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.response.TurnoCajaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.TurnoCajaMapper;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.repository.SalidaCajaRepository;
import org.surta.backend.repository.TurnoCajaRepository;
import org.surta.backend.repository.VentaRepository;
import org.surta.backend.service.CajaService;

import java.time.Instant;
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
        return TurnoCajaMapper.toResponse(turnoAbierto());
    }

    @Override
    @Transactional
    public TurnoCajaResponse cerrar(CerrarCajaRequest request) {
        TurnoCaja t = turnoAbierto();
        long esperado = t.getBase() + ventas.efectivoCobradoEnTurno(t.getId())
                + abonos.efectivoAbonadoDesde(t.getAbiertoEn()) - salidas.totalSalidas(t.getId());
        t.cerrar(Instant.now(), esperado, request.efectivoContado());
        return TurnoCajaMapper.toResponse(t);
    }

    private TurnoCaja turnoAbierto() {
        return turnos.findByCerradoEnIsNull().orElseThrow(() -> new ReglaNegocioException("La caja está cerrada"));
    }
}
