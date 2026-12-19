package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.Cliente;
import org.surta.backend.domain.EstadoFiado;
import org.surta.backend.dto.request.ClienteRequest;
import org.surta.backend.dto.response.ClienteResponse;
import org.surta.backend.dto.response.ComprasClienteResponse;
import org.surta.backend.domain.EstadoVenta;
import org.surta.backend.domain.Venta;
import org.surta.backend.mapper.VentaMapper;
import org.surta.backend.repository.VentaRepository;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.mapper.ClienteMapper;
import org.surta.backend.repository.ClienteRepository;
import org.surta.backend.repository.MovimientoFiadoRepository;
import org.surta.backend.service.ClienteService;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClienteServiceImpl implements ClienteService {

    private final ClienteRepository clientes;
    private final MovimientoFiadoRepository movimientos;
    private final VentaRepository ventas;

    @Value("${pos.fiado.dias-mora:30}")
    private long diasMora;

    @Override
    @Transactional
    public ClienteResponse crear(ClienteRequest request) {
        Cliente c = clientes.findById(request.id()).orElseGet(() -> clientes.save(ClienteMapper.toEntity(request)));
        return respuesta(c);
    }

    @Override
    @Transactional
    public ClienteResponse actualizar(UUID id, ClienteRequest request) {
        Cliente c = buscarEntidad(id);
        ClienteMapper.actualizar(c, request);
        return respuesta(c);
    }

    @Override
    public ClienteResponse obtener(UUID id) {
        return respuesta(buscarEntidad(id));
    }

    // shortcut: calcula la cuenta de cada vecino con una consulta por vecino; pasar a una consulta agrupada si la lista se vuelve lenta.
    @Override
    public List<ClienteResponse> buscar(String texto) {
        if (texto == null || texto.isBlank())
            return clientes.findAll().stream().map(this::respuesta).filter(r -> r.saldo() > 0)
                    .sorted(Comparator.comparing(ClienteResponse::nombre)).toList();
        return clientes.buscar(texto.trim()).stream().map(this::respuesta).toList();
    }

    @Override
    public List<ClienteResponse> atrasados() {
        return clientes.findAll().stream().map(this::respuesta).filter(ClienteResponse::atrasado)
                .sorted(Comparator.comparingLong(ClienteResponse::diasSinAbonar).reversed()).toList();
    }

    @Override
    public List<ClienteResponse> todos() {
        return clientes.findAll().stream().map(this::respuesta)
                .sorted(Comparator.comparing((ClienteResponse c) -> c.nombre().toLowerCase())).toList();
    }

    @Override
    public ComprasClienteResponse compras(UUID id) {
        buscarEntidad(id);
        List<Venta> lista = ventas.findTop200ByClienteIdOrderByFechaDesc(id);
        List<Venta> validas = lista.stream().filter(v -> v.getEstado() == EstadoVenta.COMPLETADA).toList();
        return new ComprasClienteResponse(
                validas.size(),
                validas.stream().mapToLong(Venta::getTotal).sum(),
                validas.isEmpty() ? null : validas.get(0).getFecha(),
                lista.stream().map(VentaMapper::toResponse).toList());
    }

    private Cliente buscarEntidad(UUID id) {
        return clientes.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Cliente", id));
    }

    private ClienteResponse respuesta(Cliente c) {
        EstadoFiado e = EstadoFiado.calcular(movimientos.findByClienteIdOrderByFechaAsc(c.getId()), Instant.now());
        return ClienteMapper.toResponse(c, e, diasMora);
    }
}
