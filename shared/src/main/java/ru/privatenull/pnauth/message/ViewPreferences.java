package ru.privatenull.pnauth.message;

import ru.privatenull.pnauth.storage.AddonStore;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Помнит, какой вид карточек выбрал игрок. Выбор хранится в общей базе pnAuth,
 * поэтому действует при следующих входах и работает ещё до регистрации.
 */
public final class ViewPreferences {
    private static final String NAMESPACE = "pnauth.view";
    private static final String KEY = "compact";
    private static final String REVEAL = "reveal-security";

    private final AddonStore repository;
    private final Map<UUID, Boolean> cache = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> reveals = new ConcurrentHashMap<>();
    private final Map<UUID, Supplier<String>> lastCards = new ConcurrentHashMap<>();

    /** Без базы выбор живёт только до перезапуска. */
    public ViewPreferences(AddonStore repository) {
        this.repository = repository;
    }

    /** Читает выбор заранее и не из игрового потока: в режиме HUB это запрос по сети. */
    public void preload(UUID playerId) {
        compact(playerId);
        revealsSecurity(playerId);
    }

    public boolean compact(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        return cache.computeIfAbsent(playerId, id -> repository != null
            && repository.findAddonData(NAMESPACE, id.toString(), KEY, System.currentTimeMillis()).isPresent());
    }

    public void toggle(UUID playerId) {
        boolean next = !compact(playerId);
        if (repository != null) {
            if (next) {
                repository.putAddonData(NAMESPACE, playerId.toString(), KEY, "true", null, System.currentTimeMillis());
            } else {
                repository.deleteAddonData(NAMESPACE, playerId.toString(), KEY);
            }
        }
        cache.put(playerId, next);
    }

    /** Показывать дату и IP попыток входа открыто. По умолчанию скрыты до наведения. */
    public boolean revealsSecurity(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        return reveals.computeIfAbsent(playerId, id -> repository != null
            && repository.findAddonData(NAMESPACE, id.toString(), REVEAL, System.currentTimeMillis()).isPresent());
    }

    public void revealSecurity(UUID playerId, boolean reveal) {
        if (repository != null) {
            if (reveal) {
                repository.putAddonData(NAMESPACE, playerId.toString(), REVEAL, "true", null, System.currentTimeMillis());
            } else {
                repository.deleteAddonData(NAMESPACE, playerId.toString(), REVEAL);
            }
        }
        reveals.put(playerId, reveal);
    }

    /** Карточки с паролем сюда не передаются: пароль в памяти не держим. */
    void remember(UUID playerId, Supplier<String> card) {
        if (card == null) {
            lastCards.remove(playerId);
        } else {
            lastCards.put(playerId, card);
        }
    }

    /** Последняя карточка игрока, перерисованная в текущем виде, либо {@code null}. */
    public String redraw(UUID playerId) {
        Supplier<String> card = lastCards.get(playerId);
        return card != null ? card.get() : null;
    }

    /** Видит ли игрок карточку: тогда текстовое напоминание под ней только дублирует. */
    public boolean showsCard(UUID playerId) {
        return lastCards.containsKey(playerId);
    }

    public void forget(UUID playerId) {
        cache.remove(playerId);
        reveals.remove(playerId);
        lastCards.remove(playerId);
    }
}
