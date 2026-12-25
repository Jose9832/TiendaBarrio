package org.surta.backend.dto.response;

import java.util.UUID;

/** Un producto en el ranking del inicio: en cuántas ventas salió, cuánto se vendió y cuánto dejó. */
public record ReporteProductoResponse(UUID productoId, String nombre, long ventas, long vendido, long ganancia) {}
