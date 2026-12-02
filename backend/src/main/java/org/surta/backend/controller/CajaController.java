package org.surta.backend.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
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

    @PostMapping("/abrir")
    @ResponseStatus(HttpStatus.CREATED)
    public TurnoCajaResponse abrir(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AbrirCajaRequest request) {
        return cajaService.abrir(UUID.fromString(jwt.getSubject()), request);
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
