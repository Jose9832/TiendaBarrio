package org.surta.backend.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.surta.backend.domain.Usuario;
import org.surta.backend.dto.request.LoginRequest;
import org.surta.backend.dto.response.LoginResponse;
import org.surta.backend.exception.AutorizacionRequeridaException;
import org.surta.backend.exception.CredencialesInvalidasException;
import org.surta.backend.repository.UsuarioRepository;
import org.surta.backend.service.AuthService;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    /** Un turno de tienda: el token dura la jornada. */
    @Value("${pos.jwt.horas:12}")
    private long horas;

    // shortcut: un usuario desactivado conserva su token hasta que vence (máx. pos.jwt.horas); si hace falta cortarlo ya, validar "activo" en cada petición.
    @Override
    public LoginResponse login(LoginRequest request) {
        Usuario u = autenticar(request).orElseThrow(CredencialesInvalidasException::new);

        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS); // el JWT guarda segundos: expiraEn debe coincidir
        Instant expira = ahora.plus(Duration.ofHours(horas));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(u.getId().toString())
                .issuedAt(ahora)
                .expiresAt(expira)
                .claim("rol", u.getRol().name())
                .claim("nombre", u.getNombre())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new LoginResponse(token, expira, u.getId(), u.getNombre(), u.getRol());
    }

    @Override
    public UUID verificarDueno(LoginRequest request) {
        return autenticar(request).filter(Usuario::esDueno).map(Usuario::getId)
                .orElseThrow(() -> new AutorizacionRequeridaException("La clave del dueño no es correcta"));
    }

    private Optional<Usuario> autenticar(LoginRequest request) {
        return usuarios.findByUsernameIgnoreCaseAndActivoTrue(request.username().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()));
    }
}
