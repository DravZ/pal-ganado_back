package com.palavaca.back.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limita los intentos fallidos de login por dirección IP y por cuenta dentro de una ventana fija.
 * El estado es en memoria: se reinicia al arrancar la aplicación y no se comparte entre instancias.
 * Nunca modifica el estado del usuario, para evitar que un atacante bloquee cuentas legítimas.
 */
@Service
public class LoginRateLimitService {

    private static final int MAX_TRACKED_KEYS = 5_000;

    private final ConcurrentHashMap<String, AttemptWindow> failures = new ConcurrentHashMap<>();

    @Value("${app.security.login.max-attempts:5}")
    private int maxAttempts;

    @Value("${app.security.login.window-minutes:15}")
    private long windowMinutes;

    /** Debe llamarse antes de autenticar; lanza 429 si alguna de las dos claves agotó la ventana. */
    public void ensureAllowed(String ip, String email) {
        pruneExpired();
        long remaining = Math.max(remainingSeconds(failures.get(key("ip", ip))),
                remainingSeconds(failures.get(key("account", email))));
        if (remaining > 0) {
            long minutes = Math.max(1, (remaining + 59) / 60);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos fallidos. Intenta nuevamente en "
                            + minutes + (minutes == 1 ? " minuto." : " minutos."));
        }
    }

    /** Registra un fallo tanto para la IP como para la cuenta intentada. */
    public void recordFailure(String ip, String email) {
        pruneExpired();
        register(key("ip", ip));
        register(key("account", email));
    }

    /** Un login válido limpia el historial de esa IP y de esa cuenta. */
    public void recordSuccess(String ip, String email) {
        failures.remove(key("ip", ip));
        failures.remove(key("account", email));
    }

    private void register(String key) {
        Instant now = Instant.now();
        failures.compute(key, (ignored, window) -> {
            if (window == null || !window.startedAt().isAfter(now.minus(windowDuration()))) {
                return new AttemptWindow(now, 1);
            }
            return new AttemptWindow(window.startedAt(), window.count() + 1);
        });
    }

    private long remainingSeconds(AttemptWindow window) {
        if (window == null || window.count() < Math.max(1, maxAttempts)) return 0;
        long elapsed = Duration.between(window.startedAt(), Instant.now()).getSeconds();
        return Math.max(0, windowDuration().getSeconds() - elapsed);
    }

    private void pruneExpired() {
        if (failures.size() < MAX_TRACKED_KEYS) return;
        Instant cutoff = Instant.now().minus(windowDuration());
        failures.entrySet().removeIf(entry -> !entry.getValue().startedAt().isAfter(cutoff));
    }

    private Duration windowDuration() {
        return Duration.ofMinutes(Math.max(1, windowMinutes));
    }

    private String key(String kind, String value) {
        return kind + ":" + (value == null ? "unknown" : value.trim().toLowerCase(Locale.ROOT));
    }

    private record AttemptWindow(Instant startedAt, int count) {}
}
