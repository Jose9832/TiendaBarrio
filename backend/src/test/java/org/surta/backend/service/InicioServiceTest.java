package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.*;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.ClienteRequest;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.InicioResponse;
import org.surta.backend.dto.response.InicioResponse.Pendiente;
import org.surta.backend.dto.response.InicioResponse.TipoPendiente;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.repository.TurnoCajaRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InicioServiceTest extends IntegrationTest {

    @Autowired InicioService inicioService;
    @Autowired CajaService cajaService;
    @Autowired VentaService ventaService;
    @Autowired ClienteService clienteService;
    @Autowired TurnoCajaRepository turnos;
    @Autowired MovimientoFiadoRepository movimientosFiado;

    private final LocalDate hoy = LocalDate.now(ZoneId.of("America/Bogota"));
    private Usuario cajero;

    @BeforeEach
    void datos() {
        cajero = usuario(Rol.CAJERO);
    }

    private List<TipoPendiente> tipos(InicioResponse r) {
        return r.paraAtender().stream().map(Pendiente::tipo).toList();
    }

    private Pendiente pendiente(InicioResponse r, TipoPendiente tipo) {
        return r.paraAtender().stream().filter(p -> p.tipo() == tipo).findFirst().orElseThrow();
    }

    @Test
    void sin_caja_abierta_avisa_y_no_trae_caja() {
        InicioResponse r = inicioService.resumen();
        assertNull(r.caja());
        assertTrue(tipos(r).contains(TipoPendiente.CAJA_CERRADA));
    }

    @Test
    void trae_ventas_y_ganancia_de_hoy_y_ayer_y_el_efectivo_en_caja() {
        UUID pan = productoService.crear(new ProductoRequest(UUID.randomUUID(), "Pan", null, null, null,
                2_500, 1_500, BigDecimal.ZERO, UnidadMedida.UND, false, false)).id();
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(10_000));
        ventaService.registrar(cajero.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(pan, new BigDecimal("2"), null, null)),
                List.of(new VentaRequest.PagoRequest(MedioPago.EFECTIVO, 5_000, 5_000L)), null, null));

        InicioResponse r = inicioService.resumen();

        assertEquals(hoy, r.fecha());
        assertEquals(hoy, r.hoy().fecha());
        assertEquals(hoy.minusDays(1), r.ayer().fecha());
        assertEquals(1, r.hoy().ventas());
        assertEquals(5_000, r.hoy().vendido());
        assertEquals(2_000, r.hoy().ganancia());
        assertEquals(15_000L, r.caja().efectivoEsperado());
        assertFalse(tipos(r).contains(TipoPendiente.CAJA_CERRADA));
        assertFalse(tipos(r).contains(TipoPendiente.CAJA_SIN_CERRAR));
    }

    @Test
    void caja_abierta_desde_un_dia_anterior_pide_cerrarla() {
        TurnoCaja t = new TurnoCaja();
        t.setId(UUID.randomUUID());
        t.setUsuarioId(cajero.getId());
        t.setAbiertoEn(Instant.now().minus(Duration.ofDays(2)));
        t.setBase(0);
        turnos.saveAndFlush(t);

        assertTrue(tipos(inicioService.resumen()).contains(TipoPendiente.CAJA_SIN_CERRAR));
    }

    @Test
    void avisa_fiados_atrasados_con_el_total_que_deben() {
        UUID carlos = clienteService.crear(new ClienteRequest(UUID.randomUUID(), "Carlos", null, null, 100_000, false)).id();
        movimientosFiado.saveAndFlush(new MovimientoFiado(UUID.randomUUID(), carlos, TipoMovimientoFiado.CARGO,
                45_000, null, null, cajero.getId(), null, Instant.now().minus(Duration.ofDays(40)), null));

        Pendiente p = pendiente(inicioService.resumen(), TipoPendiente.FIADO_ATRASADO);
        assertEquals(1, p.cantidad());
        assertEquals("1 vecino lleva mucho sin abonar ($45000 en total)", p.mensaje());
    }

    @Test
    void avisa_productos_que_se_estan_acabando() {
        producto("Arroz", 3_000, 2_000); // mínimo 1, stock 0
        producto("Panela", 2_000, 1_000);

        Pendiente p = pendiente(inicioService.resumen(), TipoPendiente.SE_ESTA_ACABANDO);
        assertEquals(2, p.cantidad());
        assertEquals("2 productos se están acabando", p.mensaje());
    }

    @Test
    void con_caja_abierta_hoy_y_todo_al_dia_no_hay_pendientes() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
        assertEquals(List.of(), inicioService.resumen().paraAtender());
    }
}
