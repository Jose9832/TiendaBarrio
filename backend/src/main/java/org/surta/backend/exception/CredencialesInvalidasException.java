package org.surta.backend.exception;

/** Responde 401. El mismo mensaje sirve para usuario o clave: no revela cuál falló. */
public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException() {
        super("Usuario o contraseña incorrectos");
    }
}
