package ru.privatenull.pnauth.config.settings;

import java.time.Duration;

/**
 * Оповещения о подборе пароля: {@code config.yml → login.password-alerts}.
 *
 * @param notifyFrom  с какого числа неудачных попыток подряд писать в мессенджер и показывать при входе
 * @param repeatEvery не чаще этого писать в мессенджер
 */
public record SecurityAlertSettings(boolean enabled, int notifyFrom, boolean messenger, boolean onJoin,
                                    int keep, Duration repeatEvery, Duration mergeWithin) {
    public static final SecurityAlertSettings DEFAULTS =
        new SecurityAlertSettings(true, 3, true, true, 20, Duration.ofMinutes(10));

    public SecurityAlertSettings(boolean enabled, int notifyFrom, boolean messenger, boolean onJoin,
                                 int keep, Duration repeatEvery) {
        this(enabled, notifyFrom, messenger, onJoin, keep, repeatEvery, Duration.ofMinutes(30));
    }

    public SecurityAlertSettings {
        mergeWithin = mergeWithin == null || mergeWithin.isNegative() ? Duration.ZERO : mergeWithin;
        notifyFrom = Math.max(1, notifyFrom);
        keep = Math.max(1, Math.min(100, keep));
        repeatEvery = repeatEvery == null || repeatEvery.isNegative() ? Duration.ZERO : repeatEvery;
    }
}
