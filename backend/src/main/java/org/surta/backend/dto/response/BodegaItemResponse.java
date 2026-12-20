package org.surta.backend.dto.response;

import org.surta.backend.domain.UnidadMedida;

import java.math.BigDecimal;
import java.util.UUID;

/** Sin costo: la bodega la puede ver también el cajero. */
public record BodegaItemResponse(
        UUID productoId,
        String nombre,
        String alias,
        String codigoBarras,
        UnidadMedida unidad,
        BigDecimal stockBodega,
        BigDecimal stockTienda
) {}
