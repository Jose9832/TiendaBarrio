package org.surta.backend.dto.response;

import java.time.Instant;
import java.util.UUID;

public record TurnoCajaResponse(
        UUID id,
        UUID usuarioId,
        Instant abiertoEn,
        long base,
        boolean abierto,
        Instant cerradoEn,
        Long efectivoEsperado,
        Long efectivoContado,
        Long diferencia
) {}
