package org.surta.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Respuesta mínima, sin token ni base de datos. La usan la pantalla de login (para ir despertando
 * el servidor mientras la persona escribe) y el aviso programado que no deja dormir el plan gratis de Render.
 */
@RestController
public class SaludController {

    @GetMapping("/api/salud")
    public Map<String, String> salud() {
        return Map.of("estado", "ok");
    }
}
