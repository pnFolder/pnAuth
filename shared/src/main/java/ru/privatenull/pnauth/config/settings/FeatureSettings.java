package ru.privatenull.pnauth.config.settings;

import java.time.Duration;
import java.util.Set;

public record FeatureSettings(
    boolean premiumEnabled,
    boolean restoreSessionOnSameIp,
    Duration sessionLifetime,
    Duration authTimeout,
    Duration reminderInterval,
    boolean banOnFailedLogin,
    Duration banDuration,
    int maxOnlineAccountsPerIp,
    int maxRegisteredAccountsPerIp,
    Set<String> excludedIps,
    boolean totpEnabled,
    int totpMaxAttempts,
    Duration totpLockoutDuration,
    Duration totpSetupLifetime,
    String totpIssuer,
    int recoveryCodesAmount,
    boolean repeatPasswordWhenRegister,
    DialogSettings dialogs,
    CaptchaSettings captcha,
    boolean titleEnabled,
    boolean actionBarEnabled,
    AuthBossBarSettings bossBar,
    MultiAccountSettings multiAccounts,
    SessionRules sessionRules
) {
    public FeatureSettings(
        boolean premiumEnabled,
        boolean restoreSessionOnSameIp,
        Duration sessionLifetime,
        Duration authTimeout,
        Duration reminderInterval,
        boolean banOnFailedLogin,
        Duration banDuration,
        int maxOnlineAccountsPerIp,
        int maxRegisteredAccountsPerIp,
        Set<String> excludedIps,
        boolean totpEnabled,
        int totpMaxAttempts,
        Duration totpLockoutDuration,
        Duration totpSetupLifetime,
        String totpIssuer,
        int recoveryCodesAmount,
        boolean repeatPasswordWhenRegister,
        DialogSettings dialogs,
        CaptchaSettings captcha,
        boolean titleEnabled,
        boolean actionBarEnabled,
        AuthBossBarSettings bossBar,
        MultiAccountSettings multiAccounts
    ) {
        this(premiumEnabled, restoreSessionOnSameIp, sessionLifetime, authTimeout, reminderInterval, banOnFailedLogin,
            banDuration, maxOnlineAccountsPerIp, maxRegisteredAccountsPerIp, excludedIps, totpEnabled, totpMaxAttempts,
            totpLockoutDuration, totpSetupLifetime, totpIssuer, recoveryCodesAmount, repeatPasswordWhenRegister, dialogs,
            captcha, titleEnabled, actionBarEnabled, bossBar, multiAccounts, SessionRules.DEFAULTS);
    }

    public FeatureSettings(
        boolean premiumEnabled,
        boolean restoreSessionOnSameIp,
        Duration sessionLifetime,
        Duration authTimeout,
        Duration reminderInterval,
        boolean banOnFailedLogin,
        Duration banDuration,
        int maxOnlineAccountsPerIp,
        int maxRegisteredAccountsPerIp,
        Set<String> excludedIps,
        boolean totpEnabled,
        int totpMaxAttempts,
        Duration totpLockoutDuration,
        Duration totpSetupLifetime,
        String totpIssuer,
        int recoveryCodesAmount,
        boolean repeatPasswordWhenRegister,
        DialogSettings dialogs,
        CaptchaSettings captcha,
        boolean titleEnabled,
        boolean actionBarEnabled,
        AuthBossBarSettings bossBar
    ) {
        this(
            premiumEnabled,
            restoreSessionOnSameIp,
            sessionLifetime,
            authTimeout,
            reminderInterval,
            banOnFailedLogin,
            banDuration,
            maxOnlineAccountsPerIp,
            maxRegisteredAccountsPerIp,
            excludedIps,
            totpEnabled,
            totpMaxAttempts,
            totpLockoutDuration,
            totpSetupLifetime,
            totpIssuer,
            recoveryCodesAmount,
            repeatPasswordWhenRegister,
            dialogs,
            captcha,
            titleEnabled,
            actionBarEnabled,
            bossBar,
            MultiAccountSettings.defaults()
        );
    }


    public FeatureSettings(
        boolean premiumEnabled,
        boolean restoreSessionOnSameIp,
        Duration sessionLifetime,
        Duration authTimeout,
        Duration reminderInterval,
        boolean banOnFailedLogin,
        Duration banDuration,
        int maxOnlineAccountsPerIp,
        int maxRegisteredAccountsPerIp,
        Set<String> excludedIps,
        boolean totpEnabled,
        int totpMaxAttempts,
        Duration totpLockoutDuration,
        Duration totpSetupLifetime,
        String totpIssuer,
        int recoveryCodesAmount,
        boolean repeatPasswordWhenRegister,
        DialogSettings dialogs,
        CaptchaSettings captcha,
        boolean titleEnabled,
        boolean actionBarEnabled
    ) {
        this(
            premiumEnabled,
            restoreSessionOnSameIp,
            sessionLifetime,
            authTimeout,
            reminderInterval,
            banOnFailedLogin,
            banDuration,
            maxOnlineAccountsPerIp,
            maxRegisteredAccountsPerIp,
            excludedIps,
            totpEnabled,
            totpMaxAttempts,
            totpLockoutDuration,
            totpSetupLifetime,
            totpIssuer,
            recoveryCodesAmount,
            repeatPasswordWhenRegister,
            dialogs,
            captcha,
            titleEnabled,
            actionBarEnabled,
            AuthBossBarSettings.defaults(),
            MultiAccountSettings.defaults()
        );
    }

    public FeatureSettings {
        excludedIps = excludedIps == null ? Set.of() : Set.copyOf(excludedIps);
        bossBar = bossBar != null ? bossBar : AuthBossBarSettings.defaults();
        multiAccounts = multiAccounts != null ? multiAccounts : MultiAccountSettings.defaults();
        sessionRules = sessionRules != null ? sessionRules : SessionRules.DEFAULTS;
        if (sessionLifetime == null || sessionLifetime.isNegative()
            || authTimeout == null || authTimeout.isNegative()
            || reminderInterval == null || reminderInterval.isNegative()
            || banDuration == null || banDuration.isNegative()
            || totpLockoutDuration == null || totpLockoutDuration.isNegative()
            || totpSetupLifetime == null || totpSetupLifetime.isZero() || totpSetupLifetime.isNegative()
            || maxOnlineAccountsPerIp < 1 || maxRegisteredAccountsPerIp < 1
            || totpMaxAttempts < 1 || recoveryCodesAmount < 1
            || totpIssuer == null || totpIssuer.isBlank()) {
            throw new IllegalArgumentException("Invalid feature settings");
        }
    }

    /** Не действуют ли на этот IP лимиты: точный адрес или подсеть из excluded-ips. */
    public boolean isExcludedIp(String ip) {
        return ru.privatenull.pnauth.security.IpRanges.matches(excludedIps, ip);
    }

    /** Сколько ждать входа: на регистрацию может быть отдельное время. */
    public Duration authTimeout(boolean registering) {
        return registering && !sessionRules.registerTimeout().isZero() ? sessionRules.registerTimeout() : authTimeout;
    }

    /** Можно ли восстановить сессию для входа с этого IP (не из списка session-disabled-ips). */
    public boolean sessionAllowedFrom(String ip) {
        return !ru.privatenull.pnauth.security.IpRanges.matches(sessionRules.disabledIps(), ip);
    }

    public FeatureSettings withSessionRules(SessionRules rules) {
        return new FeatureSettings(premiumEnabled, restoreSessionOnSameIp, sessionLifetime, authTimeout, reminderInterval,
            banOnFailedLogin, banDuration, maxOnlineAccountsPerIp, maxRegisteredAccountsPerIp, excludedIps, totpEnabled,
            totpMaxAttempts, totpLockoutDuration, totpSetupLifetime, totpIssuer, recoveryCodesAmount,
            repeatPasswordWhenRegister, dialogs, captcha, titleEnabled, actionBarEnabled, bossBar, multiAccounts, rules);
    }

    public FeatureSettings withMultiAccounts(MultiAccountSettings settings) {
        return new FeatureSettings(
            premiumEnabled,
            restoreSessionOnSameIp,
            sessionLifetime,
            authTimeout,
            reminderInterval,
            banOnFailedLogin,
            banDuration,
            maxOnlineAccountsPerIp,
            maxRegisteredAccountsPerIp,
            excludedIps,
            totpEnabled,
            totpMaxAttempts,
            totpLockoutDuration,
            totpSetupLifetime,
            totpIssuer,
            recoveryCodesAmount,
            repeatPasswordWhenRegister,
            dialogs,
            captcha,
            titleEnabled,
            actionBarEnabled,
            bossBar,
            settings,
            sessionRules
        );
    }

    public static FeatureSettings defaults() {
        return new FeatureSettings(
            true,
            false,
            Duration.ofMinutes(60),
            Duration.ofSeconds(60),
            Duration.ofSeconds(10),
            true,
            Duration.ofSeconds(60),
            10,
            10,
            Set.of("127.0.0.1"),
            true,
            3,
            Duration.ofSeconds(60),
            Duration.ofMinutes(5),
            "Minecraft Server",
            16,
            true,
            DialogSettings.defaults(),
            CaptchaSettings.defaults(),
            false,
            false
        );
    }
}
