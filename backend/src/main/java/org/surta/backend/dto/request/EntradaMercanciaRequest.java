package org.surta.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Mercancía que llega a la tienda. El id lo genera el cliente: un reintento no la duplica.
 * costoUnitario pasa a ser el costo del producto (último costo de compra).
 */
public record EntradaMercanciaRequest(
        @NotNull UUID id,
        UUID proveedorId,
        @NotEmpty List<@Valid Item> items,
        @Size(max = 500) String nota
) {
    /**
     * porEmpaque = true: cantidad son empaques completos y costoUnitario es el costo de UN empaque;
     * el backend lo pasa a unidades (stock y costo del producto van siempre por unidad).
     */
    public record Item(@NotNull UUID productoId, @NotNull @Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 3) BigDecimal cantidad,
                       @PositiveOrZero long costoUnitario, Boolean porEmpaque) {

        public Item(UUID productoId, BigDecimal cantidad, long costoUnitario) {
            this(productoId, cantidad, costoUnitario, null);
        }
    }
}
