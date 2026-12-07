package org.surta.backend.dto.response;

import java.util.List;

/** Resumen de la importación: lo creado, lo que cambió de precio y lo que no se pudo importar. */
public record ImportacionResponse(int creados, int actualizados, int sinCambios, List<Error> errores) {

    public record Error(Integer fila, String nombre, String mensaje) {}
}
