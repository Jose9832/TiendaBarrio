package org.surta.backend.service;

import org.surta.backend.dto.response.ReporteDiaResponse;
import org.surta.backend.dto.response.ReporteProductoResponse;

import java.time.LocalDate;
import java.util.List;

public interface ReporteService {

    /** Un registro por cada día entre desde y hasta (incluidos), también los días sin ventas (en cero). */
    List<ReporteDiaResponse> diario(LocalDate desde, LocalDate hasta);

    /** Ranking por plata vendida, solo ventas completadas. */
    List<ReporteProductoResponse> productos(LocalDate desde, LocalDate hasta, int limite);
}
