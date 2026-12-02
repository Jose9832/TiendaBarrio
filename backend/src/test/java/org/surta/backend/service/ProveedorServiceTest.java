package org.surta.backend.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.surta.backend.dto.request.ProveedorRequest;
import org.surta.backend.dto.response.ProveedorResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.support.IntegrationTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProveedorServiceTest extends IntegrationTest {

    @Autowired ProveedorService proveedorService;

    private ProveedorRequest request(UUID id, String nombre) {
        return new ProveedorRequest(id, nombre, "3001112233", "Calle 10", true);
    }

    @Test
    void crear_limpia_el_nombre_y_es_idempotente() {
        UUID id = UUID.randomUUID();
        assertEquals("La 14", proveedorService.crear(request(id, "  La 14  ")).nombre());
        assertEquals("La 14", proveedorService.crear(request(id, "Otro")).nombre());
    }

    @Test
    void actualizar_cambia_los_datos() {
        UUID id = proveedorService.crear(request(UUID.randomUUID(), "La 14")).id();
        ProveedorResponse r = proveedorService.actualizar(id, new ProveedorRequest(id, "La 14", "3009998877", null, false));
        assertEquals("3009998877", r.telefono());
        assertFalse(r.activo());
    }

    @Test
    void actualizar_inexistente_da_no_encontrado() {
        UUID id = UUID.randomUUID();
        assertThrows(RecursoNoEncontradoException.class, () -> proveedorService.actualizar(id, request(id, "X")));
    }

    @Test
    void listar_incluye_los_creados() {
        UUID id = proveedorService.crear(request(UUID.randomUUID(), "La 14")).id();
        assertTrue(proveedorService.listar().stream().anyMatch(p -> p.id().equals(id)));
    }
}
