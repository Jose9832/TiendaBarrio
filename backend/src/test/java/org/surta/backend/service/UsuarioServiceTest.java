package org.surta.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.CambiarPasswordRequest;
import org.surta.backend.dto.request.CrearCajeroRequest;
import org.surta.backend.dto.response.UsuarioResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.support.IntegrationTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioServiceTest extends IntegrationTest {

    @Autowired UsuarioService usuarioService;

    @Test
    void crear_cajero_normaliza_el_usuario_y_guarda_la_clave_encriptada() {
        UsuarioResponse r = usuarioService.crearCajero(new CrearCajeroRequest(" Luisa ", " Luisa.Caja ", "clave-1234"));

        assertEquals("Luisa", r.nombre());
        assertEquals("luisa.caja", r.username());
        assertEquals(Rol.CAJERO, r.rol());
        assertTrue(r.activo());

        Usuario guardado = usuarios.findById(r.id()).orElseThrow();
        assertNotEquals("clave-1234", guardado.getPasswordHash());
        assertTrue(passwordEncoder.matches("clave-1234", guardado.getPasswordHash()));
    }

    @Test
    void usuario_repetido_sin_importar_mayusculas_se_rechaza() {
        usuarioService.crearCajero(new CrearCajeroRequest("Luisa", "luisa", "clave-1234"));
        assertThrows(ReglaNegocioException.class,
                () -> usuarioService.crearCajero(new CrearCajeroRequest("Otra", "LUISA", "clave-1234")));
    }

    @Test
    void cambiar_password_reemplaza_la_clave() {
        Usuario u = usuario(Rol.CAJERO);
        usuarioService.cambiarPassword(u.getId(), new CambiarPasswordRequest("nueva-clave-1"));

        String hash = usuarios.findById(u.getId()).orElseThrow().getPasswordHash();
        assertTrue(passwordEncoder.matches("nueva-clave-1", hash));
        assertFalse(passwordEncoder.matches(CLAVE, hash));
    }

    @Test
    void cambiar_password_de_usuario_inexistente_da_no_encontrado() {
        assertThrows(RecursoNoEncontradoException.class,
                () -> usuarioService.cambiarPassword(UUID.randomUUID(), new CambiarPasswordRequest("nueva-clave-1")));
    }

    @Test
    void listar_incluye_a_los_usuarios_creados() {
        Usuario u = usuario(Rol.DUENO);
        assertTrue(usuarioService.listar().stream().anyMatch(r -> r.id().equals(u.getId())));
    }
}
