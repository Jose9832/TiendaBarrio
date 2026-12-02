package org.surta.backend.exception;

/** No se pudo hacer el respaldo (pg_dump no está, falló o no se pudo escribir el archivo). Responde 500. */
public class RespaldoException extends RuntimeException {
    public RespaldoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public RespaldoException(String mensaje) {
        super(mensaje);
    }
}
