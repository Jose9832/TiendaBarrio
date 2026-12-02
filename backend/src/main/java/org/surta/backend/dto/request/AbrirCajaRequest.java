package org.surta.backend.dto.request;

import jakarta.validation.constraints.PositiveOrZero;

/** Efectivo con el que arranca la caja. */
public record AbrirCajaRequest(@PositiveOrZero long base) {}
