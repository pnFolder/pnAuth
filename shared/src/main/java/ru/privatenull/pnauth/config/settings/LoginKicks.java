package ru.privatenull.pnauth.config.settings;

import java.time.Duration;

/**
 * Когда выгонять до входа: {@code config.yml → login.kick}.
 *
 * @param lockout     сколько длится блокировка после неверных паролей
 * @param totpLockout сколько длится блокировка после неверных кодов 2FA
 */
public record LoginKicks(boolean onLockout, boolean onDenied, boolean onExpired, Duration lockout, Duration totpLockout) {
    public static final LoginKicks DEFAULTS =
        new LoginKicks(true, true, true, Duration.ofMinutes(5), Duration.ofMinutes(5));

    public LoginKicks {
        lockout = lockout == null || lockout.isNegative() ? Duration.ZERO : lockout;
        totpLockout = totpLockout == null || totpLockout.isNegative() ? Duration.ZERO : totpLockout;
    }
}
