package org.surta.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.TipoMovimiento;
import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.ImportarProductosRequest;
import org.surta.backend.dto.request.ImportarProductosRequest.Fila;
import org.surta.backend.dto.response.ImportacionResponse;
import org.surta.backend.dto.response.ProductoFichaResponse;
import org.surta.backend.repository.CategoriaRepository;
import org.surta.backend.repository.MovimientoInventarioRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ImportacionServiceTest extends IntegrationTest {

    @Autowired ImportacionService importacionService;
    @Autowired CategoriaRepository categorias;
    @Autowired MovimientoInventarioRepository movimientos;

    private Usuario dueno;

    @BeforeEach
    void datos() {
        dueno = usuario(Rol.DUENO);
    }

    private ImportacionResponse importar(UUID id, Fila... filas) {
        return importacionService.importar(dueno.getId(), new ImportarProductosRequest(id, List.of(filas)));
    }

    private ImportacionResponse importar(Fila... filas) {
        return importar(UUID.randomUUID(), filas);
    }

    private ProductoFichaResponse ficha(String nombre) {
        return productoService.fichas().stream().filter(f -> f.nombre().equals(nombre)).findFirst().orElseThrow();
    }

    @Test
    void crea_productos_nuevos_con_categoria_y_stock_inicial() {
        ImportacionResponse r = importar(
                new Fila(2, "7702001", "Arroz Diana 500 g", "Granos", 2_400L, 1_900L, new BigDecimal("24")),
                new Fila(3, null, "Panela", "granos", 2_800L, null, null));

        assertEquals(2, r.creados());
        assertTrue(r.errores().isEmpty());
        ProductoFichaResponse arroz = ficha("Arroz Diana 500 g");
        assertEquals("7702001", arroz.codigoBarras());
        assertEquals(1_900, arroz.costo());
        assertEquals(0, new BigDecimal("24").compareTo(arroz.stock()));
        assertEquals(arroz.categoriaId(), ficha("Panela").categoriaId(), "«Granos» y «granos» son la misma categoría");
        assertTrue(categorias.findByNombreIgnoreCase("GRANOS").isPresent());
        assertEquals(TipoMovimiento.INICIAL, movimientos.findAll().stream()
                .filter(m -> m.getProductoId().equals(arroz.id())).findFirst().orElseThrow().getTipo());
    }

    @Test
    void actualiza_precio_y_costo_sin_duplicar_ni_tocar_el_stock() {
        UUID pan = producto("Pan", 500, 300);
        ImportacionResponse r = importar(new Fila(2, null, "  PAN ", null, 600L, 350L, new BigDecimal("99")));

        assertEquals(0, r.creados());
        assertEquals(1, r.actualizados());
        var p = productoService.obtener(pan);
        assertEquals(600, p.precioVenta());
        assertEquals(0, BigDecimal.ZERO.compareTo(p.stock()), "el stock de un producto existente no se toca");
        assertEquals(1, productoService.fichas().stream().filter(f -> f.nombre().equalsIgnoreCase("pan")).count());
    }

    @Test
    void busca_primero_por_codigo_de_barras() {
        importar(new Fila(2, "111", "Gaseosa", null, 2_500L, null, null));
        ImportacionResponse r = importar(new Fila(2, "111", "Gaseosa 400 ml", null, 2_700L, null, null));

        assertEquals(1, r.actualizados());
        assertEquals(2_700, ficha("Gaseosa").precioVenta());
    }

    @Test
    void filas_malas_se_informan_y_las_demas_se_importan() {
        ImportacionResponse r = importar(
                new Fila(2, null, "Sin precio", null, 0L, null, null),
                new Fila(3, null, null, null, 1_000L, null, null),
                new Fila(4, null, "Bueno", null, 1_000L, null, null),
                new Fila(5, null, "Negativo", null, 1_000L, null, new BigDecimal("-1")));

        assertEquals(1, r.creados());
        assertEquals(3, r.errores().size());
        assertEquals(2, r.errores().getFirst().fila());
        assertTrue(r.errores().getFirst().mensaje().contains("$0"));
    }

    @Test
    void filas_repetidas_en_el_archivo_no_crean_dos_productos() {
        ImportacionResponse r = importar(
                new Fila(2, null, "Leche", null, 3_000L, null, new BigDecimal("5")),
                new Fila(3, null, "leche", null, 3_100L, null, new BigDecimal("5")));

        assertEquals(1, r.creados());
        assertEquals(1, r.actualizados());
        assertEquals(3_100, ficha("Leche").precioVenta());
        assertEquals(0, new BigDecimal("5").compareTo(ficha("Leche").stock()));
    }

    @Test
    void no_mezcla_codigos_distintos_ni_actualiza_un_nombre_ambiguo() {
        ImportacionResponse r = importar(
                new Fila(2, "111", "Leche", null, 3_000L, null, new BigDecimal("5")),
                new Fila(3, "222", "Leche", null, 4_000L, null, new BigDecimal("8")),
                new Fila(4, null, "Leche", null, 9_000L, null, null));

        assertEquals(2, r.creados());
        assertEquals(0, r.actualizados());
        assertEquals(4, r.errores().getFirst().fila());
        var primera = productoService.buscar("111").getFirst();
        var segunda = productoService.buscar("222").getFirst();
        assertNotEquals(primera.id(), segunda.id());
        assertEquals(3_000, primera.precioVenta());
        assertEquals(4_000, segunda.precioVenta());
        assertEquals(0, new BigDecimal("5").compareTo(primera.stock()));
        assertEquals(0, new BigDecimal("8").compareTo(segunda.stock()));
    }

    @Test
    void convierte_cantidad_precio_y_costo_de_kilos_y_gramos() {
        var r = importar(
                new Fila(2, "111", "Pollo", null, 9_000L, 6_000L, new BigDecimal("10"), "KG"),
                new Fila(3, "222", "Queso", null, 25L, 18L, new BigDecimal("750"), "G"));

        assertEquals(2, r.creados());
        var pollo = ficha("Pollo");
        assertEquals(UnidadMedida.LB, pollo.unidad());
        assertEquals(4_500, pollo.precioVenta());
        assertEquals(3_000, pollo.costo());
        assertEquals(0, new BigDecimal("20").compareTo(pollo.stock()));
        var queso = ficha("Queso");
        assertEquals(UnidadMedida.LB, queso.unidad());
        assertEquals(12_500, queso.precioVenta());
        assertEquals(9_000, queso.costo());
        assertEquals(0, new BigDecimal("1.5").compareTo(queso.stock()));

        importar(new Fila(2, "111", "Pollo", null, 10_000L, 8_000L, new BigDecimal("1"), "KG"));
        var actualizado = ficha("Pollo");
        assertEquals(5_000, actualizado.precioVenta());
        assertEquals(4_000, actualizado.costo());
        assertEquals(0, new BigDecimal("20").compareTo(actualizado.stock()));
    }

    @Test
    void repetir_la_misma_importacion_no_suma_otra_vez_el_stock() {
        UUID id = UUID.randomUUID();
        Fila f = new Fila(2, "222", "Atún", null, 5_000L, 4_000L, new BigDecimal("10"));
        importar(id, f);
        ImportacionResponse otra = importar(id, f);

        assertEquals(0, otra.creados());
        assertEquals(1, otra.sinCambios());
        assertEquals(0, new BigDecimal("10").compareTo(ficha("Atún").stock()));
    }

    @Test
    void lo_que_se_pesa_entra_por_libra() {
        importar(new Fila(2, "99920066", "Papa Pastusa", "Frutas y Verduras", 1_800L, null, null, "GRAMAJE"),
                new Fila(3, "99920733", "Pollo", "Carnes", 9_000L, null, null, "KG"),
                new Fila(4, "99920159", "Huevo AA", "Huevos", 600L, null, null, "PZA"),
                new Fila(5, null, "Hielo", null, 1_000L, null, null, null));

        assertEquals(org.surta.backend.domain.UnidadMedida.LB, ficha("Papa Pastusa").unidad());
        assertEquals(org.surta.backend.domain.UnidadMedida.LB, ficha("Pollo").unidad());
        assertEquals(org.surta.backend.domain.UnidadMedida.UND, ficha("Huevo AA").unidad());
        assertEquals(org.surta.backend.domain.UnidadMedida.UND, ficha("Hielo").unidad());
    }
}
