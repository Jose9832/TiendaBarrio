package org.surta.backend.service;

import org.surta.backend.dto.request.ProveedorRequest;
import org.surta.backend.dto.response.ProveedorResponse;

import java.util.List;
import java.util.UUID;

public interface ProveedorService {

    /** Idempotente: si el id ya existe devuelve el proveedor guardado. */
    ProveedorResponse crear(ProveedorRequest request);

    ProveedorResponse actualizar(UUID id, ProveedorRequest request);

    List<ProveedorResponse> listar();
}
