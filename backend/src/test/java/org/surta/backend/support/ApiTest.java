package org.surta.backend.support;

import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.surta.backend.domain.Rol;
import org.surta.backend.security.IntentosLogin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de las pruebas HTTP: MockMvc con el filtro de Spring Security real,
 * y un token de dueño y otro de cajero listos para usar.
 */
public abstract class ApiTest extends IntegrationTest {

    @Autowired private WebApplicationContext ctx;

    protected MockMvc mvc;
    protected String dueno;
    protected String cajero;

    @BeforeEach
    void prepararApi() throws Exception {
        ctx.getBean(IntentosLogin.class).reiniciar(); // cada prueba empieza sin bloqueos de claves
        mvc = MockMvcBuilders.webAppContextSetup(ctx)
                .addFilters(ctx.getBean("springSecurityFilterChain", Filter.class))
                .build();
        dueno = token(usuario(Rol.DUENO).getUsername());
        cajero = token(usuario(Rol.CAJERO).getUsername());
    }

    /** Hace login y devuelve "Bearer ...". */
    protected String token(String username) throws Exception {
        String json = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(login(username, CLAVE)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + campo(json, "token");
    }

    protected static String login(String username, String password) {
        return "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password);
    }

    /** Ejecuta la petición con el token (puede ser null) y, si hay cuerpo, como JSON. */
    protected ResultActions enviar(MockHttpServletRequestBuilder req, String token, String json) throws Exception {
        if (token != null) req.header(HttpHeaders.AUTHORIZATION, token);
        if (json != null) req.contentType(MediaType.APPLICATION_JSON).content(json);
        return mvc.perform(req);
    }

    protected ResultActions enviar(MockHttpServletRequestBuilder req, String token) throws Exception {
        return enviar(req, token, null);
    }

    /** Lee un campo de texto de un JSON plano (suficiente para ids y tokens). */
    protected static String campo(String json, String nombre) {
        return json.replaceAll(".*\"" + nombre + "\":\"([^\"]+)\".*", "$1");
    }
}
