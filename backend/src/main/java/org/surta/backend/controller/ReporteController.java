package org.surta.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.surta.backend.dto.response.ReporteDiaResponse;
import org.surta.backend.service.ReporteService;

import java.time.LocalDate;
import java.util.List;

/** Ganancias: solo el dueño (el cajero no ve la ganancia). */
@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
@PreAuthorize("hasRole('DUENO')")
public class ReporteController {

    private final ReporteService reporteService;

    /** Ej.: /api/reportes/diario?desde=2026-12-01&hasta=2026-12-02 → ayer y hoy. */
    @GetMapping("/diario")
    public List<ReporteDiaResponse> diario(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                           @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return reporteService.diario(desde, hasta);
    }
}
