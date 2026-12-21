package org.surta.backend.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/** Quién hace la petición en curso (del token JWT). null fuera de una petición autenticada. */
public final class UsuarioActual {

    private UsuarioActual() {}

    public static UUID id() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof Jwt jwt) {
            try { return UUID.fromString(jwt.getSubject()); } catch (IllegalArgumentException e) { return null; }
        }
        return null;
    }

    /** Para los registros: «nombre (id)» o «anónimo». */
    public static String describir() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof Jwt jwt) {
            String nombre = jwt.getClaimAsString("nombre");
            return (nombre == null ? "" : nombre.replaceAll("[\\r\\n]", " ") + " ") + "(" + jwt.getSubject() + ")";
        }
        return "anónimo";
    }
}
