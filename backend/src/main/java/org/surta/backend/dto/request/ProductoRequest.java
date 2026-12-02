package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.surta.backend.domain.UnidadMedida;

import java.math.BigDecimal;
import java.util.UUID;

/** El id lo genera el cliente (UUID) para trabajar sin conexión sin duplicar. */
public record ProductoRequest(
        @NotNull UUID id,
        @NotBlank @Size(max = 120) String nombre,
        String alias,
        UUID categoriaId,
        UUID proveedorId,
        @PositiveOrZero long precioVenta,
        @PositiveOrZero long costo,
        @NotNull @PositiveOrZero BigDecimal stockMinimo,
        @NotNull UnidadMedida unidad,
        boolean favorito,
        /** true para «Varios»: el precio se escribe al vender y no lleva inventario. Si no viene, false. */
        Boolean precioLibre
) {}
