package org.surta.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.repository.UsuarioRepository;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Punta a punta por HTTP: crear producto → buscar → abrir caja → vender en efectivo → stock baja. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class ControllersIntegrationTest {

    @Autowired WebApplicationContext ctx;
    @Autowired UsuarioRepository usuarios;

    private MockMvc mvc;
    private String cajeroId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(ctx).build();
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setNombre("Cajero");
        u.setUsername("cajero-" + u.getId());
        u.setPasswordHash("hash");
        u.setRol(Rol.CAJERO);
        cajeroId = usuarios.saveAndFlush(u).getId().toString();
    }

    @Test
    void flujo_de_venta_en_efectivo() throws Exception {
        String productoId = UUID.randomUUID().toString();
        mvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"id":"%s","nombre":"Pan","alias":"pancito","precioVenta":500,"costo":300,
                         "stockMinimo":0,"unidad":"UND","favorito":true}""".formatted(productoId)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/productos").param("q", "pancito"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(productoId))
                .andExpect(jsonPath("$[0].costo").doesNotExist());

        String venta = """
                {"id":"%s","lineas":[{"productoId":"%s","cantidad":3}],
                 "pagos":[{"medio":"EFECTIVO","monto":1500,"recibido":2000}]}"""
                .formatted(UUID.randomUUID(), productoId);

        mvc.perform(post("/api/ventas").header("X-Usuario-Id", cajeroId)
                        .contentType(MediaType.APPLICATION_JSON).content(venta))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(post("/api/caja/abrir").header("X-Usuario-Id", cajeroId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"base\":10000}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ventas").header("X-Usuario-Id", cajeroId)
                        .contentType(MediaType.APPLICATION_JSON).content(venta))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(1500))
                .andExpect(jsonPath("$.cambio").value(500));

        mvc.perform(get("/api/productos/" + productoId))
                .andExpect(jsonPath("$.stock").value(-3));
    }

    @Test
    void venta_invalida_responde_400_con_los_campos() throws Exception {
        mvc.perform(post("/api/ventas").header("X-Usuario-Id", cajeroId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"lineas\":[],\"pagos\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.lineas").exists());
    }

    @Test
    void producto_inexistente_responde_404() throws Exception {
        mvc.perform(get("/api/productos/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
