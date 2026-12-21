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

    @Test
    void importar_es_solo_del_dueno_y_devuelve_el_resumen() throws Exception {
        String cuerpo = """
                {"id":"%s","filas":[
                  {"fila":2,"codigoBarras":"7701","nombre":"Atún","categoria":"Enlatados","precioVenta":5000,"costo":4000,"stock":12},
                  {"fila":3,"nombre":"Malo","precioVenta":0}]}""".formatted(UUID.randomUUID());

        enviar(post("/api/productos/importar"), cajero, cuerpo).andExpect(status().isForbidden());
        enviar(post("/api/productos/importar"), dueno, cuerpo)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creados").value(1))
                .andExpect(jsonPath("$.errores[0].fila").value(3));
    }

    @Test
    void producto_con_empaque_expone_sus_campos_en_el_catalogo() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, """
                {"id":"%s","nombre":"Huevo","precioVenta":600,"costo":450,"stockMinimo":0,"unidad":"UND",
                 "favorito":false,"codigoBarras":"770999","permiteMenudeo":true,"nombreEmpaque":"Cubeta",
                 "unidadesPorEmpaque":30,"precioEmpaque":16500}""".formatted(id))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.permiteMenudeo").value(true))
                .andExpect(jsonPath("$.unidadesPorEmpaque").value(30));

        enviar(get("/api/productos/catalogo"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='%s')].precioEmpaque".formatted(id)).value(16500))
                .andExpect(jsonPath("$[?(@.id=='%s')].codigoBarras".formatted(id)).value("770999"));
    }

    @Test
    void dueno_elimina_y_el_codigo_queda_libre() throws Exception {
        UUID id = UUID.randomUUID();
        String cuerpo = """
                {"id":"%s","nombre":"Mal creado","precioVenta":100,"costo":0,"stockMinimo":0,"unidad":"UND",
                 "favorito":false,"codigoBarras":"7702435408077"}""";
        enviar(post("/api/productos"), dueno, cuerpo.formatted(id)).andExpect(status().isCreated());

        enviar(delete("/api/productos/" + id), cajero).andExpect(status().isForbidden());
        enviar(delete("/api/productos/" + id), dueno).andExpect(status().isNoContent());

        enviar(get("/api/productos/catalogo"), cajero)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(id)).doesNotExist());
        // El mismo código se puede usar en el producto bien creado.
        enviar(post("/api/productos"), dueno, cuerpo.formatted(UUID.randomUUID())).andExpect(status().isCreated());
    }

    @Test
    void dueno_elimina_y_el_producto_sale_del_catalogo_pero_queda_en_la_base() throws Exception {
        UUID id = producto("Pan", 500, 300);
        enviar(delete("/api/productos/" + id), dueno).andExpect(status().isNoContent());
        enviar(get("/api/productos/catalogo"), cajero).andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).doesNotExist());
        enviar(get("/api/productos/fichas"), dueno).andExpect(jsonPath("$[?(@.id=='%s')]".formatted(id)).doesNotExist());
        enviar(get("/api/productos/" + id), cajero).andExpect(status().isOk()); // el historial lo sigue encontrando
    }

    @Test
    void eliminar_dos_veces_no_falla() throws Exception {
        UUID id = producto("Pan", 500, 300);
        enviar(delete("/api/productos/" + id), dueno).andExpect(status().isNoContent());
        enviar(delete("/api/productos/" + id), dueno).andExpect(status().isNoContent());
    }

    @Test
    void eliminar_producto_inexistente_responde_404() throws Exception {
        enviar(delete("/api/productos/" + UUID.randomUUID()), dueno).andExpect(status().isNotFound());
    }

    @Test
    void se_vende_por_empaque_por_defecto_y_la_ficha_trae_los_movimientos() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, """
                {"id":"%s","nombre":"Cigarrillos Rumba","precioVenta":250,"costo":130,"stockMinimo":2,"unidad":"UND",
                 "favorito":false,"permiteMenudeo":true,"nombreEmpaque":"Cajetilla","unidadesPorEmpaque":20,
                 "precioEmpaque":5000,"ventaPorDefecto":"EMPAQUE"}""".formatted(id))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ventaPorDefecto").value("EMPAQUE"));

        enviar(get("/api/productos/" + id + "/movimientos"), cajero).andExpect(status().isForbidden());
        enviar(get("/api/productos/" + id + "/movimientos"), dueno)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void sin_empaque_siempre_queda_en_preguntar() throws Exception {
        UUID id = UUID.randomUUID();
        enviar(post("/api/productos"), dueno, """
                {"id":"%s","nombre":"Pan","precioVenta":500,"costo":300,"stockMinimo":0,"unidad":"UND",
                 "favorito":false,"ventaPorDefecto":"EMPAQUE"}""".formatted(id))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ventaPorDefecto").value("PREGUNTAR"));
    }

    @Test
    void cajero_no_elimina() throws Exception {
        UUID id = producto("Pan", 500, 300);
        enviar(delete("/api/productos/" + id), cajero).andExpect(status().isForbidden());
    }

    @Test
    void eliminar_libera_el_codigo_de_barras_para_otro_producto() throws Exception {
        UUID viejo = UUID.randomUUID();
        String cuerpo = """
                {"id":"%s","nombre":"Arroz","precioVenta":2400,"costo":1900,"stockMinimo":0,"unidad":"UND",
                 "favorito":false,"codigoBarras":"7701234"}""";
        enviar(post("/api/productos"), dueno, cuerpo.formatted(viejo)).andExpect(status().isCreated());
        enviar(delete("/api/productos/" + viejo), dueno).andExpect(status().isNoContent());
        enviar(post("/api/productos"), dueno, cuerpo.formatted(UUID.randomUUID())).andExpect(status().isCreated());
    }
}
