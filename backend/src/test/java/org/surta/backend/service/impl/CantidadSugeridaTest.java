package org.surta.backend.service.impl;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Prueba unitaria de la fórmula del pedido sugerido: sin Spring ni base de datos. */
class CantidadSugeridaTest {

    private static BigDecimal sugerida(String stock, String minimo, String vendido) {
        return InventarioServiceImpl.cantidadSugerida(new BigDecimal(stock), new BigDecimal(minimo), new BigDecimal(vendido));
    }

    @Test
    void sin_ventas_repone_hasta_el_doble_del_minimo() {
        assertEquals(new BigDecimal("8"), sugerida("2", "5", "0")); // objetivo 10
    }

    @Test
    void si_se_vende_mas_que_el_doble_del_minimo_repone_lo_vendido() {
        assertEquals(new BigDecimal("28"), sugerida("2", "5", "30")); // objetivo 30
    }

    @Test
    void con_stock_negativo_tambien_cubre_lo_que_se_vendio_sin_tener() {
        assertEquals(new BigDecimal("13"), sugerida("-3", "5", "0")); // 10 − (−3)
    }

    @Test
    void redondea_hacia_arriba_a_unidades_enteras() {
        assertEquals(new BigDecimal("3"), sugerida("1.5", "2", "0")); // 4 − 1,5 = 2,5 → 3
    }

    @Test
    void nunca_sugiere_negativo() {
        assertEquals(new BigDecimal("0"), sugerida("50", "5", "0"));
    }

    @Test
    void minimo_cero_y_sin_ventas_no_sugiere_nada() {
        assertEquals(new BigDecimal("0"), sugerida("0", "0", "0"));
    }
}
