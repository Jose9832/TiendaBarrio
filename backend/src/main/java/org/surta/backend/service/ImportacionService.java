package org.surta.backend.service;

import org.surta.backend.dto.request.ImportarProductosRequest;
import org.surta.backend.dto.response.ImportacionResponse;

import java.util.UUID;

public interface ImportacionService {

    /** Crea los productos nuevos y actualiza precio y costo de los que ya existen. */
    ImportacionResponse importar(UUID usuarioId, ImportarProductosRequest request);
}
