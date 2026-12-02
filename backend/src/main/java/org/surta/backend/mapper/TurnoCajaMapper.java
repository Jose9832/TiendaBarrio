package org.surta.backend.mapper;

import org.surta.backend.domain.TurnoCaja;
import org.surta.backend.dto.response.TurnoCajaResponse;

public final class TurnoCajaMapper {

    private TurnoCajaMapper() {}

    public static TurnoCajaResponse toResponse(TurnoCaja t) {
        return new TurnoCajaResponse(t.getId(), t.getUsuarioId(), t.getAbiertoEn(), t.getBase(),
                t.estaAbierto(), t.getCerradoEn(), t.getEfectivoEsperado(), t.getEfectivoContado(),
                t.getDiferencia());
    }
}
