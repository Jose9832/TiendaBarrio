package org.surta.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.LoginRequest;
import org.surta.backend.dto.response.LoginResponse;
import org.surta.backend.exception.CredencialesInvalidasException;
import org.surta.backend.support.IntegrationTest;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest extends IntegrationTest {

    @Autowired AuthService authService;
    @Autowired JwtDecoder jwtDecoder;

    @Test
    void login_entrega_un_token_firmado_con_usuario_y_rol() {
        Usuario u = usuario(Rol.DUENO);
        LoginResponse r = authService.login(new LoginRequest(u.getUsername(), CLAVE));

        assertEquals(u.getId(), r.usuarioId());
        assertEquals(Rol.DUENO, r.rol());

        Jwt jwt = jwtDecoder.decode(r.token());
        assertEquals(u.getId().toString(), jwt.getSubject());
        assertEquals("DUENO", jwt.getClaimAsString("rol"));
        assertEquals(r.expiraEn(), jwt.getExpiresAt());
    }

    @Test
    void el_token_dura_una_jornada() {
        Usuario u = usuario(Rol.CAJERO);
        Instant expira = authService.login(new LoginRequest(u.getUsername(), CLAVE)).expiraEn();
        long horas = Duration.between(Instant.now(), expira).toHours();
        assertTrue(horas >= 11 && horas <= 12, "dura ~12 h, fue " + horas);
    }

    @Test
    void login_ignora_mayusculas_y_espacios_en_el_usuario() {
        Usuario u = usuario(Rol.CAJERO);
        assertDoesNotThrow(() -> authService.login(new LoginRequest("  " + u.getUsername().toUpperCase() + " ", CLAVE)));
    }

    @Test
    void clave_errada_o_usuario_inexistente_dan_el_mismo_error() {
        Usuario u = usuario(Rol.CAJERO);
        var a = assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(new LoginRequest(u.getUsername(), "otra-clave")));
        var b = assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(new LoginRequest("no-existe", CLAVE)));
        assertEquals(a.getMessage(), b.getMessage(), "no revela si el usuario existe");
    }

    @Test
    void usuario_inactivo_no_entra() {
        Usuario u = usuario(Rol.CAJERO);
        u.setActivo(false);
        usuarios.saveAndFlush(u);
        assertThrows(CredencialesInvalidasException.class,
                () -> authService.login(new LoginRequest(u.getUsername(), CLAVE)));
    }
}
