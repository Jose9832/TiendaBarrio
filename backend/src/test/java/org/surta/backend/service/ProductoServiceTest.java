package org.surta.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.domain.Categoria;
import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.ProductoResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.repository.CategoriaRepository;
import org.surta.backend.support.IntegrationTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProductoServiceTest extends IntegrationTest {

    @Autowired CategoriaRepository categorias;

    @Test
    void crear_devuelve_el_producto_con_stock_en_cero() {
        ProductoResponse p = productoService.crear(productoRequest(UUID.randomUUID(), "Arroz", 4_000, 3_000));
        assertEquals("Arroz", p.nombre());
        assertEquals(4_000, p.precioVenta());
        assertEquals(0, BigDecimal.ZERO.compareTo(p.stock()));
    }

    @Test
    void crear_es_idempotente_por_id() {
        UUID id = UUID.randomUUID();
        productoService.crear(productoRequest(id, "Arroz", 4_000, 3_000));
        ProductoResponse otra = productoService.crear(productoRequest(id, "Otro nombre", 9_999, 1));

        assertEquals("Arroz", otra.nombre(), "un reintento no sobrescribe el producto");
    }

    @Test
    void crear_con_categoria() {
        Categoria c = new Categoria();
        c.setId(UUID.randomUUID());
        c.setNombre("Granos-" + c.getId());
        categorias.saveAndFlush(c);

        ProductoResponse p = productoService.crear(new ProductoRequest(UUID.randomUUID(), "Lenteja", null,
                c.getId(), null, 3_000, 2_000, BigDecimal.ZERO, UnidadMedida.LB, false, false));
        assertEquals(c.getId(), p.categoriaId());
    }

    @Test
    void categoria_inexistente_da_no_encontrado() {
        var r = new ProductoRequest(UUID.randomUUID(), "Lenteja", null, UUID.randomUUID(), null,
                3_000, 2_000, BigDecimal.ZERO, UnidadMedida.LB, false, false);
        assertThrows(RecursoNoEncontradoException.class, () -> productoService.crear(r));
    }

    @Test
    void actualizar_cambia_el_precio() {
        UUID id = producto("Arroz", 4_000, 3_000);
        assertEquals(4_500, productoService.actualizar(id, productoRequest(id, "Arroz", 4_500, 3_000)).precioVenta());
        assertEquals(4_500, productoService.obtener(id).precioVenta());
    }

    @Test
    void actualizar_u_obtener_inexistente_da_no_encontrado() {
        UUID id = UUID.randomUUID();
        assertThrows(RecursoNoEncontradoException.class, () -> productoService.obtener(id));
        assertThrows(RecursoNoEncontradoException.class,
                () -> productoService.actualizar(id, productoRequest(id, "X", 1, 1)));
    }

    @Test
    void buscar_por_nombre_o_alias_sin_importar_mayusculas() {
        UUID id = UUID.randomUUID();
        productoService.crear(new ProductoRequest(id, "Cerveza Águila", "pola, birra", null, null,
                3_500, 2_600, BigDecimal.ZERO, UnidadMedida.UND, false, false));

        assertTrue(productoService.buscar("POLA").stream().anyMatch(p -> p.id().equals(id)));
        assertTrue(productoService.buscar("  cerveza ").stream().anyMatch(p -> p.id().equals(id)));
        assertTrue(productoService.buscar("xyz-no-existe").isEmpty());
    }

    @Test
    void buscar_sin_texto_devuelve_solo_favoritos() {
        UUID favorito = producto("Pan", 500, 300); // productoRequest lo marca favorito
        UUID normal = UUID.randomUUID();
        productoService.crear(new ProductoRequest(normal, "Fósforos", null, null, null,
                200, 100, BigDecimal.ZERO, UnidadMedida.UND, false, false));

        var lista = productoService.buscar(null);
        assertTrue(lista.stream().anyMatch(p -> p.id().equals(favorito)));
        assertTrue(lista.stream().noneMatch(p -> p.id().equals(normal)));
        assertEquals(lista, productoService.buscar(" "));
    }
}
