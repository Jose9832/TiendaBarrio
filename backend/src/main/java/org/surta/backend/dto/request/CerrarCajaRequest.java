package org.surta.backend.dto.request;

import jakarta.validation.constraints.PositiveOrZero;

/** Efectivo que se contó físicamente al cerrar. */
public record CerrarCajaRequest(@PositiveOrZero long efectivoContado) {}
