package org.surta.backend.service;

import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.MovimientoProductoResponse;
import org.surta.backend.dto.response.ProductoFichaResponse;
import org.surta.backend.dto.response.ProductoResponse;

import java.util.List;
import java.util.UUID;

public interface ProductoService {

    /** Idempotente: si el id ya existe (reintento sin conexión) devuelve el producto guardado. */
    ProductoResponse crear(ProductoRequest request);

    ProductoResponse actualizar(UUID id, ProductoRequest request);

    ProductoResponse obtener(UUID id);

    /**
     * Quita el producto del catálogo. No se borra de la base: las ventas y movimientos viejos lo siguen nombrando.
     * Libera su código de barras para que se pueda usar en otro producto.
     */
    void eliminar(UUID id);

    /** Últimos movimientos de inventario del producto (compras, ventas, ajustes), el más reciente primero. */
    List<MovimientoProductoResponse> movimientos(UUID id);

    /** Por nombre o alias; sin texto devuelve los favoritos. */
    List<ProductoResponse> buscar(String texto);

    /** Todos los productos activos, ordenados por nombre (catálogo de la caja). */
    List<ProductoResponse> catalogo();

    /** Todos los productos activos con costo, mínimo y proveedor (solo dueño). */
    List<ProductoFichaResponse> fichas();
}
