package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearCajeroRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(min = 8, max = 72) String password // BCrypt solo usa los primeros 72 bytes
) {}
