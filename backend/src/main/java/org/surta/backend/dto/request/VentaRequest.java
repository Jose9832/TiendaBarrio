package org.surta.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.ModalidadVenta;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Lo que manda la caja al cobrar. No lleva precios ni total: los calcula el backend.
 * El usuario no va aquí: saldrá del token (JWT).
 */
public record VentaRequest(
        @NotNull UUID id,
        @NotEmpty @Size(max = 200) List<@Valid Linea> lineas,
        @NotEmpty @Size(max = 10) List<@Valid PagoRequest> pagos,
        /** Solo si parte se paga con fiado. */
        UUID clienteId,
        /** Clave del dueño, solo cuando el fiado la requiere (pasa el límite o el vecino está en mora). */
        @Valid LoginRequest autorizacion
) {
    /**
     * precioUnitario y descripcion solo para productos de precio libre («Varios»): ahí el precio es
     * obligatorio; en los demás productos el precio lo pone siempre el backend y mandarlo es un error.
     * modalidad: UNIDAD (por defecto) o EMPAQUE; con EMPAQUE la cantidad son empaques completos.
     */
    public record Linea(@NotNull UUID productoId,
                        @NotNull @Positive @DecimalMax("100000") @Digits(integer = 6, fraction = 3) BigDecimal cantidad,
                        @Positive Long precioUnitario, @Size(max = 120) String descripcion,
                        ModalidadVenta modalidad) {

        public Linea(UUID productoId, BigDecimal cantidad, Long precioUnitario, String descripcion) {
            this(productoId, cantidad, precioUnitario, descripcion, null);
        }

        public ModalidadVenta modalidadOUnidad() {
            return modalidad == null ? ModalidadVenta.UNIDAD : modalidad;
        }
    }

    /** recibido: solo efectivo, lo que entregó el cliente (para calcular el cambio). */
    public record PagoRequest(@NotNull MedioPago medio, @Positive long monto, Long recibido) {}
}
