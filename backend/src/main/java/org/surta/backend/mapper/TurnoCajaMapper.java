package org.surta.backend.mapper;

import org.surta.backend.domain.TurnoCaja;
import org.surta.backend.dto.response.TurnoCajaResponse;

public final class TurnoCajaMapper {

    private TurnoCajaMapper() {}

    /** Turno cerrado: el esperado es el que quedó guardado al cerrar. */
    public static TurnoCajaResponse toResponse(TurnoCaja t) {
        return toResponse(t, t.getEfectivoEsperado());
    }

    /** Turno abierto: el esperado se calcula en vivo (lo que debería haber ahora en el cajón). */
    public static TurnoCajaResponse toResponse(TurnoCaja t, Long efectivoEsperado) {
        return new TurnoCajaResponse(t.getId(), t.getUsuarioId(), t.getAbiertoEn(), t.getBase(),
                t.estaAbierto(), t.getCerradoEn(), efectivoEsperado, t.getEfectivoContado(),
                t.getDiferencia());
    }
}
