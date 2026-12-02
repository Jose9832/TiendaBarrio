package org.surta.backend.mapper;

import org.junit.jupiter.api.Test;
import org.surta.backend.domain.Categoria;
import org.surta.backend.domain.Producto;
import org.surta.backend.domain.UnidadMedida;
import org.surta.backend.dto.request.ProductoRequest;
import org.surta.backend.dto.response.ProductoResponse;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Prueba unitaria: sin Spring ni base de datos. */
class ProductoMapperTest {

    private final ProductoRequest request = new ProductoRequest(UUID.randomUUID(), "  Arroz  ", "arrocito",
            null, UUID.randomUUID(), 4_000, 3_000, new BigDecimal("5"), UnidadMedida.LB, true, false);

    @Test
    void to_entity_copia_los_campos_y_limpia_el_nombre() {
        Categoria c = new Categoria();
        c.setId(UUID.randomUUID());

        Producto p = ProductoMapper.toEntity(request, c);

        assertEquals(request.id(), p.getId());
        assertEquals("Arroz", p.getNombre());
        assertEquals("arrocito", p.getAlias());
        assertSame(c, p.getCategoria());
        assertEquals(request.proveedorId(), p.getProveedorId());
        assertEquals(4_000, p.getPrecioVenta());
        assertEquals(3_000, p.getCosto());
        assertEquals(UnidadMedida.LB, p.getUnidad());
        assertTrue(p.isFavorito());
        assertTrue(p.isActivo());
    }

    @Test
    void actualizar_no_toca_id_ni_activo() {
        Producto p = new Producto();
        UUID original = UUID.randomUUID();
        p.setId(original);
        p.setActivo(false);

        ProductoMapper.actualizar(p, request, null);

        assertEquals(original, p.getId());
        assertFalse(p.isActivo());
        assertNull(p.getCategoria());
    }

    @Test
    void to_response_marca_se_esta_acabando_cuando_el_stock_llega_al_minimo() {
        Producto p = ProductoMapper.toEntity(request, null);

        ProductoResponse sobra = ProductoMapper.toResponse(p, new BigDecimal("5.001"));
        ProductoResponse justo = ProductoMapper.toResponse(p, new BigDecimal("5"));
        ProductoResponse negativo = ProductoMapper.toResponse(p, new BigDecimal("-2"));

        assertFalse(sobra.seEstaAcabando());
        assertTrue(justo.seEstaAcabando());
        assertTrue(negativo.seEstaAcabando());
        assertNull(sobra.categoriaId());
    }
}
