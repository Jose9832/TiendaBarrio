package org.surta.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.surta.backend.exception.DemasiadosIntentosException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freno a la fuerza bruta contra claves (login y autorización de fiado con la clave del dueño).
 * En memoria: basta para un solo servidor; al reiniciar se borra.
 * <ul>
 *   <li>Usuario + IP: {@code maxPorUsuarioIp} fallos seguidos bloquean ese par.</li>
 *   <li>Solo IP: {@code maxPorIp} fallos bloquean la IP (alguien probando muchos usuarios).</li>
 *   <li>Solo usuario: {@code maxPorUsuario} fallos desde cualquier IP bloquean el usuario (ataque repartido).
 *       Es alto a propósito: así nadie bloquea al dueño fallando unas pocas veces desde otro equipo.</li>
 * </ul>
 * Cada bloqueo nuevo de la misma llave dura el doble del anterior (hasta 24 h). Un acierto limpia usuario + IP.
 */
@Slf4j
@Component
public class IntentosLogin {

    private record Estado(int fallos, int bloqueos, Instant bloqueadoHasta, Instant ultimo) {}

    private final Map<String, Estado> estados = new ConcurrentHashMap<>();
    private final Clock reloj;
    private final int maxPorUsuarioIp;
    private final int maxPorIp;
    private final int maxPorUsuario;
    private final Duration bloqueo;

    @Autowired // hay dos constructores: Spring usa este
    public IntentosLogin(@Value("${pos.login.max-fallos:5}") int maxPorUsuarioIp,
                         @Value("${pos.login.max-fallos-ip:30}") int maxPorIp,
                         @Value("${pos.login.max-fallos-usuario:50}") int maxPorUsuario,
                         @Value("${pos.login.bloqueo-minutos:15}") long minutos) {
        this(Clock.systemUTC(), maxPorUsuarioIp, maxPorIp, maxPorUsuario, Duration.ofMinutes(minutos));
    }

    /** Para pruebas: con reloj propio. */
    public IntentosLogin(Clock reloj, int maxPorUsuarioIp, int maxPorIp, int maxPorUsuario, Duration bloqueo) {
        this.reloj = reloj;
        this.maxPorUsuarioIp = maxPorUsuarioIp;
        this.maxPorIp = maxPorIp;
        this.maxPorUsuario = maxPorUsuario;
        this.bloqueo = bloqueo;
    }

    /** Lanza DemasiadosIntentosException si el usuario o la IP están bloqueados. Llamar ANTES de revisar la clave. */
    public void verificar(String usuario) {
        String ip = ipActual();
        Instant ahora = reloj.instant();
        for (String llave : llaves(usuario, ip)) {
            if (llave == null) continue; // sin petición HTTP no hay IP
            Estado e = estados.get(llave);
            if (e != null && e.bloqueadoHasta() != null && e.bloqueadoHasta().isAfter(ahora))
                throw new DemasiadosIntentosException(Duration.between(ahora, e.bloqueadoHasta()));
        }
    }

    public void fallo(String usuario) {
        String ip = ipActual();
        Instant ahora = reloj.instant();
        limpiarSiCrece(ahora);
        String[] llaves = llaves(usuario, ip);
        int[] limites = {maxPorUsuarioIp, maxPorIp, maxPorUsuario};
        for (int i = 0; i < llaves.length; i++) {
            if (llaves[i] == null) continue;
            final int limite = limites[i];
            Estado e = estados.compute(llaves[i], (k, viejo) -> sumarFallo(viejo, limite, ahora));
            // Solo cuando se acaba de bloquear (no en cada intento mientras sigue bloqueado).
            if (e.bloqueadoHasta() != null && e.fallos() == 0 && e.ultimo().equals(ahora))
                log.warn("seguridad accion=bloqueo llave={} hasta={} bloqueos={}", recortar(llaves[i]), e.bloqueadoHasta(), e.bloqueos());
        }
    }

    /** Acierto: se olvidan los fallos de ese usuario desde esa IP (no los de la IP ni los del usuario en general). */
    public void exito(String usuario) {
        String par = llaves(usuario, ipActual())[0];
        if (par != null) estados.remove(par);
    }

    /** Solo para pruebas. */
    public void reiniciar() {
        estados.clear();
    }

    private Estado sumarFallo(Estado viejo, int limite, Instant ahora) {
        // Los fallos viejos (más de un día sin intentos) no cuentan.
        if (viejo == null || viejo.ultimo().isBefore(ahora.minus(Duration.ofDays(1)))) viejo = new Estado(0, 0, null, ahora);
        if (viejo.bloqueadoHasta() != null && viejo.bloqueadoHasta().isAfter(ahora)) return viejo; // ya bloqueado
        int fallos = viejo.fallos() + 1;
        if (fallos < limite) return new Estado(fallos, viejo.bloqueos(), null, ahora);
        int bloqueos = viejo.bloqueos() + 1;
        long factor = 1L << Math.min(bloqueos - 1, 7); // 1, 2, 4… veces
        Duration dura = bloqueo.multipliedBy(factor);
        if (dura.compareTo(Duration.ofHours(24)) > 0) dura = Duration.ofHours(24);
        return new Estado(0, bloqueos, ahora.plus(dura), ahora);
    }

    private static String[] llaves(String usuario, String ip) {
        String u = usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
        return new String[]{
                ip == null ? null : "ui:" + u + "|" + ip,
                ip == null ? null : "ip:" + ip,
                "u:" + u
        };
    }

    /** Para el log: un usuario escrito por un atacante puede ser muy largo. */
    private static String recortar(String llave) {
        return llave.length() > 120 ? llave.substring(0, 120) : llave;
    }

    private void limpiarSiCrece(Instant ahora) {
        if (estados.size() < 10_000) return;
        Instant limite = ahora.minus(Duration.ofDays(1));
        estados.entrySet().removeIf(en -> en.getValue().ultimo().isBefore(limite)
                && (en.getValue().bloqueadoHasta() == null || en.getValue().bloqueadoHasta().isBefore(ahora)));
    }

    /** IP de la petición en curso (con server.forward-headers-strategy en Render viene la del cliente real). */
    public static String ipActual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a) {
            HttpServletRequest r = a.getRequest();
            return r.getRemoteAddr();
        }
        return null;
    }
}
