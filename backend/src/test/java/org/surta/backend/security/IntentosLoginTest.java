package org.surta.backend.security;

import org.junit.jupiter.api.Test;
import org.surta.backend.exception.DemasiadosIntentosException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

/** Sin petición HTTP no hay IP: aquí solo actúa el límite por usuario. */
class IntentosLoginTest {

    private static class Reloj extends Clock {
        Instant ahora = Instant.parse("2026-12-19T10:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId z) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private final Reloj reloj = new Reloj();
    private final IntentosLogin intentos = new IntentosLogin(reloj, 5, 30, 3, Duration.ofMinutes(15));

    @Test
    void bloquea_al_llegar_al_limite_y_libera_al_pasar_el_tiempo() {
        intentos.fallo("Rosa");
        intentos.fallo("rosa ");
        intentos.verificar("rosa"); // 2 fallos: todavía puede
        intentos.fallo("ROSA");     // 3: bloqueado (mayúsculas y espacios cuentan igual)

        DemasiadosIntentosException e = assertThrows(DemasiadosIntentosException.class, () -> intentos.verificar("rosa"));
        assertEquals(Duration.ofMinutes(15), e.getEspera());
        intentos.verificar("laura"); // otro usuario no se afecta

        reloj.ahora = reloj.ahora.plus(Duration.ofMinutes(16));
        intentos.verificar("rosa");
    }

    @Test
    void cada_bloqueo_nuevo_dura_el_doble() {
        for (int i = 0; i < 3; i++) intentos.fallo("rosa");
        reloj.ahora = reloj.ahora.plus(Duration.ofMinutes(16));
        for (int i = 0; i < 3; i++) intentos.fallo("rosa");

        DemasiadosIntentosException e = assertThrows(DemasiadosIntentosException.class, () -> intentos.verificar("rosa"));
        assertEquals(Duration.ofMinutes(30), e.getEspera());
    }

    @Test
    void el_mensaje_dice_cuanto_esperar() {
        assertTrue(new DemasiadosIntentosException(Duration.ofSeconds(61)).getMessage().contains("2 minutos"));
        assertTrue(new DemasiadosIntentosException(Duration.ofSeconds(5)).getMessage().contains("1 minuto"));
    }
}
