package org.surta.backend.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Producto con stock que no se vende hace rato. ultimaVenta es null si nunca se vendió.
 * costoInmovilizado = stock × costo: la plata que está quieta en la estantería.
 */
public record ProductoSinMovimientoResponse(UUID productoId, String nombre, BigDecimal stock, Instant ultimaVenta,
                                            long costoInmovilizado) {}
