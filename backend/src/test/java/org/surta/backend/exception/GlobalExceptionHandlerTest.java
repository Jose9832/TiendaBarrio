package org.surta.backend.exception;

import jakarta.validation.Valid;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.exception.GlobalExceptionHandler;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sin Spring ni base: comprueba el código HTTP y el cuerpo de cada tipo de error. */
class GlobalExceptionHandlerTest {

    @RestController
    static class Prueba {
        @GetMapping("/regla") void regla() { throw new ReglaNegocioException("No se puede vender sin abrir la caja"); }
        @GetMapping("/nada") void nada() { throw new RecursoNoEncontradoException("Producto", UUID.randomUUID()); }
        @PostMapping("/caja") void caja(@Valid @RequestBody AbrirCajaRequest r) {}
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Prueba())
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void regla_de_negocio_da_422_con_el_mensaje() throws Exception {
        mvc.perform(get("/regla")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("No se puede vender sin abrir la caja"));
    }

    @Test
    void no_encontrado_da_404() throws Exception {
        mvc.perform(get("/nada")).andExpect(status().isNotFound());
    }

    @Test
    void validacion_da_400_con_el_campo() throws Exception {
        mvc.perform(post("/caja").contentType(MediaType.APPLICATION_JSON).content("{\"base\": -5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.base").exists());
    }

    @Test
    void json_roto_da_400() throws Exception {
        mvc.perform(post("/caja").contentType(MediaType.APPLICATION_JSON).content("{roto"))
                .andExpect(status().isBadRequest());
    }
}
