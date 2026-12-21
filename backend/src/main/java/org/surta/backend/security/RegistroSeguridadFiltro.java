package org.surta.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Deja en el registro (log) los accesos negados y los errores del servidor: 401, 403, 429 y 5xx,
 * con usuario, IP, método, ruta y resultado. Nunca registra el cuerpo, las claves ni el token.
 * Va dentro de la cadena de Spring Security, justo después de que se carga el contexto, para saber quién era.
 */
@Slf4j
public class RegistroSeguridadFiltro extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(req, res);
        } catch (IOException | ServletException | RuntimeException e) {
            log.error("seguridad accion=error_servidor metodo={} ruta={} usuario={} ip={} error={}",
                    req.getMethod(), ruta(req), UsuarioActual.describir(), req.getRemoteAddr(), e.getClass().getSimpleName());
            throw e;
        }
        int estado = res.getStatus();
        if (estado == 401 || estado == 403 || estado == 429) {
            log.warn("seguridad accion=acceso_negado estado={} metodo={} ruta={} usuario={} ip={}",
                    estado, req.getMethod(), ruta(req), UsuarioActual.describir(), req.getRemoteAddr());
        } else if (estado >= 500) {
            log.error("seguridad accion=error_servidor estado={} metodo={} ruta={} usuario={} ip={}",
                    estado, req.getMethod(), ruta(req), UsuarioActual.describir(), req.getRemoteAddr());
        }
    }

    /** Solo la ruta, sin parámetros (podrían traer datos), recortada y sin saltos de línea. */
    private static String ruta(HttpServletRequest req) {
        String r = req.getRequestURI().replaceAll("[\\r\\n]", "");
        return r.length() > 200 ? r.substring(0, 200) : r;
    }
}
