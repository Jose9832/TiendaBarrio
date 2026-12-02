package org.surta.backend.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Pedido sugerido para un proveedor (proveedorId null = productos sin proveedor asignado). */
public record PedidoSugeridoResponse(UUID proveedorId, String proveedor, String telefono, List<Item> items,
                                     long costoEstimado) {

    /** vendidoReciente: lo vendido en los últimos días de referencia (pos.inventario.dias-pedido). */
    public record Item(UUID productoId, String nombre, BigDecimal stock, BigDecimal stockMinimo,
                       BigDecimal vendidoReciente, BigDecimal sugerido, long costoUnitario, long costoEstimado) {}
}
