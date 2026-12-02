package org.surta.backend.mapper;

import org.surta.backend.domain.MovimientoFiado;
import org.surta.backend.dto.response.MovimientoFiadoResponse;

public final class MovimientoFiadoMapper {

    private MovimientoFiadoMapper() {}

    public static MovimientoFiadoResponse toResponse(MovimientoFiado m) {
        return new MovimientoFiadoResponse(m.getId(), m.getTipo(), m.getMonto(), m.getMedio(), m.getVentaId(),
                m.getFecha(), m.getNota(), m.getAutorizadoPor() != null);
    }
}
