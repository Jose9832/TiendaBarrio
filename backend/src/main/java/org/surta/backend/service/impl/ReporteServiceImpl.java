package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.dto.response.ReporteDiaResponse;
import org.surta.backend.dto.response.ReporteProductoResponse;
import java.util.UUID;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.repository.VentaRepository;
import org.surta.backend.service.ReporteService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReporteServiceImpl implements ReporteService {

    private final VentaRepository ventas;

    /** Zona de la tienda: define dónde termina un día (una venta a las 8 p. m. es de hoy, no de mañana UTC). */
    @Value("${pos.zona:America/Bogota}")
    private String zona;

    @Override
    public List<ReporteDiaResponse> diario(LocalDate desde, LocalDate hasta) {
        validar(desde, hasta);
        ZoneId z = ZoneId.of(zona);
        Map<LocalDate, ReporteDiaResponse> porDia = new HashMap<>();
        for (Object[] f : ventas.resumenPorDia(desde.atStartOfDay(z).toInstant(),
                hasta.plusDays(1).atStartOfDay(z).toInstant(), zona)) {
            LocalDate dia = LocalDate.parse((String) f[0]);
            long vendido = ((Number) f[2]).longValue();
            long costo = ((Number) f[3]).longValue();
            porDia.put(dia, new ReporteDiaResponse(dia, ((Number) f[1]).longValue(), vendido, costo, vendido - costo));
        }
        return desde.datesUntil(hasta.plusDays(1))
                .map(d -> porDia.getOrDefault(d, new ReporteDiaResponse(d, 0, 0, 0, 0)))
                .toList();
    }

    @Override
    public List<ReporteProductoResponse> productos(LocalDate desde, LocalDate hasta, int limite) {
        validar(desde, hasta);
        if (limite < 1 || limite > 50) throw new ReglaNegocioException("El límite va de 1 a 50");
        ZoneId z = ZoneId.of(zona);
        return ventas.rankingProductos(desde.atStartOfDay(z).toInstant(), hasta.plusDays(1).atStartOfDay(z).toInstant(), limite)
                .stream()
                .map(f -> {
                    long vendido = ((Number) f[3]).longValue();
                    return new ReporteProductoResponse(UUID.fromString(f[0].toString()), (String) f[1],
                            ((Number) f[2]).longValue(), vendido, vendido - ((Number) f[4]).longValue());
                })
                .toList();
    }

    private static void validar(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) throw new ReglaNegocioException("La fecha final es anterior a la inicial");
        if (ChronoUnit.DAYS.between(desde, hasta) > 366) throw new ReglaNegocioException("El rango máximo es un año");
    }
}
