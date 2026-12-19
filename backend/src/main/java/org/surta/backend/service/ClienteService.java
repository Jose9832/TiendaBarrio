package org.surta.backend.service;

import org.surta.backend.dto.request.ClienteRequest;
import org.surta.backend.dto.response.ClienteResponse;
import org.surta.backend.dto.response.ComprasClienteResponse;

import java.util.List;
import java.util.UUID;

/** Vecinos que compran fiado, con su cuenta (saldo, disponible, días sin abonar). */
public interface ClienteService {

    /** Idempotente: si el id ya existe devuelve el vecino guardado. */
    ClienteResponse crear(ClienteRequest request);

    ClienteResponse actualizar(UUID id, ClienteRequest request);

    ClienteResponse obtener(UUID id);

    /** Por nombre o apodo; sin texto devuelve todos los que deben algo. */
    List<ClienteResponse> buscar(String texto);

    /** Los que deben y pasaron los días permitidos sin abonar, del más atrasado al menos. */
    List<ClienteResponse> atrasados();

    /** Todos los clientes, por nombre (pestaña Clientes). */
    List<ClienteResponse> todos();

    /** Historial de compras del cliente. */
    ComprasClienteResponse compras(UUID id);
}
