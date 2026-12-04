package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.Set;

/**
 * Проверка «того же клиента» перед входом без пароля по IP.
 *
 * @param traits  какие признаки сравнивать; пусто — проверка выключена
 * @param allowed сколько признаков может не совпасть
 * @param timeout    сколько ждать, пока клиент пришлёт свои настройки
 * @param announce  писать ли игроку, почему он вошёл без пароля или почему пароль нужен
 */
public record ClientCheck(Set<String> traits, int allowed, Duration timeout, boolean announce) {
    public static final ClientCheck OFF = new ClientCheck(Set.of(), 0, Duration.ofSeconds(5), true);

    public ClientCheck {
        traits = traits == null ? Set.of() : Set.copyOf(traits);
        allowed = Math.max(0, allowed);
        timeout = timeout == null || timeout.compareTo(Duration.ofSeconds(1)) < 0 ? Duration.ofSeconds(1) : timeout;
    }

    public boolean enabled() {
        return !traits.isEmpty();
    }
}
