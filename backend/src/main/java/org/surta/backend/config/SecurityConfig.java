package org.surta.backend.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.surta.backend.security.RegistroSeguridadFiltro;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;

/**
 * El rol viaja en el claim "rol" y se convierte en ROLE_DUENO / ROLE_CAJERO para @PreAuthorize.
 */
@Slf4j
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self'; worker-src 'self' blob:; "
            + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .cors(Customizer.withDefaults()) // usa corsConfigurationSource(); responde el preflight antes de exigir token
                .csrf(c -> c.disable()) // sin cookies: el token va en el header Authorization
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/salud").permitAll()
                        // Lo que usa el cajero. Denegar por defecto: cualquier otra ruta de la API es solo del dueño,
                        // así un endpoint nuevo al que se le olvide @PreAuthorize no queda abierto al cajero.
                        // (Los @PreAuthorize de los controladores siguen aplicando encima de esto.)
                        .requestMatchers(HttpMethod.GET, "/api/productos", "/api/productos/catalogo", "/api/productos/{id}",
                                "/api/inventario/alertas", "/api/bodega", "/api/categorias",
                                "/api/ventas", "/api/ventas/{id}",
                                "/api/caja/actual", "/api/caja/salidas",
                                "/api/clientes", "/api/clientes/todos", "/api/clientes/atrasados", "/api/clientes/{id}",
                                "/api/clientes/{id}/movimientos", "/api/clientes/{id}/compras").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/ventas", "/api/caja/abrir", "/api/caja/cerrar",
                                "/api/caja/salidas", "/api/clientes/{id}/abonos").authenticated()
                        .requestMatchers("/api/**").hasRole("DUENO")
                        // Lo demás es la página (frontend compilado en static/): en la instalación en un PC
                        // el mismo programa entrega la página y la API por un solo puerto.
                        .anyRequest().permitAll())
                // Cabeceras de seguridad. La página no carga nada de otros sitios; el estilo en línea es de React.
                .headers(h -> h
                        .contentSecurityPolicy(c -> c.policyDirectives(CSP))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                // Registro de accesos negados y errores 5xx (después de cargar el contexto, para saber quién era).
                .addFilterAfter(new RegistroSeguridadFiltro(), SecurityContextHolderFilter.class)
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(rolDesdeClaim())))
                .build();
    }

    /**
     * Orígenes del frontend que pueden llamar a la API (por defecto el servidor de desarrollo de Vite).
     * Sin credenciales: el token viaja en Authorization, no en cookies.
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${pos.cors.origenes:http://localhost:5173}") List<String> origenes) {
        var config = new CorsConfiguration();
        config.setAllowedOrigins(origenes);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
        config.setMaxAge(3600L); // el navegador recuerda el preflight una hora
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    private static JwtAuthenticationConverter rolDesdeClaim() {
        var autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName("rol");
        autoridades.setAuthorityPrefix("ROLE_");
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(autoridades);
        return conversor;
    }

    @Bean
    SecretKey jwtKey(@Value("${pos.jwt.secret:}") String secreto) {
        if (secreto.isBlank()) {
            // Sin secreto fijo: clave aleatoria. Seguro, pero los tokens dejan de servir al reiniciar.
            log.warn("POS_JWT_SECRET no está definido: se usa una clave aleatoria; las sesiones se pierden al reiniciar");
            byte[] aleatorio = new byte[32];
            new SecureRandom().nextBytes(aleatorio);
            return new SecretKeySpec(aleatorio, "HmacSHA256");
        }
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalStateException("POS_JWT_SECRET debe tener al menos 32 caracteres");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey) {
        return NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
