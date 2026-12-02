package org.surta.backend.config;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.repository.UsuarioRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Prueba unitaria con el repositorio simulado: no toca la base. */
class DuenoInicialTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private DuenoInicial con(String usuario, String password) {
        DuenoInicial d = new DuenoInicial(usuarios, encoder);
        ReflectionTestUtils.setField(d, "username", usuario);
        ReflectionTestUtils.setField(d, "password", password);
        return d;
    }

    @Test
    void base_vacia_con_variables_crea_el_dueno_con_clave_encriptada() {
        when(usuarios.count()).thenReturn(0L);
        con("marta", "clave-larga-1").run(null);

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        Usuario u = guardado.getValue();
        assertEquals("marta", u.getUsername());
        assertEquals(Rol.DUENO, u.getRol());
        assertNotNull(u.getId());
        assertTrue(encoder.matches("clave-larga-1", u.getPasswordHash()));
    }

    @Test
    void si_ya_hay_usuarios_no_hace_nada() {
        when(usuarios.count()).thenReturn(3L);
        con("marta", "clave-larga-1").run(null);
        verify(usuarios, never()).save(any());
    }

    @Test
    void sin_variables_o_clave_corta_no_crea_nada() {
        when(usuarios.count()).thenReturn(0L);
        con("", "").run(null);
        con("marta", "corta").run(null);
        verify(usuarios, never()).save(any());
    }
}
