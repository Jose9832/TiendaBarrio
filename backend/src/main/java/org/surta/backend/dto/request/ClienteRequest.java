package org.surta.backend.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** El id lo genera el cliente (UUID). limiteFiado en COP; 0 = todo fiado necesita autorización. */
public record ClienteRequest(
        @NotNull UUID id,
        @NotBlank @Size(max = 120) String nombre,
        @Size(max = 120) String apodo,
        @Size(max = 30) String telefono,
        @PositiveOrZero long limiteFiado,
        boolean bloqueado
) {}
