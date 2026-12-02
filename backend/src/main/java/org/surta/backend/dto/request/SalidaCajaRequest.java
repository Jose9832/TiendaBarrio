package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Dinero que sale del cajón (pago a proveedor, gastos...). El id lo genera el cliente: un reintento no la duplica. */
public record SalidaCajaRequest(
        @NotNull UUID id,
        @Positive long monto,
        @NotBlank @Size(max = 200) String motivo
) {}
