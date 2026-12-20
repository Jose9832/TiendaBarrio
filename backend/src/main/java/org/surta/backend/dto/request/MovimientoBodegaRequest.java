package org.surta.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Entrada de mercancía a la bodega o traslado de la bodega a la tienda (según el endpoint).
 * El id lo genera el cliente: un reintento no duplica el movimiento. La cantidad va en la unidad del producto.
 */
public record MovimientoBodegaRequest(
        @NotNull UUID id,
        @NotEmpty List<@Valid Item> items,
        @Size(max = 500) String nota
) {
    public record Item(@NotNull UUID productoId, @NotNull @Positive BigDecimal cantidad) {}
}
