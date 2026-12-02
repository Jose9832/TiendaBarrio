package org.surta.backend.exception;

/**
 * El fiado pasa el límite o el vecino está en mora: hace falta la clave del dueño.
 * Responde 422 con requiereAutorizacion=true para que la caja la pida y reintente.
 */
public class AutorizacionRequeridaException extends ReglaNegocioException {
    public AutorizacionRequeridaException(String mensaje) {
        super(mensaje);
    }
}
