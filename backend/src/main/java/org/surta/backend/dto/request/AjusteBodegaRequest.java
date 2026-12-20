package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/** Conteo físico: lo que realmente hay en la bodega. El backend registra la diferencia como AJUSTE. */
public record AjusteBodegaRequest(
        @NotNull UUID id,
        @NotNull UUID productoId,
        @NotNull @PositiveOrZero BigDecimal stockReal,
        @Size(max = 500) String nota
) {}
