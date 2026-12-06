package org.surta.backend.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.surta.backend.domain.UnidadMedida;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * El id lo genera el cliente (UUID) para trabajar sin conexión sin duplicar.
 * precioVenta es el precio de UNA unidad suelta. Si permiteMenudeo, también se vende el empaque
 * completo (nombreEmpaque, unidadesPorEmpaque, precioEmpaque son entonces obligatorios).
 */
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
        Boolean precioLibre,
        @Size(max = 60) String codigoBarras,
        /** Si no viene, false. */
        Boolean permiteMenudeo,
        @Size(max = 30) String nombreEmpaque,
        @Min(2) Integer unidadesPorEmpaque,
        @PositiveOrZero Long precioEmpaque
) {
    /** Producto sin empaque ni código (compatibilidad con quien no manda esos campos). */
    public ProductoRequest(UUID id, String nombre, String alias, UUID categoriaId, UUID proveedorId,
                           long precioVenta, long costo, BigDecimal stockMinimo, UnidadMedida unidad,
                           boolean favorito, Boolean precioLibre) {
        this(id, nombre, alias, categoriaId, proveedorId, precioVenta, costo, stockMinimo, unidad, favorito,
                precioLibre, null, null, null, null, null);
    }
}
