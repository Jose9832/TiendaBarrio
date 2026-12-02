package org.surta.backend.config;

import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;

import static org.junit.jupiter.api.Assertions.*;

/** Prueba unitaria de la clave del JWT: sin Spring ni base de datos. */
class SecurityConfigTest {

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void secreto_corto_impide_arrancar() {
        assertThrows(IllegalStateException.class, () -> config.jwtKey("muy-corto"));
    }

    @Test
    void secreto_de_32_caracteres_se_usa_tal_cual() {
        String secreto = "x".repeat(32);
        SecretKey k = config.jwtKey(secreto);
        assertArrayEquals(secreto.getBytes(), k.getEncoded());
        assertEquals("HmacSHA256", k.getAlgorithm());
    }

    @Test
    void sin_secreto_genera_uno_aleatorio_distinto_cada_vez() {
        SecretKey a = config.jwtKey("");
        SecretKey b = config.jwtKey("");
        assertEquals(32, a.getEncoded().length);
        assertFalse(java.util.Arrays.equals(a.getEncoded(), b.getEncoded()));
    }
}
