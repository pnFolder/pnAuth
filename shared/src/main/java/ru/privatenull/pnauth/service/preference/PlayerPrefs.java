package ru.privatenull.pnauth.service.preference;

import ru.privatenull.pnauth.storage.AddonStore;

import java.util.UUID;

/**
 * Личные переключатели игрока: вход по сессии и уведомления ботов. Лежат в общем хранилище, поэтому
 * одинаковы на всех прокси; нет записи — действует значение по умолчанию из настроек.
 */
public final class PlayerPrefs {
    public static final String NAMESPACE = "pnauth-prefs";
    /** Пускать ли по IP без пароля (если сессии вообще включены). */
    public static final String SESSION = "session";
    /** Писать ли в бот о входе с нового места и об успешном входе. */
    public static final String NOTICES = "notices";

    private PlayerPrefs() {
    }

    public static boolean enabled(AddonStore store, UUID player, String key, boolean byDefault, long now) {
        return store.findAddonData(NAMESPACE, player.toString(), key, now)
            .map(value -> !"off".equals(value)).orElse(byDefault);
    }

    public static void set(AddonStore store, UUID player, String key, boolean on, long now) {
        store.putAddonData(NAMESPACE, player.toString(), key, on ? "on" : "off", null, now);
    }
}
