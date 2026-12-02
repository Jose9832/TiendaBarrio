package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.SalidaCaja;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.TurnoCajaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.SalidaCajaRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CajaServiceTest extends IntegrationTest {

    @Autowired CajaService cajaService;
    @Autowired VentaService ventaService;
    @Autowired SalidaCajaRepository salidas;

    private Usuario cajero;
    private UUID pan; // precio 2.500

    @BeforeEach
    void datos() {
        cajero = usuario(Rol.CAJERO);
        pan = producto("Pan", 2_500, 1_500);
    }

    private UUID vender(MedioPago medio, long monto, Long recibido) {
        return ventaService.registrar(cajero.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(pan, BigDecimal.ONE)),
                List.of(new VentaRequest.PagoRequest(medio, monto, recibido)), null, null)).id();
    }

    @Test
    void abrir_deja_la_caja_abierta_con_su_base() {
        TurnoCajaResponse t = cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        assertTrue(t.abierto());
        assertEquals(20_000, t.base());
        assertEquals(cajero.getId(), t.usuarioId());
        assertEquals(t.id(), cajaService.actual().id());
    }

    @Test
    void no_se_abren_dos_cajas() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
        assertThrows(ReglaNegocioException.class, () -> cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0)));
    }

    @Test
    void sin_caja_abierta_no_hay_actual_ni_cierre() {
        assertThrows(ReglaNegocioException.class, () -> cajaService.actual());
        assertThrows(ReglaNegocioException.class, () -> cajaService.cerrar(new CerrarCajaRequest(0)));
    }

    @Test
    void cierre_esperado_es_base_mas_efectivo_menos_salidas() {
        TurnoCajaResponse t = cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        vender(MedioPago.EFECTIVO, 2_500, 5_000L); // entra 2.500 (el cambio no cuenta)
        vender(MedioPago.NEQUI, 2_500, null);       // digital: no es efectivo en caja
        salidas.saveAndFlush(new SalidaCaja(UUID.randomUUID(), t.id(), cajero.getId(), 1_000, "Hielo", Instant.now()));

        TurnoCajaResponse cerrado = cajaService.cerrar(new CerrarCajaRequest(21_000));

        assertEquals(21_500L, cerrado.efectivoEsperado());
        assertEquals(21_000L, cerrado.efectivoContado());
        assertEquals(-500L, cerrado.diferencia());
        assertFalse(cerrado.abierto());
        assertNotNull(cerrado.cerradoEn());
    }

    @Test
    void venta_anulada_no_cuenta_en_el_efectivo_esperado() {
        Usuario dueno = usuario(Rol.DUENO);
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(10_000));
        UUID id = vender(MedioPago.EFECTIVO, 2_500, 2_500L);
        ventaService.anular(dueno.getId(), id, new AnularVentaRequest("Devolución"));

        assertEquals(10_000L, cajaService.cerrar(new CerrarCajaRequest(10_000)).efectivoEsperado());
    }
}
