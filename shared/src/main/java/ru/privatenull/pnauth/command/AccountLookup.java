package ru.privatenull.pnauth.command;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.service.AuthService;
import ru.privatenull.pnauth.storage.AccountDirectory;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;

/** Аккаунты всей сети для команд и ботов, и поток, в котором их читают. */
final class AccountLookup {
    private final AuthApi api;
    private volatile AuthRepository repository;
    private volatile Executor executor = Runnable::run;

    AccountLookup(AuthApi api) {
        this.api = api;
    }

    void connect(AuthRepository value, Executor background) {
        this.repository = value;
        this.executor = background != null ? background : Runnable::run;
    }

    Executor executor() {
        return executor;
    }

    /** Своя база этого сервера; в режиме HUB она не та, где лежат аккаунты. */
    AuthRepository local() {
        return repository;
    }

    /** Аккаунты всей сети; {@code null}, пока команды администратора не подключены. */
    AccountDirectory directory() {
        AuthRepository local = repository;
        if (local == null) {
            return null;
        }
        return api instanceof AuthService service ? service.directory() : local;
    }

    /** Аккаунт из базы с ником в том виде, как при регистрации: нужен ботам для игроков не в сети. */
    Optional<AuthUser> account(UUID playerId) {
        var repo = directory();
        return repo == null ? Optional.empty() : repo.findByUniqueId(playerId).map(record -> {
            AuthUser user = record.toApiUser();
            return new AuthUser(user.uniqueId(), record.realName(), user.registeredAt(),
                user.lastLoginAt(), user.premium(), user.totpEnabled(), user.lastIp(), user.dialogPreference());
        });
    }

    /** UUID аккаунта по нику: нужен админ-панели ботов. */
    Optional<UUID> accountId(String name) {
        var repo = directory();
        return repo == null || name == null || name.isBlank() ? Optional.empty()
            : repo.findByUsername(name.toLowerCase(Locale.ROOT)).map(AuthRecord::uniqueId);
    }
}
