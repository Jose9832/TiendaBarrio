package org.surta.backend.dto.response;

import java.time.LocalDate;

/** Un día del historial. ganancia = vendido − costo (el redondeo ya está descontado del vendido). */
public record ReporteDiaResponse(LocalDate fecha, long ventas, long vendido, long costo, long ganancia) {}
