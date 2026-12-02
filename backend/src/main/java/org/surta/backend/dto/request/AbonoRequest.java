package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.surta.backend.domain.MedioPago;

import java.util.UUID;

/** Abono de un vecino. El id lo genera el cliente: un reintento no duplica el abono. medio no puede ser FIADO. */
public record AbonoRequest(
        @NotNull UUID id,
        @Positive long monto,
        @NotNull MedioPago medio,
        @Size(max = 200) String nota
) {}
