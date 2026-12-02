package org.surta.backend;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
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

/** Punta a punta por HTTP con seguridad real: login → crear producto → abrir caja → vender → stock baja. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class ControllersIntegrationTest {

    @Autowired WebApplicationContext ctx;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder passwordEncoder;

    private MockMvc mvc;
    private String dueno;
    private String cajero;

    @BeforeEach
    void setUp() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(ctx)
                .addFilters(ctx.getBean("springSecurityFilterChain", Filter.class))
                .build();
        dueno = token(usuario(Rol.DUENO));
        cajero = token(usuario(Rol.CAJERO));
    }

    private String usuario(Rol rol) {
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setNombre(rol.name());
        u.setUsername(rol + "-" + u.getId());
        u.setPasswordHash(passwordEncoder.encode("clave-segura"));
        u.setRol(rol);
        return usuarios.saveAndFlush(u).getUsername();
    }

    private String token(String username) throws Exception {
        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"clave-segura\"}".formatted(username)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    private String producto(String id) {
        return """
                {"id":"%s","nombre":"Pan","alias":"pancito","precioVenta":500,"costo":300,
                 "stockMinimo":0,"unidad":"UND","favorito":true}""".formatted(id);
    }

    @Test
    void flujo_de_venta_en_efectivo() throws Exception {
        String productoId = UUID.randomUUID().toString();
        mvc.perform(post("/api/productos").header(HttpHeaders.AUTHORIZATION, dueno)
                        .contentType(MediaType.APPLICATION_JSON).content(producto(productoId)))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/productos").header(HttpHeaders.AUTHORIZATION, cajero).param("q", "pancito"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(productoId))
                .andExpect(jsonPath("$[0].costo").doesNotExist());

        String venta = """
                {"id":"%s","lineas":[{"productoId":"%s","cantidad":3}],
                 "pagos":[{"medio":"EFECTIVO","monto":1500,"recibido":2000}]}"""
                .formatted(UUID.randomUUID(), productoId);

        mvc.perform(post("/api/ventas").header(HttpHeaders.AUTHORIZATION, cajero)
                        .contentType(MediaType.APPLICATION_JSON).content(venta))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(post("/api/caja/abrir").header(HttpHeaders.AUTHORIZATION, cajero)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"base\":10000}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/ventas").header(HttpHeaders.AUTHORIZATION, cajero)
                        .contentType(MediaType.APPLICATION_JSON).content(venta))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.total").value(1500))
                .andExpect(jsonPath("$.cambio").value(500));

        mvc.perform(get("/api/productos/" + productoId).header(HttpHeaders.AUTHORIZATION, cajero))
                .andExpect(jsonPath("$.stock").value(-3));
    }

    @Test
    void sin_token_responde_401() throws Exception {
        mvc.perform(get("/api/productos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/productos").header(HttpHeaders.AUTHORIZATION, "Bearer basura"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_con_clave_errada_responde_401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"nadie\",\"password\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Usuario o contraseña incorrectos"));
    }

    @Test
    void cajero_no_crea_productos_ni_anula_ventas() throws Exception {
        mvc.perform(post("/api/productos").header(HttpHeaders.AUTHORIZATION, cajero)
                        .contentType(MediaType.APPLICATION_JSON).content(producto(UUID.randomUUID().toString())))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/ventas/" + UUID.randomUUID() + "/anular").header(HttpHeaders.AUTHORIZATION, cajero)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void dueno_crea_cajero_y_le_cambia_la_clave() throws Exception {
        String json = mvc.perform(post("/api/usuarios/cajeros").header(HttpHeaders.AUTHORIZATION, dueno)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Luisa\",\"username\":\"Luisa.Caja\",\"password\":\"clave-segura\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("CAJERO"))
                .andExpect(jsonPath("$.username").value("luisa.caja"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        String id = json.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        token("LUISA.caja"); // entra sin importar mayúsculas

        mvc.perform(post("/api/usuarios/cajeros").header(HttpHeaders.AUTHORIZATION, dueno)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Otra\",\"username\":\"luisa.caja\",\"password\":\"clave-segura\"}"))
                .andExpect(status().isUnprocessableContent());

        mvc.perform(put("/api/usuarios/" + id + "/password").header(HttpHeaders.AUTHORIZATION, dueno)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nueva\":\"otra-clave-123\"}"))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"luisa.caja\",\"password\":\"clave-segura\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"luisa.caja\",\"password\":\"otra-clave-123\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void cajero_no_gestiona_usuarios_ni_ve_ganancias() throws Exception {
        mvc.perform(get("/api/usuarios").header(HttpHeaders.AUTHORIZATION, cajero))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reportes/diario").header(HttpHeaders.AUTHORIZATION, cajero)
                        .param("desde", "2026-12-01").param("hasta", "2026-12-02"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reportes/diario").header(HttpHeaders.AUTHORIZATION, dueno)
                        .param("desde", "2026-12-01").param("hasta", "2026-12-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void venta_invalida_responde_400_con_los_campos() throws Exception {
        mvc.perform(post("/api/ventas").header(HttpHeaders.AUTHORIZATION, cajero)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"lineas\":[],\"pagos\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.id").exists())
                .andExpect(jsonPath("$.errores.lineas").exists());
    }

    @Test
    void producto_inexistente_responde_404() throws Exception {
        mvc.perform(get("/api/productos/" + UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, cajero))
                .andExpect(status().isNotFound());
    }
}
