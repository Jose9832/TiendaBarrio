package org.surta.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.MedioPago;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.*;
import org.surta.backend.dto.response.ReporteDiaResponse;
import org.surta.backend.dto.response.VentaResponse;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.service.CajaService;
import org.surta.backend.service.ProductoService;
import org.surta.backend.service.ReporteService;
import org.surta.backend.service.VentaService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Flujo completo con PostgreSQL real: abrir caja → vender → bajar stock → anular → cerrar. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class ServiciosIntegrationTest {

    @Autowired ProductoService productoService;
    @Autowired CajaService cajaService;
    @Autowired VentaService ventaService;
    @Autowired ReporteService reporteService;
    @Autowired UsuarioRepository usuarios;

    private Usuario dueno;
    private Usuario cajero;
    private UUID gaseosa;

    @BeforeEach
    void datos() {
        dueno = usuario(Rol.DUENO);
        cajero = usuario(Rol.CAJERO);
        gaseosa = productoService.crear(new ProductoRequest(UUID.randomUUID(), "Gaseosa 400", "coca", null, null,
                2_530, 1_800, BigDecimal.ONE, UnidadMedida.UND, true)).id();
    }

    private Usuario usuario(Rol rol) {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setNombre(rol.name());
        u.setUsername(rol + "-" + u.getId());
        u.setPasswordHash("hash");
        u.setRol(rol);
        return usuarios.saveAndFlush(u);
    }

    private VentaRequest venta(UUID id, String cantidad, VentaRequest.PagoRequest... pagos) {
        return new VentaRequest(id, List.of(new VentaRequest.Linea(gaseosa, new BigDecimal(cantidad))),
                List.of(pagos), null);
    }

    private static VentaRequest.PagoRequest efectivo(long monto, long recibido) {
        return new VentaRequest.PagoRequest(MedioPago.EFECTIVO, monto, recibido);
    }

    @Test
    void no_se_vende_sin_caja_abierta() {
        var e = assertThrows(ReglaNegocioException.class,
                () -> ventaService.registrar(cajero.getId(), venta(UUID.randomUUID(), "1", efectivo(2_500, 2_500))));
        assertTrue(e.getMessage().contains("abrir la caja"));
    }

    @Test
    void venta_redondea_a_50_da_cambio_baja_stock_y_es_idempotente() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        UUID id = UUID.randomUUID();

        // 2 × 2.530 = 5.060 → total 5.050 (redondeo −10)
        VentaResponse v = ventaService.registrar(cajero.getId(), venta(id, "2", efectivo(5_050, 10_000)));
        assertEquals(5_060, v.subtotal());
        assertEquals(-10, v.redondeo());
        assertEquals(5_050, v.total());
        assertEquals(4_950, v.cambio());

        var producto = productoService.obtener(gaseosa);
        assertEquals(0, new BigDecimal("-2").compareTo(producto.stock()), "vender sin stock lo deja negativo");
        assertTrue(producto.seEstaAcabando());

        // Reintento con el mismo id: no duplica la venta ni vuelve a bajar el stock
        ventaService.registrar(cajero.getId(), venta(id, "2", efectivo(5_050, 10_000)));
        assertEquals(0, new BigDecimal("-2").compareTo(productoService.obtener(gaseosa).stock()));
    }

    @Test
    void pagos_que_no_cuadran_se_rechazan() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
        assertThrows(ReglaNegocioException.class, () -> ventaService.registrar(cajero.getId(),
                venta(UUID.randomUUID(), "1", efectivo(1_000, 1_000))));
    }

    @Test
    void solo_el_dueno_anula_y_el_stock_vuelve() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
        UUID id = ventaService.registrar(cajero.getId(), venta(UUID.randomUUID(), "1",
                new VentaRequest.PagoRequest(MedioPago.NEQUI, 2_500, null))).id();
        var motivo = new AnularVentaRequest("Se equivocó de producto");

        assertThrows(ReglaNegocioException.class, () -> ventaService.anular(cajero.getId(), id, motivo));
        ventaService.anular(dueno.getId(), id, motivo);

        assertEquals(0, BigDecimal.ZERO.compareTo(productoService.obtener(gaseosa).stock()));
        assertThrows(ReglaNegocioException.class, () -> ventaService.anular(dueno.getId(), id, motivo));
    }

    @Test
    void reporte_diario_da_la_ganancia_con_el_costo_del_momento_de_la_venta() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(0));
        // 2 × 2.530 = 5.060 → total 5.050; costo 2 × 1.800 = 3.600; ganancia 1.450
        ventaService.registrar(cajero.getId(), venta(UUID.randomUUID(), "2", efectivo(5_050, 5_050)));

        // Subir el costo después no cambia la ganancia de la venta ya hecha
        productoService.actualizar(gaseosa, new ProductoRequest(gaseosa, "Gaseosa 400", "coca", null, null,
                2_530, 2_400, BigDecimal.ONE, UnidadMedida.UND, true));

        LocalDate hoy = LocalDate.now(ZoneId.of("America/Bogota"));
        List<ReporteDiaResponse> dias = reporteService.diario(hoy.minusDays(1), hoy);

        assertEquals(2, dias.size(), "ayer sin ventas también aparece, en cero");
        assertEquals(0, dias.get(0).ventas());
        ReporteDiaResponse deHoy = dias.get(1);
        assertEquals(hoy, deHoy.fecha());
        assertEquals(1, deHoy.ventas());
        assertEquals(5_050, deHoy.vendido());
        assertEquals(3_600, deHoy.costo());
        assertEquals(1_450, deHoy.ganancia());
    }

    @Test
    void cierre_calcula_esperado_y_diferencia() {
        cajaService.abrir(cajero.getId(), new AbrirCajaRequest(20_000));
        ventaService.registrar(cajero.getId(), venta(UUID.randomUUID(), "1", efectivo(2_500, 5_000)));

        var cerrado = cajaService.cerrar(new CerrarCajaRequest(22_000));
        assertEquals(22_500L, cerrado.efectivoEsperado());
        assertEquals(-500L, cerrado.diferencia());
        assertFalse(cerrado.abierto());
    }
}
