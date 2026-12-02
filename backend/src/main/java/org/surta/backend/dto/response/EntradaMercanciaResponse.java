package org.surta.backend.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Entrada registrada. stock es el stock del producto después de la entrada. */
public record EntradaMercanciaResponse(UUID id, UUID proveedorId, Instant fecha, List<Item> items, long costoTotal) {

    public record Item(UUID productoId, String nombre, BigDecimal cantidad, long costoUnitario, BigDecimal stock) {}
}
