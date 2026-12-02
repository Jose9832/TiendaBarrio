package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.response.TurnoCajaResponse;
import org.surta.backend.service.CajaService;

import java.util.UUID;

@RestController
@RequestMapping("/api/caja")
@RequiredArgsConstructor
public class CajaController {

    private final CajaService cajaService;

    // shortcut: el usuario llega en el header X-Usuario-Id; tomarlo del JWT cuando entre Spring Security.
    @PostMapping("/abrir")
    @ResponseStatus(HttpStatus.CREATED)
    public TurnoCajaResponse abrir(@RequestHeader("X-Usuario-Id") UUID usuarioId,
                                   @Valid @RequestBody AbrirCajaRequest request) {
        return cajaService.abrir(usuarioId, request);
    }

    @GetMapping("/actual")
    public TurnoCajaResponse actual() {
        return cajaService.actual();
    }

    @PostMapping("/cerrar")
    public TurnoCajaResponse cerrar(@Valid @RequestBody CerrarCajaRequest request) {
        return cajaService.cerrar(request);
    }
}
