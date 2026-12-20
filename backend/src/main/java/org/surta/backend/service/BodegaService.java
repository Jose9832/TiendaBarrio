package org.surta.backend.service;

import org.surta.backend.dto.request.AjusteBodegaRequest;
import org.surta.backend.dto.request.MovimientoBodegaRequest;
import org.surta.backend.dto.response.BodegaItemResponse;

import java.util.List;
import java.util.UUID;

/** Inventario de la bodega, separado del de la tienda. Los productos son los mismos del catálogo. */
public interface BodegaService {

    /** Todos los productos que llevan inventario, con su stock en bodega y en tienda. */
    List<BodegaItemResponse> listar();

    /** Idempotente por id. Devuelve los productos afectados con su stock actualizado. */
    List<BodegaItemResponse> registrarEntrada(UUID usuarioId, MovimientoBodegaRequest request);

    /** Fija el stock de la bodega a lo contado; registra solo la diferencia. Idempotente por id. */
    BodegaItemResponse ajustar(UUID usuarioId, AjusteBodegaRequest request);

    /**
     * Pasa mercancía de la bodega a la tienda: resta en bodega y suma en tienda en una sola transacción.
     * Falla si algún producto no tiene suficiente en bodega. Idempotente por id.
     */
    List<BodegaItemResponse> trasladar(UUID usuarioId, MovimientoBodegaRequest request);
}
