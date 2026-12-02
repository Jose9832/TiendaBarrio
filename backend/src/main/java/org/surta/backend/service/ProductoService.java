package org.surta.backend.service;

import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.ProductoResponse;

import java.util.List;
import java.util.UUID;

public interface ProductoService {

    /** Idempotente: si el id ya existe (reintento sin conexión) devuelve el producto guardado. */
    ProductoResponse crear(ProductoRequest request);

    ProductoResponse actualizar(UUID id, ProductoRequest request);

    ProductoResponse obtener(UUID id);

    /** Por nombre o alias; sin texto devuelve los favoritos. */
    List<ProductoResponse> buscar(String texto);
}
