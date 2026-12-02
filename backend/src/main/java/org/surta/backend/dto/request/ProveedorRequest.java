package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** El id lo genera el cliente (UUID). */
public record ProveedorRequest(
        @NotNull UUID id,
        @NotBlank @Size(max = 120) String nombre,
        @Size(max = 30) String telefono,
        @Size(max = 300) String direccion,
        boolean activo
) {}
