package org.surta.backend.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.surta.backend.security.UsuarioActual;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.Rol;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.CambiarPasswordRequest;
import org.surta.backend.dto.request.CrearCajeroRequest;
import org.surta.backend.dto.response.UsuarioResponse;
import org.surta.backend.exception.RecursoNoEncontradoException;
import org.surta.backend.exception.ReglaNegocioException;
import org.surta.backend.mapper.UsuarioMapper;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.service.UsuarioService;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioServiceImpl implements UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;

    @Override
    public List<UsuarioResponse> listar() {
        return usuarios.findAllByOrderByNombre().stream().map(UsuarioMapper::toResponse).toList();
    }

    @Override
    @Transactional
    public UsuarioResponse crearCajero(CrearCajeroRequest request) {
        String username = request.username().trim().toLowerCase();
        if (usuarios.existsByUsernameIgnoreCase(username))
            throw new ReglaNegocioException("Ya existe un usuario llamado " + username);
        Usuario u = new Usuario();
        u.setId(UUID.randomUUID());
        u.setNombre(request.nombre().trim());
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(request.password()));
        u.setRol(Rol.CAJERO);
        Usuario guardado = usuarios.save(u);
        log.info("auditoria accion=crear_cajero cajero={} username={} usuario={}", guardado.getId(), username,
                UsuarioActual.describir());
        return UsuarioMapper.toResponse(guardado);
    }

    // shortcut: los tokens emitidos antes del cambio siguen vivos hasta vencer (máx. pos.jwt.horas).
    @Override
    @Transactional
    public void cambiarPassword(UUID usuarioId, CambiarPasswordRequest request) {
        Usuario u = usuarios.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", usuarioId));
        u.setPasswordHash(passwordEncoder.encode(request.nueva()));
        log.info("auditoria accion=cambio_clave de={} username={} usuario={}", u.getId(), u.getUsername(),
                UsuarioActual.describir());
    }
}
