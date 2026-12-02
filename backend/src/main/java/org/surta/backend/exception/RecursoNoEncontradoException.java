package org.surta.backend.exception;

import java.util.UUID;

/** Responde 404. */
public class RecursoNoEncontradoException extends RuntimeException {
    public RecursoNoEncontradoException(String recurso, UUID id) {
        super(recurso + " no encontrado: " + id);
    }
}
