package org.surta.backend.service;

import org.surta.backend.dto.request.AbonoRequest;
import org.surta.backend.dto.request.LoginRequest;
import org.surta.backend.dto.response.MovimientoFiadoResponse;

import java.util.List;
import java.util.UUID;

/** Cargos, abonos e historial de la cuenta de un vecino. Nada se edita: todo se registra. */
public interface FiadoService {

    /**
     * Carga a la cuenta del vecino la parte fiada de una venta (la venta ya debe estar guardada).
     * Si pasa el límite o el vecino está en mora hace falta autorización: la da el vendedor si es
     * dueño, o la clave del dueño en {@code autorizacion}. Si no, lanza AutorizacionRequeridaException.
     */
    void cargar(UUID clienteId, UUID ventaId, long monto, UUID vendedorId, LoginRequest autorizacion);

    /** Al anular una venta: devuelve a la cuenta lo que se había fiado en ella. */
    void revertir(UUID ventaId, UUID usuarioId);

    /** Idempotente por id. No puede superar lo que debe; en efectivo exige la caja abierta. */
    MovimientoFiadoResponse abonar(UUID clienteId, UUID usuarioId, AbonoRequest request);

    /** Historial del vecino, lo más reciente primero. */
    List<MovimientoFiadoResponse> movimientos(UUID clienteId);
}
