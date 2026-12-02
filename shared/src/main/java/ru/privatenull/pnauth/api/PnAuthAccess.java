package ru.privatenull.pnauth.api;

/**
 * Единая точка входа в pnAuth для других плагинов и модулей.
 * Платформенные классы плагинов сами не дают доступа к API: они только подключают
 * свой {@link PnAuthHandle} на старте и отключают его при остановке.
 *
 * Пример: {@code PnAuthAccess.handle().api().status(uuid)}.
 */
public final class PnAuthAccess {
    private static volatile PnAuthHandle current;

    private PnAuthAccess() {
    }

    /** Текущий запущенный pnAuth или null, если он не запущен. */
    public static PnAuthHandle handle() {
        return current;
    }

    /** Вызывается платформенным плагином после запуска. */
    public static void attach(PnAuthHandle handle) {
        current = handle;
    }

    /** Вызывается платформенным плагином при остановке. */
    public static void detach(PnAuthHandle handle) {
        if (current == handle) {
            current = null;
        }
    }
}
