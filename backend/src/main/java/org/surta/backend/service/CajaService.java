package org.surta.backend.service;

import org.surta.backend.dto.request.AbrirCajaRequest;
import org.surta.backend.dto.request.CerrarCajaRequest;
import org.surta.backend.dto.request.SalidaCajaRequest;
import org.surta.backend.dto.response.SalidaCajaResponse;
import org.surta.backend.dto.response.TurnoCajaResponse;

import java.util.List;
import java.util.UUID;

public interface CajaService {

    TurnoCajaResponse abrir(UUID usuarioId, AbrirCajaRequest request);

    /** El turno abierto con el efectivo que debería haber ahora en efectivoEsperado; ReglaNegocioException si la caja está cerrada. */
    TurnoCajaResponse actual();

    /** Esperado = base + efectivo cobrado + abonos en efectivo − salidas. Guarda la diferencia con lo contado. */
    TurnoCajaResponse cerrar(CerrarCajaRequest request);

    /** Saca dinero del cajón. Idempotente por id; exige caja abierta y no puede pasar el efectivo que hay. */
    SalidaCajaResponse registrarSalida(UUID usuarioId, SalidaCajaRequest request);

    /** Salidas del turno abierto, la más reciente primero. */
    List<SalidaCajaResponse> salidas();
}
