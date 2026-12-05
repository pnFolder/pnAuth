package ru.privatenull.pnauth.service.premium;

import java.time.Duration;
import java.util.UUID;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;

/**
 * Проба лицензионного режима: игрок включил его сам, но ещё ни разу не вошёл с лицензией. Не вошёл до срока —
 * режим выключается, и аккаунт снова открывается паролем.
 */
public final class PremiumTrial {
    private static final String NAMESPACE = "pnauth-premium";
    private static final String KEY = "trial";

    private PremiumTrial() {
    }

    public static void start(AuthRepository repository, String username, long deadline, long now) {
        repository.putAddonData(NAMESPACE, username, KEY, Long.toString(deadline), null, now);
    }

    public static void start(AuthRepository repository, UUID player, Duration within, long now) {
        repository.findByUniqueId(player).ifPresent(record -> start(repository, record.username(), now + within.toMillis(), now));
    }

    /** Запрос прокси к Hub: {@code seconds} больше нуля — начать пробу, ноль — снять; без аккаунта {@code false}. */
    public static boolean apply(AuthRepository repository, String username, long seconds, long now) {
        if (repository.findByUsername(username).isEmpty()) {
            return false;
        }
        if (seconds > 0) {
            start(repository, username, now + seconds * 1000, now);
        } else {
            clear(repository, username);
        }
        return true;
    }

    /** Лицензионный вход состоялся или режим переключили заново. */
    public static void clear(AuthRepository repository, String username) {
        repository.deleteAddonData(NAMESPACE, username, KEY);
    }

    /** {@code true}, если срок вышел и режим только что выключен. */
    public static boolean rollbackExpired(AuthRepository repository, AuthRecord record, long now) {
        long deadline = repository.findAddonData(NAMESPACE, record.username(), KEY, now).map(Long::parseLong).orElse(Long.MAX_VALUE);
        if (now <= deadline) {
            return false;
        }
        repository.updatePremium(record.uniqueId(), false);
        clear(repository, record.username());
        return true;
    }
}
