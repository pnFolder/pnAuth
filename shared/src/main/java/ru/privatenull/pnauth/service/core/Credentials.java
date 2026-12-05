package ru.privatenull.pnauth.service.core;

import ru.privatenull.pnauth.security.password.HashAlgorithm;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.security.authority.CredentialDecision;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

public final class Credentials {
    public static final String REMOTE_MARKER = "REMOTE";
    public static final PasswordHash REMOTE_PASSWORD = PasswordHash.imported(HashAlgorithm.REMOTE, "");

    private Credentials() {
    }

    /** Имя аккаунта в базе: без пробелов по краям и в нижнем регистре. */
    public static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    /** Случайный 256-битный ключ для шифрования секретов TOTP, если свой ключ не задан. */
    public static byte[] randomKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return key;
    }

    /** Ждёт ответ внешнего источника; вызывается только из рабочих потоков pnAuth. */
    public static <T> T await(CompletionStage<T> stage) {
        return stage.toCompletableFuture().join();
    }

    /** Перевод ответа внешнего источника учётных данных в результат pnAuth. */
    public static AuthResult toAuthResult(CredentialDecision.Status status) {
        return switch (status) {
            case SUCCESS -> AuthResult.SUCCESS;
            case TOTP_REQUIRED -> AuthResult.TOTP_REQUIRED;
            case NOT_REGISTERED -> AuthResult.NOT_REGISTERED;
            case ALREADY_REGISTERED, REGISTERED -> AuthResult.ALREADY_REGISTERED;
            case INVALID_CREDENTIALS -> AuthResult.INVALID_PASSWORD;
            case INVALID_NEW_PASSWORD -> AuthResult.INVALID_PASSWORD_FORMAT;
            case LOCKED_OUT -> AuthResult.LOCKED_OUT;
            case TOTP_INVALID -> AuthResult.TOTP_INVALID;
            case TOTP_NOT_ENABLED -> AuthResult.TOTP_NOT_ENABLED;
            case TOTP_ALREADY_ENABLED -> AuthResult.TOTP_ALREADY_ENABLED;
            case TOTP_SETUP_REQUIRED -> AuthResult.TOTP_SETUP_REQUIRED;
            case PLAYER_NOT_FOUND -> AuthResult.PLAYER_NOT_FOUND;
            case INVALID_REQUEST, UNAVAILABLE -> AuthResult.OPERATION_DENIED;
        };
    }

    /**
     * Локальная копия аккаунта, который хранит внешний источник.
     * Пароля в ней нет: проверяет его сам источник. `null`, если источник не подтвердил аккаунт.
     */
    public static AuthRecord toRemoteRecord(CredentialDecision decision, UUID uniqueId, String fallbackUsername, long now) {
        if (decision.status() != CredentialDecision.Status.SUCCESS
                && decision.status() != CredentialDecision.Status.REGISTERED
                && decision.status() != CredentialDecision.Status.TOTP_REQUIRED) {
            return null;
        }
        String name = (decision.username() == null || decision.username().isBlank()) ? fallbackUsername : decision.username();
        return new AuthRecord(
                decision.uniqueId() != null ? decision.uniqueId() : uniqueId,
                normalizeUsername(name),
                name,
                REMOTE_PASSWORD,
                now,
                // Возраст, а не время: часы прокси и Hub могут расходиться.
                decision.sessionAge() < 0 ? null : now - decision.sessionAge(),
                decision.premium(),
                null,
                decision.lastIp(),
                decision.totpEnabled() ? REMOTE_MARKER : null,
                DialogPreference.AUTO
        );
    }
}
