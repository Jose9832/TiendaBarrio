package org.surta.backend.dto.response;

import java.time.Instant;
import java.util.List;

/** Lo que ha comprado un cliente. Las cuentas no incluyen ventas anuladas; la lista sí (marcadas). */
public record ComprasClienteResponse(
        long numeroCompras,
        long totalGastado,
        Instant ultimaCompra,
        List<VentaResponse> ventas
) {}
