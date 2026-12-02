package org.surta.backend.service;

import org.surta.backend.dto.response.RespaldoResponse;

import java.util.List;

/** Respaldo de la base con pg_dump: automático cada día y manual cuando el dueño lo pida. */
public interface RespaldoService {

    /** Hace un respaldo ahora y borra los más viejos que pos.respaldo.conservar. Lanza RespaldoException si falla. */
    RespaldoResponse respaldar();

    /** Respaldos guardados, el más reciente primero. */
    List<RespaldoResponse> listar();
}
