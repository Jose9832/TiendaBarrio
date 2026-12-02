package org.surta.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.surta.backend.dto.response.InicioResponse;
import org.surta.backend.service.InicioService;

/** Inicio del dueño: muestra la ganancia, por eso el cajero no entra. */
@RestController
@RequestMapping("/api/inicio")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DUENO')")
public class InicioController {

    private final InicioService inicioService;

    @GetMapping
    public InicioResponse resumen() {
        return inicioService.resumen();
    }
}
