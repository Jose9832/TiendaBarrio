package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.Proveedor;
import org.surta.backend.dto.request.ProveedorRequest;
import org.surta.backend.dto.response.ProveedorResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.mapper.ProveedorMapper;
import org.surta.backend.repository.ProveedorRepository;
import org.surta.backend.service.ProveedorService;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProveedorServiceImpl implements ProveedorService {

    private final ProveedorRepository proveedores;

    @Override
    @Transactional
    public ProveedorResponse crear(ProveedorRequest request) {
        Proveedor p = proveedores.findById(request.id())
                .orElseGet(() -> proveedores.save(ProveedorMapper.toEntity(request)));
        return ProveedorMapper.toResponse(p);
    }

    @Override
    @Transactional
    public ProveedorResponse actualizar(UUID id, ProveedorRequest request) {
        Proveedor p = proveedores.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Proveedor", id));
        ProveedorMapper.actualizar(p, request);
        return ProveedorMapper.toResponse(p);
    }

    @Override
    public List<ProveedorResponse> listar() {
        return proveedores.findAllByOrderByNombre().stream().map(ProveedorMapper::toResponse).toList();
    }
}
