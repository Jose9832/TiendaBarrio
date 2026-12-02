package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.AnularVentaRequest;
import org.surta.backend.dto.request.VentaRequest;
import org.surta.backend.dto.response.ReporteDiaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReporteServiceTest extends IntegrationTest {

    @Autowired ReporteService reporteService;
    @Autowired VentaService ventaService;
    @Autowired CajaService cajaService;

    private final LocalDate hoy = LocalDate.now(ZoneId.of("America/Bogota"));
    private Usuario cajero;
    private UUID gaseosa; // precio 2.530, costo 1.800

    @BeforeEach
    void datos() {
        cajero = usuario(Rol.CAJERO);
        gaseosa = producto("Gaseosa 400", 2_530, 1_800);
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
    }

    private UUID vender(String cantidad, long total) {
        return ventaService.registrar(cajero.getId(), new VentaRequest(UUID.randomUUID(),
                List.of(new VentaRequest.Linea(gaseosa, new BigDecimal(cantidad), null, null)),
                List.of(new VentaRequest.PagoRequest(MedioPago.NEQUI, total, null)), null, null)).id();
    }

    private ReporteDiaResponse deHoy() {
        return reporteService.diario(hoy, hoy).getFirst();
    }

    @Test
    void ganancia_es_lo_vendido_menos_el_costo() {
        vender("2", 5_050); // 5.060 redondeado a 5.050; costo 3.600
        vender("1", 2_500); // 2.530 redondeado a 2.500; costo 1.800

        ReporteDiaResponse r = deHoy();
        assertEquals(hoy, r.fecha());
        assertEquals(2, r.ventas());
        assertEquals(7_550, r.vendido());
        assertEquals(5_400, r.costo());
        assertEquals(2_150, r.ganancia());
    }

    @Test
    void cambiar_el_costo_despues_no_cambia_la_ganancia_historica() {
        vender("2", 5_050);
        productoService.actualizar(gaseosa, productoRequest(gaseosa, "Gaseosa 400", 2_530, 2_400));
        assertEquals(1_450, deHoy().ganancia());
    }

    @Test
    void ventas_anuladas_no_cuentan() {
        Usuario dueno = usuario(Rol.DUENO);
        UUID id = vender("1", 2_500);
        ventaService.anular(dueno.getId(), id, new AnularVentaRequest("Error"));

        ReporteDiaResponse r = deHoy();
        assertEquals(0, r.ventas());
        assertEquals(0, r.vendido());
    }

    @Test
    void trae_un_registro_por_dia_y_los_dias_sin_ventas_en_cero() {
        vender("1", 2_500);
        List<ReporteDiaResponse> dias = reporteService.diario(hoy.minusDays(2), hoy);

        assertEquals(List.of(hoy.minusDays(2), hoy.minusDays(1), hoy), dias.stream().map(ReporteDiaResponse::fecha).toList());
        assertEquals(new ReporteDiaResponse(hoy.minusDays(1), 0, 0, 0, 0), dias.get(1));
        assertEquals(1, dias.get(2).ventas());
    }

    @Test
    void rango_invalido_se_rechaza() {
        assertThrows(ReglaNegocioException.class, () -> reporteService.diario(hoy, hoy.minusDays(1)));
        assertThrows(ReglaNegocioException.class, () -> reporteService.diario(hoy.minusDays(400), hoy));
    }
}
