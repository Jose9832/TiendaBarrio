package org.surta.backend.exception;

/** Regla del negocio incumplida: caja cerrada, pagos que no cuadran, venta ya anulada... Responde 422. */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
