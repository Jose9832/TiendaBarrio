package org.surta.backend.controller;

import org.junit.jupiter.api.Test;
import org.surta.backend.support.ApiTest;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductoControllerTest extends ApiTest {

    private static String json(UUID id, long precio) {
        return """
                {"id":"%s","nombre":"Pan","alias":"pancito","precioVenta":%d,"costo":300,
                 "stockMinimo":0,"unidad":"UND","favorito":true}""".formatted(id, precio);
    }

    @Test
    void dueno_crea_y_actualiza() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, json(id, 500))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.stock").value(0));

        enviar(put("/api/productos/" + id), dueno, json(id, 600))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precioVenta").value(600));
    }

    @Test
    void cajero_no_crea_ni_cambia_precios() throws Exception {
        UUID id = producto("Pan", 500, 300);
        enviar(post("/api/productos"), cajero, json(UUID.randomUUID(), 500)).andExpect(status().isForbidden());
        enviar(put("/api/productos/" + id), cajero, json(id, 1)).andExpect(status().isForbidden());
    }

    @Test
    void busqueda_no_muestra_el_costo() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, json(id, 500)).andExpect(status().isCreated());

        enviar(get("/api/productos").param("q", "pancito"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].costo").doesNotExist());
    }

    @Test
    void id_de_url_distinto_al_del_cuerpo_responde_422() throws Exception {
        UUID id = producto("Pan", 500, 300);
        enviar(put("/api/productos/" + id), dueno, json(UUID.randomUUID(), 500))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void datos_invalidos_responden_400() throws Exception {
        enviar(post("/api/productos"), dueno, """
                {"nombre":"","precioVenta":-1,"costo":0,"stockMinimo":0,"unidad":"UND","favorito":false}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.precioVenta").exists());
    }

    @Test
    void producto_inexistente_responde_404() throws Exception {
        enviar(get("/api/productos/" + UUID.randomUUID()), cajero).andExpect(status().isNotFound());
    }

    @Test
    void catalogo_trae_todos_los_activos_no_solo_favoritos() throws Exception {
        UUID favorito = producto("Pan", 500, 300); // productoRequest lo crea como favorito
        UUID normal = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, """
                {"id":"%s","nombre":"Arroz","precioVenta":2400,"costo":1900,
                 "stockMinimo":5,"unidad":"UND","favorito":false}""".formatted(normal)).andExpect(status().isCreated());

        enviar(get("/api/productos/catalogo"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(favorito)).exists())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(normal)).exists())
                .andExpect(jsonPath("$[0].costo").doesNotExist());
    }

    @Test
    void fichas_traen_costo_minimo_y_proveedor_solo_para_el_dueno() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, json(id, 500)).andExpect(status().isCreated());

        enviar(get("/api/productos/fichas"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')].costo".formatted(id)).value(300))
                .andExpect(jsonPath("$[?(@.id == '%s')].stockMinimo".formatted(id)).value(0));
        enviar(get("/api/productos/fichas"), cajero).andExpect(status().isForbidden());
    }
}
