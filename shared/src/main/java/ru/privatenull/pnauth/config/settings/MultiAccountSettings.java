package ru.privatenull.pnauth.config.settings;

/**
 * Мультиаккаунты: что видит игрок при отказе и что получают админы.
 *
 * @param showAccountNames показывать в сообщении об отказе ники, уже зарегистрированные с этого IP
 * @param notifyAdmins     сообщать админам с правом {@code pnauth.admin.alerts} о новых аккаунтах с одного IP
 * @param notifyFrom       с какого числа аккаунтов на одном IP сообщать (не меньше 2)
 * @param notifyOnRegister сообщать о новом аккаунте с IP, где уже есть другие
 * @param notifyOnRefused  сообщать об отказе по лимиту регистраций
 * @param recentDays       учитывать в лимите только аккаунты, заходившие за столько дней; 0 — все
 */
public record MultiAccountSettings(boolean showAccountNames, boolean notifyAdmins, int notifyFrom,
                                   boolean notifyOnRegister, boolean notifyOnRefused, int recentDays) {
    public MultiAccountSettings {
        notifyFrom = Math.max(2, notifyFrom);
        recentDays = Math.max(0, recentDays);
    }

    public MultiAccountSettings(boolean showAccountNames, boolean notifyAdmins, int notifyFrom) {
        this(showAccountNames, notifyAdmins, notifyFrom, true, true, 0);
    }

    public static MultiAccountSettings defaults() {
        return new MultiAccountSettings(true, true, 2);
    }
}
