package org.surta.backend.service;

import org.surta.backend.dto.response.InicioResponse;

public interface InicioService {

    /** Resumen del día para el dueño: ventas y ganancia de hoy y ayer, caja y lo que hay que atender. */
    InicioResponse resumen();
}
