package org.surta.backend.dto.response;

import org.surta.backend.domain.EstadoVenta;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.ModalidadVenta;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record VentaResponse(
        UUID id,
        Instant fecha,
        /** Quién hizo la venta. */
        UUID usuarioId,
        UUID clienteId,
        long subtotal,
        long redondeo,
        long total,
        /** Lo que hay que devolver al cliente, sumando los pagos en efectivo. */
        long cambio,
        EstadoVenta estado,
        String motivoAnulacion,
        Instant anuladaEn,
        List<Detalle> detalles,
        List<PagoResponse> pagos
) {
    /** Con modalidad EMPAQUE, cantidad son empaques y precioUnitario es el precio del empaque. */
    public record Detalle(UUID productoId, String descripcion, BigDecimal cantidad,
                          long precioUnitario, long subtotal, ModalidadVenta modalidad,
                          Integer unidadesPorEmpaque, String nombreEmpaque) {}

    public record PagoResponse(MedioPago medio, long monto, Long recibido, Long cambio) {}
}
