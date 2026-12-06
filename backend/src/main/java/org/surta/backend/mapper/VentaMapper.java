package org.surta.backend.mapper;

import org.surta.backend.domain.Pago;
import org.surta.backend.domain.Venta;
import org.surta.backend.dto.response.VentaResponse;

/** Solo salida: la entidad Venta la arma el servicio, porque precios y total salen de la base. */
public final class VentaMapper {

    private VentaMapper() {}

    public static VentaResponse toResponse(Venta v) {
        return new VentaResponse(
                v.getId(),
                v.getFecha(),
                v.getUsuarioId(),
                v.getClienteId(),
                v.getSubtotal(),
                v.getRedondeo(),
                v.getTotal(),
                v.getPagos().stream().mapToLong(p -> p.getCambio() == null ? 0 : p.getCambio()).sum(),
                v.getEstado(),
                v.getMotivoAnulacion(),
                v.getAnuladaEn(),
                v.getDetalles().stream()
                        .map(d -> new VentaResponse.Detalle(d.getProductoId(), d.getDescripcion(),
                                d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal(), d.getModalidad(),
                                d.getUnidadesPorEmpaque(), d.getNombreEmpaque()))
                        .toList(),
                v.getPagos().stream().map(VentaMapper::pago).toList());
    }

    private static VentaResponse.PagoResponse pago(Pago p) {
        return new VentaResponse.PagoResponse(p.getMedio(), p.getMonto(), p.getRecibido(), p.getCambio());
    }
}
