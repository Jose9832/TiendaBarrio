package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.request.SalidaCajaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.SalidaCajaResponse;
import org.surta.backend.dto.response.TurnoCajaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CajaServiceTest extends IntegrationTest {

    @Autowired CajaService cajaService;
    @Autowired VentaService ventaService;

    private Usuario cajero;
    private UUID pan; // precio 2.500

    @BeforeEach
    void datos() {
        cajero = usuario(Rol.CAJERO);
        pan = producto("Pan", 2_500, 1_500);
    }

    private UUID vender(MedioPago medio, long monto, Long recibido) {
        return ventaService.registrar(cajero.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(pan, BigDecimal.ONE, null, null)),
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
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        vender(MedioPago.EFECTIVO, 2_500, 5_000L); // entra 2.500 (el cambio no cuenta)
        vender(MedioPago.NEQUI, 2_500, null);       // digital: no es efectivo en caja
        salida(1_000, "Hielo");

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

    // --- Salidas de caja ---

    private SalidaCajaResponse salida(long monto, String motivo) {
        return cajaService.registrarSalida(cajero.getId(), new SalidaCajaRequest(UUID.randomUUID(), monto, motivo));
    }

    @Test
    void actual_muestra_el_efectivo_que_hay_ahora_en_el_cajon() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        vender(MedioPago.EFECTIVO, 2_500, 2_500L);
        salida(3_000, "Pago al de los huevos");

        assertEquals(19_500L, cajaService.actual().efectivoEsperado());
    }

    @Test
    void salida_queda_registrada_en_el_turno() {
        TurnoCajaResponse t = cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        SalidaCajaResponse s = salida(5_000, "  Pago al proveedor de huevos  ");

        assertEquals(t.id(), s.turnoCajaId());
        assertEquals(cajero.getId(), s.usuarioId());
        assertEquals("Pago al proveedor de huevos", s.motivo());
        assertEquals(List.of(s.id()), cajaService.salidas().stream().map(SalidaCajaResponse::id).toList());
    }

    @Test
    void salida_es_idempotente_por_id() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        var req = new SalidaCajaRequest(UUID.randomUUID(), 5_000, "Gas");
        cajaService.registrarSalida(cajero.getId(), req);
        cajaService.registrarSalida(cajero.getId(), req);

        assertEquals(1, cajaService.salidas().size());
        assertEquals(15_000L, cajaService.actual().efectivoEsperado());
    }

    @Test
    void salidas_salen_de_la_mas_reciente_a_la_mas_vieja() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        UUID primera = salida(1_000, "Primera").id();
        UUID segunda = salida(1_000, "Segunda").id();
        assertEquals(List.of(segunda, primera), cajaService.salidas().stream().map(SalidaCajaResponse::id).toList());
    }

    @Test
    void se_puede_sacar_todo_el_efectivo_pero_no_mas() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(10_000));
        salida(10_000, "Consignación");
        var e = assertThrows(ReglaNegocioException.class, () -> salida(1, "Una más"));
        assertTrue(e.getMessage().contains("solo hay $0"));
    }

    @Test
    void sin_caja_abierta_no_hay_salidas() {
        assertThrows(ReglaNegocioException.class, () -> salida(1_000, "Gas"));
        assertThrows(ReglaNegocioException.class, () -> cajaService.salidas());
    }
}
