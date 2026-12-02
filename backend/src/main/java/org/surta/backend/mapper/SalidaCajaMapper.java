package org.surta.backend.mapper;

import org.surta.backend.domain.SalidaCaja;
import org.surta.backend.dto.response.SalidaCajaResponse;

public final class SalidaCajaMapper {

    private SalidaCajaMapper() {}

    public static SalidaCajaResponse toResponse(SalidaCaja s) {
        return new SalidaCajaResponse(s.getId(), s.getTurnoCajaId(), s.getUsuarioId(), s.getMonto(), s.getMotivo(),
                s.getFecha());
    }
}
