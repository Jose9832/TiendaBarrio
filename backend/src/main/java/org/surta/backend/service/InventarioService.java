package org.surta.backend.service;

import org.surta.backend.dto.request.EntradaMercanciaRequest;
import org.surta.backend.dto.response.EntradaMercanciaResponse;
import org.surta.backend.dto.response.PedidoSugeridoResponse;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.dto.response.ProductoSinMovimientoResponse;

import java.util.List;
import java.util.UUID;

public interface InventarioService {

    /**
     * Registra mercancía que llega: un movimiento COMPRA por ítem y el costo del producto pasa a
     * ser el de esta compra. Idempotente por id.
     */
    EntradaMercanciaResponse registrarEntrada(UUID usuarioId, EntradaMercanciaRequest request);

    /** Productos activos que llegaron al stock mínimo o menos («se está acabando»). */
    List<ProductoResponse> alertas();

    /** Productos activos con stock que no se venden hace más de {@code dias} días, los de más plata quieta primero. */
    List<ProductoSinMovimientoResponse> sinMovimiento(int dias);

    /** Lo que conviene pedir de lo que se está acabando, agrupado por proveedor (opcionalmente solo uno). */
    List<PedidoSugeridoResponse> pedidoSugerido(UUID proveedorId);
}
