package org.surta.backend.dto.response;

import org.surta.backend.domain.Rol;

import java.time.Instant;
import java.util.UUID;

/** El frontend manda el token en "Authorization: Bearer ..." y usa el rol para mostrar u ocultar pantallas. */
public record LoginResponse(String token, Instant expiraEn, UUID usuarioId, String nombre, Rol rol) {}
