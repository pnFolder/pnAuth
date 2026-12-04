package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.Set;

/**
 * Дополнительные правила сессии и времени на вход.
 *
 * @param disabledIps     IP и подсети, для которых сессия не восстанавливается (общий компьютер, localhost)
 * @param registerTimeout сколько даётся на регистрацию; 0 — как на вход
 * @param clientCheck     проверка клиента перед входом без пароля
 */
public record SessionRules(Set<String> disabledIps, Duration registerTimeout, ClientCheck clientCheck) {
    public static final SessionRules DEFAULTS = new SessionRules(Set.of(), Duration.ZERO);

    public SessionRules(Set<String> disabledIps, Duration registerTimeout) {
        this(disabledIps, registerTimeout, ClientCheck.OFF);
    }

    public SessionRules {
        clientCheck = clientCheck == null ? ClientCheck.OFF : clientCheck;
        disabledIps = disabledIps == null ? Set.of() : Set.copyOf(disabledIps);
        registerTimeout = registerTimeout == null || registerTimeout.isNegative() ? Duration.ZERO : registerTimeout;
    }
}
