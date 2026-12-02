package org.surta.backend.service;

import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.response.TurnoCajaResponse;

import java.util.UUID;

public interface CajaService {

    TurnoCajaResponse abrir(UUID usuarioId, AbrirCajaRequest request);

    /** El turno abierto; ReglaNegocioException si la caja está cerrada. */
    TurnoCajaResponse actual();

    /** Esperado = base + efectivo cobrado + abonos en efectivo − salidas. Guarda la diferencia con lo contado. */
    TurnoCajaResponse cerrar(CerrarCajaRequest request);
}
