package org.surta.backend.service;

import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.VentaResponse;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface VentaService {

    /**
     * Calcula el total (con redondeo), valida los pagos, guarda la venta y baja el stock.
     * Idempotente por id: un reintento devuelve la venta ya guardada.
     */
    VentaResponse registrar(UUID usuarioId, VentaRequest request);

    VentaResponse obtener(UUID id);

    /** Ventas de un día (en pos.zona), las más recientes primero; incluye las anuladas. */
    List<VentaResponse> delDia(LocalDate fecha);

    /** Solo el dueño, con motivo. El stock vuelve con un movimiento inverso. */
    VentaResponse anular(UUID usuarioId, UUID ventaId, AnularVentaRequest request);
}
