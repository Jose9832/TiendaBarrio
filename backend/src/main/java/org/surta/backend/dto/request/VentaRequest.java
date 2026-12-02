package org.surta.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.surta.backend.domain.MedioPago;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Lo que manda la caja al cobrar. No lleva precios ni total: los calcula el backend.
 * El usuario no va aquí: saldrá del token (JWT).
 */
public record VentaRequest(
        @NotNull UUID id,
        @NotEmpty List<@Valid Linea> lineas,
        @NotEmpty List<@Valid PagoRequest> pagos,
        /** Solo si parte se paga con fiado. */
        UUID clienteId,
        /** Clave del dueño, solo cuando el fiado la requiere (pasa el límite o el vecino está en mora). */
        @Valid LoginRequest autorizacion
) {
    public record Linea(@NotNull UUID productoId, @NotNull @Positive BigDecimal cantidad) {}

    /** recibido: solo efectivo, lo que entregó el cliente (para calcular el cambio). */
    public record PagoRequest(@NotNull MedioPago medio, @Positive long monto, Long recibido) {}
}
