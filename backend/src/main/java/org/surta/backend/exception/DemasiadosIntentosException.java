package org.surta.backend.exception;

import java.time.Duration;

/** Demasiadas claves equivocadas: hay que esperar (responde 429 con Retry-After). */
public class DemasiadosIntentosException extends RuntimeException {

    private final Duration espera;

    public DemasiadosIntentosException(Duration espera) {
        super("Demasiados intentos con clave equivocada. Espere " + minutos(espera) + " e intente de nuevo");
        this.espera = espera;
    }

    public Duration getEspera() {
        return espera;
    }

    private static String minutos(Duration d) {
        long m = Math.max(1, (d.toSeconds() + 59) / 60);
        return m == 1 ? "1 minuto" : m + " minutos";
    }
}
