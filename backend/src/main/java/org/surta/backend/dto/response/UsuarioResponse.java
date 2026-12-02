package org.surta.backend.dto.response;

import org.surta.backend.domain.Rol;

import java.time.Instant;
import java.util.UUID;

/** Nunca incluye el hash de la contraseña. */
public record UsuarioResponse(UUID id, String nombre, String username, Rol rol, boolean activo, Instant creadoEn) {}
