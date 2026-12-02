package org.surta.backend.dto.response;

import org.surta.backend.domain.UnidadMedida;

import java.math.BigDecimal;
import java.util.UUID;

/** Sin costo: el cajero no ve la ganancia. El stock se calcula de los movimientos. */
public record ProductoResponse(
        UUID id,
        String nombre,
        String alias,
        UUID categoriaId,
        long precioVenta,
        UnidadMedida unidad,
        boolean favorito,
        BigDecimal stock,
        boolean seEstaAcabando
) {}
