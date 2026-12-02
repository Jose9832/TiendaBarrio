package org.surta.backend.dto.response;

import org.surta.backend.domain.TipoMovimientoFiado;

import java.time.Instant;
import java.util.UUID;

/** Una línea del historial del vecino. medio es null en los cargos y en las reversiones por anulación. */
public record MovimientoFiadoResponse(
        UUID id,
        TipoMovimientoFiado tipo,
        long monto,
        String medio,
        UUID ventaId,
        Instant fecha,
        String nota,
        boolean autorizadoPorDueno
) {}
