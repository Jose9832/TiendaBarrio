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

    /** Últimos movimientos de inventario del producto (compras, ventas, ajustes), el más reciente primero. */
    List<MovimientoProductoResponse> movimientos(UUID id);

    /** Por nombre o alias; sin texto devuelve los favoritos. */
    List<ProductoResponse> buscar(String texto);

    /** Todos los productos activos, ordenados por nombre (catálogo de la caja). */
    List<ProductoResponse> catalogo();

    /**
     * Borrado lógico: el producto sale del catálogo, la caja y la bodega, pero sus ventas y movimientos
     * quedan intactos. Libera el código de barras para poder reutilizarlo. Idempotente.
     */
    void eliminar(UUID id);

    /** Todos los productos activos con costo, mínimo y proveedor (solo dueño). */
    List<ProductoFichaResponse> fichas();
}
