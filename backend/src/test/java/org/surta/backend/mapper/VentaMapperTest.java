package org.surta.backend.mapper;

import org.junit.jupiter.api.Test;
import org.surta.backend.domain.DetalleVenta;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.Pago;
import org.surta.backend.domain.Venta;
import org.surta.backend.dto.response.VentaResponse;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Prueba unitaria: sin Spring ni base de datos. */
class VentaMapperTest {

    private static Pago pago(MedioPago medio, long monto, Long recibido, Long cambio) {
        Pago p = new Pago();
        p.setMedio(medio);
        p.setMonto(monto);
        p.setRecibido(recibido);
        p.setCambio(cambio);
        return p;
    }

    @Test
    void copia_totales_detalles_y_pagos_y_suma_el_cambio_solo_del_efectivo() {
        Venta v = new Venta();
        v.setId(UUID.randomUUID());
        v.setSubtotal(5_060);
        v.setRedondeo(-10);
        v.setTotal(5_050);

        DetalleVenta d = new DetalleVenta();
        d.setProductoId(UUID.randomUUID());
        d.setCantidad(new BigDecimal("2"));
        d.setPrecioUnitario(2_530);
        d.setCostoUnitario(1_800);
        d.setSubtotal(5_060);
        v.agregarDetalle(d);

        v.agregarPago(pago(MedioPago.EFECTIVO, 3_000, 5_000L, 2_000L));
        v.agregarPago(pago(MedioPago.NEQUI, 2_050, null, null));

        VentaResponse r = VentaMapper.toResponse(v);

        assertEquals(v.getId(), r.id());
        assertEquals(5_060, r.subtotal());
        assertEquals(-10, r.redondeo());
        assertEquals(5_050, r.total());
        assertEquals(2_000, r.cambio());
        assertEquals(1, r.detalles().size());
        assertEquals(2_530, r.detalles().getFirst().precioUnitario());
        assertEquals(2, r.pagos().size());
        assertNull(r.pagos().get(1).cambio());
    }

    @Test
    void venta_sin_efectivo_tiene_cambio_cero() {
        Venta v = new Venta();
        v.agregarPago(pago(MedioPago.DAVIPLATA, 1_000, null, null));
        assertEquals(0, VentaMapper.toResponse(v).cambio());
    }
}
