package org.surta.backend.dto.response;

import org.surta.backend.domain.TipoMovimiento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Un movimiento de inventario de un producto, para la ficha (Compras, Ventas, Historial).
 * cantidad lleva signo y va en unidades. ventaId solo en las ventas y en sus anulaciones.
 */
public record MovimientoProductoResponse(
        UUID id,
        Instant fecha,
        TipoMovimiento tipo,
        BigDecimal cantidad,
        Long costoUnitario,
        Long costoTotalCompra,
        String proveedor,
        String usuario,
        UUID ventaId,
        String nota
) {}
