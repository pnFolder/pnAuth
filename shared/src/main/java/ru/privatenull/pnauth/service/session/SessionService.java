package ru.privatenull.pnauth.service.session;

import ru.privatenull.pnauth.service.preference.PlayerPrefs;
import ru.privatenull.pnauth.service.premium.PremiumTrial;
import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.message.GhastCard;
import ru.privatenull.pnauth.security.password.PasswordPolicy;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.event.SessionDecisionEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserJoinedEvent;
import ru.privatenull.pnauth.event.UserLoggedOutEvent;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPhase;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.security.authority.CredentialAuthority;
import ru.privatenull.pnauth.security.authority.CredentialDecision;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Authenticator;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.service.core.OperationGuard;
import ru.privatenull.pnauth.service.core.Prepared;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import ru.privatenull.pnauth.api.DialogPreference;
import ru.privatenull.pnauth.service.preference.DialogPreferenceService;

/** Подключение, выход и вход по паролю. */
public class SessionService {
    private final AuthState state;
    private final OperationGuard guard;
    private final Authenticator authenticator;
    private final ClientMemory clients;

    public SessionService(AuthState state, OperationGuard guard, Authenticator authenticator) {
        this.state = state;
        this.guard = guard;
        this.authenticator = authenticator;
        this.clients = new ClientMemory(state);
        state.events.subscribe(UserAuthenticatedEvent.class, event -> clients.track(event.uniqueId()));
    }

    public AuthStatus status(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        return session != null ? session.status() : AuthStatus.NOT_LOADED;
    }

    public Optional<AuthUser> user(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        AuthRecord record = session != null ? session.record() : null;
        return Optional.ofNullable(record != null ? record.toApiUser() : null);
    }

    public boolean isAuthenticated(UUID uniqueId) {
        return status(uniqueId) == AuthStatus.AUTHENTICATED;
    }

    /**
     * Загружает аккаунт игрока при входе на сервер и решает, нужен ли вход:
     * лицензионный игрок и игрок с того же IP в пределах срока сессии входят сразу.
     */
    public CompletableFuture<AuthStatus> onJoin(UUID uniqueId, String username, String ip) {
        if (state.closed.get()) {
            return CompletableFuture.failedFuture(new IllegalStateException("pnAuth is closed"));
        }
        long generation = state.withSession(uniqueId, () -> {
            long next = state.generations.incrementAndGet();
            state.joining.put(uniqueId, next);
            state.sessions.remove(uniqueId);
            state.pendingTotpSetups.remove(uniqueId);
            return next;
        });
        state.rejoin.joined(uniqueId, username, ip);
        String normalizedUsername = Credentials.normalizeUsername(username);
        // Пока проверяется клиент, ответ не отдаётся: иначе игроку на мгновение покажется капча и надпись входа.
        CompletableFuture<Boolean> checked = new CompletableFuture<>();
        return state.async(() -> {
            AuthRecord record = loadRecord(uniqueId, username, normalizedUsername);
            boolean trusted = record != null && record.premium() && state.files.methods.PREMIUM.ENABLED
                && state.premiumVerifiable;
            boolean byIp = !trusted && record != null && canRestoreByIp(record, ip);
            // Аддон (права, список доверенных) может запретить сессию или впустить без пароля.
            SessionDecisionEvent decision = new SessionDecisionEvent(uniqueId, username, ip, byIp);
            if (record != null) {
                state.events.callEvent(decision);
            }
            byIp = byIp && decision.sessionAllowed();
            boolean bypass = record != null && decision.bypassRequested();
            // Настройки клиент присылает позже входа: сначала обычный вход, пароль снимет проверка клиента.
            boolean frozen = record != null && (trusted || byIp || bypass) && state.protection.frozen(record.uniqueId());
            boolean trustedPremium = trusted && !frozen;
            if (trusted) {
                PremiumTrial.clear(state.repository, record.username());
                if (state.centralAccountAuthority != null) {
                    state.centralAccountAuthority.premiumTrial(record.username(), 0);
                }
            }
            boolean sameIp = byIp && !frozen;
            boolean bypassed = bypass && !frozen;
            boolean checkClient = sameIp && !bypassed && state.files.methods.SESSION.CLIENT.active();
            boolean restored = trustedPremium || (sameIp && !checkClient) || bypassed;
            AuthStatus status;
            if (record == null) {
                status = AuthStatus.UNREGISTERED;
            } else if (!restored) {
                status = AuthStatus.UNAUTHENTICATED;
            } else if (!bypassed && state.files.methods.TOTP.ENABLED && record.totpSecret() != null && !record.totpSecret().isBlank()) {
                status = AuthStatus.TOTP_PENDING;
            } else {
                status = AuthStatus.AUTHENTICATED;
            }
            if (restored && !Objects.equals(record.uniqueId(), uniqueId)) {
                record = authenticator.reassignIdentity(record, uniqueId);
            }
            UserAuthenticatedEvent.Cause cause = trustedPremium
                    ? UserAuthenticatedEvent.Cause.PREMIUM
                    : bypassed ? UserAuthenticatedEvent.Cause.BYPASS : UserAuthenticatedEvent.Cause.SESSION;
            if (install(uniqueId, generation, new Session(generation, record, status, ip), username, cause)) {
                if (checkClient) {
                    awaitClient(uniqueId, generation, state.clock.millis()
                        + state.files.methods.SESSION.CLIENT.WAIT.toMillis(), checked);
                } else {
                    checked.complete(false);
                }
                return status;
            } else {
                checked.complete(false);
                return AuthStatus.NOT_LOADED;
            }
        }).thenCompose(status -> checked.thenApply(waited -> waited ? status(uniqueId) : status));
    }

    public void onQuit(UUID uniqueId) {
        Session departed = state.withSession(uniqueId, () -> {
            state.joining.remove(uniqueId);
            state.pendingTotpSetups.remove(uniqueId);
            state.closeChallenge(uniqueId);
            return state.sessions.remove(uniqueId);
        });
        Runnable delay = () -> state.rejoin.left(uniqueId, state.settings.REJOIN_DELAY, state.settings.ACCOUNTS_PER_IP::ignores);
        if (state.addonDataAuthority != null) {
            // Запись в Hub идёт по сети, а выход приходит в потоке событий прокси.
            CompletableFuture.runAsync(delay);
        } else {
            delay.run();
        }
        state.display.clear(uniqueId);
        AuthEnvironment env = state.platform;
        if (env != null) {
            env.getDialogs().closeAll(uniqueId);
        }
        String username = (departed != null && departed.record() != null) ? departed.record().realName() : "";
        state.events.callEvent(new UserQuitEvent(uniqueId, username));
    }

    public CompletableFuture<AuthResult> login(UUID uniqueId, String password) {
        Session initial = state.sessions.get(uniqueId);
        AuthOperationContext request = new AuthOperationContext(
                AuthOperation.LOGIN,
                AuthPhase.REQUEST,
                uniqueId,
                (initial != null && initial.record() != null) ? initial.record().realName() : "",
                initial != null ? initial.ip() : null,
                Map.of()
        );
        return guard.authenticateInTwoPhases(request, UserAuthenticatedEvent.Cause.PASSWORD, () -> prepareLogin(uniqueId, initial, password))
                .thenApply(result -> {
                    if (result == AuthResult.SUCCESS || result == AuthResult.TOTP_REQUIRED) {
                        warnIfLeaked(uniqueId, password);
                    }
                    return result;
                });
    }

    public CompletableFuture<AuthResult> logout(UUID uniqueId) {
        return guard.guarded(AuthOperation.LOGOUT, uniqueId, () -> {
            Session session = state.sessions.get(uniqueId);
            if (session == null) {
                return AuthResult.NOT_JOINED;
            }
            AuthRecord record = session.record();
            if (session.status() != AuthStatus.AUTHENTICATED || record == null) {
                return AuthResult.NOT_AUTHENTICATED;
            }
            state.pendingTotpSetups.remove(uniqueId);
            state.repository.updateLastIp(record.uniqueId(), null);
            var authority = state.credentialAuthority;
            if (authority != null) {
                // Выход должен отменить сессию и в Hub, иначе перезаход пустит без пароля.
                Credentials.await(authority.forgetSession(record.uniqueId()));
            }
            clients.forget(record);
            AuthRecord loggedOut = record.withLastIp(null);
            state.replaceSession(uniqueId, session, session.with(loggedOut, AuthStatus.UNAUTHENTICATED));
            state.events.callEvent(new UserLoggedOutEvent(uniqueId, loggedOut.realName()));
            return AuthResult.SUCCESS;
        });
    }

    /** Отдельно от входа: ответ сайта может идти секунды, игрок ждать не должен. */
    private void warnIfLeaked(UUID uniqueId, String password) {
        SecurityFile.Password rules = state.settings.PASSWORD;
        AuthEnvironment env = state.platform;
        if (!rules.LEAKS.WARN_ON_LOGIN || env == null) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            if (!PasswordPolicy.isLeaked(rules, password) || state.closed.get() || !state.sessions.containsKey(uniqueId)) {
                return;
            }
            env.getAudiences().player(uniqueId).sendMessage(MessageComponents.deserialize(
                    Config.TEXTS.SECURITY.AUTH.PASSWORD_LEAKED_LOGIN.card(uniqueId, GhastCard.Mood.URGENT, Map.of()),
                    state.messages.format()));
            Config.TEXTS.SECURITY.AUTH.PASSWORD_LEAKED_LOGIN.play(uniqueId, Map.of());
        }).exceptionally(error -> {
            System.getLogger("pnAuth").log(System.Logger.Level.WARNING, "Не удалось проверить пароль по базе утечек", error);
            return null;
        });
    }

    private void awaitClient(UUID uniqueId, long generation, long deadline, CompletableFuture<Boolean> done) {
        CompletableFuture.delayedExecutor(500, TimeUnit.MILLISECONDS).execute(() -> {
            Session session = state.sessions.get(uniqueId);
            if (state.closed.get() || session == null || session.generation() != generation
                || session.status() != AuthStatus.UNAUTHENTICATED || session.record() == null) {
                done.complete(true);
                return;
            }
            try {
                Function<UUID, Map<String, String>> source = state.clientInfo;
                Map<String, String> current = source != null ? source.apply(uniqueId) : null;
                if (current == null) {
                    if (source != null && state.clock.millis() < deadline) {
                        awaitClient(uniqueId, generation, deadline, done);
                    } else {
                        done.complete(true);
                    }
                    return;
                }
                checkClient(uniqueId, session, current);
            } catch (RuntimeException error) {
                System.getLogger("pnAuth").log(System.Logger.Level.WARNING, "Не удалось проверить клиент игрока", error);
            }
            done.complete(true);
        });
    }

    /** Тот же клиент — вход без пароля. Время прошлого входа не продлевается, как и при обычной сессии. */
    private void checkClient(UUID uniqueId, Session session, Map<String, String> current) {
        LoginMethodsFile.Client check = state.files.methods.SESSION.CLIENT;
        AuthRecord record = session.record();
        Map<String, String> saved = clients.saved(record);
        List<String> different = ClientTraits.differences(check.traits(), saved, current);
        if (saved.isEmpty() || different.size() > check.ALLOWED_DIFFERENCES) {
            if (!saved.isEmpty()) {
                System.getLogger("pnAuth").log(System.Logger.Level.INFO, "Вход без пароля отклонён для "
                    + record.realName() + ": другой клиент (" + String.join(", ", different) + ")");
                if (check.NOTIFY_PLAYER) {
                    tell(uniqueId, Config.TEXTS.SESSION.SESSION.CLIENT_CHANGED);
                }
            }
            return;
        }
        boolean totp = state.files.methods.TOTP.ENABLED && record.totpSecret() != null && !record.totpSecret().isBlank();
        boolean applied = state.withSession(uniqueId, () -> state.sessions.replace(uniqueId, session,
            session.with(record, totp ? AuthStatus.TOTP_PENDING : AuthStatus.AUTHENTICATED)));
        if (!applied) {
            return;
        }
        AuthEnvironment env = state.platform;
        if (env != null) {
            env.getDialogs().closeAll(uniqueId);
        }
        if (totp) {
            tell(uniqueId, Config.TEXTS.SESSION.SESSION.CLIENT_TOTP);
            return;
        }
        state.rejoin.authenticated(uniqueId);
        if (check.NOTIFY_PLAYER) {
            tell(uniqueId, Config.TEXTS.SESSION.SESSION.RESTORED);
        }
        state.events.callEvent(new UserAuthenticatedEvent(uniqueId, record.realName(), UserAuthenticatedEvent.Cause.SESSION));
    }

    private void tell(UUID uniqueId, Message message) {
        AuthEnvironment env = state.platform;
        if (env == null) {
            return;
        }
        env.getAudiences().player(uniqueId).sendMessage(
            MessageComponents.deserialize(state.messages.text(message), state.messages.format()));
    }

    /** Ищет аккаунт во внешнем источнике или в своей базе; заодно обновляет изменившееся имя. */
    private AuthRecord loadRecord(UUID uniqueId, String username, String normalizedUsername) {
        CredentialAuthority authority = state.credentialAuthority;
        if (authority != null) {
            CredentialDecision decision = Credentials.await(authority.lookup(uniqueId, normalizedUsername));
            if (decision.status() == CredentialDecision.Status.UNAVAILABLE) {
                throw new IllegalStateException("pnAuth Hub is unavailable");
            }
            AuthRecord remote = Credentials.toRemoteRecord(decision, uniqueId, username, state.clock.millis());
            return remote == null ? null : withSharedPreference(remote);
        }
        AuthRecord record = state.repository.findByUniqueId(uniqueId).orElse(null);
        if (record == null && !normalizedUsername.isEmpty()) {
            record = state.repository.findByUsername(normalizedUsername).orElse(null);
        }
        if (record != null && !Objects.equals(record.username(), normalizedUsername)) {
            state.repository.updateUsername(uniqueId, normalizedUsername);
            record = record.withUsername(normalizedUsername, username);
        }
        return record;
    }

    /** Выбор «окна или команды», сделанный на любом прокси. */
    private AuthRecord withSharedPreference(AuthRecord record) {
        try {
            return state.shared().findAddonData(
                    DialogPreferenceService.NAMESPACE,
                    record.uniqueId().toString(),
                    DialogPreferenceService.KEY, state.clock.millis())
                .map(value -> record.withDialogPreference(DialogPreference.valueOf(value)))
                .orElse(record);
        } catch (RuntimeException unavailable) {
            // Мелочь не должна мешать входу.
            return record;
        }
    }

    private boolean canRestoreByIp(AuthRecord record, String ip) {
        Long lastLoginAt = record.lastLoginAt();
        if (lastLoginAt == null) {
            return false;
        }
        if (!state.files.methods.SESSION.ENABLED || ip == null || !ip.equals(record.lastIp())
            || !state.files.methods.SESSION.allowedFrom(ip)) {
            return false;
        }
        long age = state.clock.millis() - lastLoginAt;
        return age >= 0 && age <= state.files.methods.SESSION.LIFETIME.toMillis() && wantsSession(record);
    }

    /** Игрок (или админ за него) не выключил вход по сессии; нет записи — решает {@code session.default-on}. */
    private boolean wantsSession(AuthRecord record) {
        boolean byDefault = state.files.methods.SESSION.DEFAULT_ON;
        try {
            return PlayerPrefs.enabled(state.shared(), record.uniqueId(), PlayerPrefs.SESSION, byDefault, state.clock.millis());
        } catch (RuntimeException unavailable) {
            return byDefault;
        }
    }

    /** Ставит сессию, только если игрок не переподключился, пока грузился аккаунт. */
    private boolean install(UUID uniqueId, long generation, Session session, String username, UserAuthenticatedEvent.Cause cause) {
        return state.withSession(uniqueId, () -> {
            Long currentGeneration = state.joining.get(uniqueId);
            if (state.closed.get() || currentGeneration == null || currentGeneration != generation) {
                return false;
            }
            state.sessions.put(uniqueId, session);
            state.events.callEvent(new UserJoinedEvent(uniqueId, username, session.ip() != null ? session.ip() : "", session.status()));
            if (session.status() == AuthStatus.AUTHENTICATED) {
                state.rejoin.authenticated(uniqueId);
                state.events.callEvent(new UserAuthenticatedEvent(uniqueId, username, cause));
            }
            return true;
        });
    }

    private Prepared prepareLogin(UUID uniqueId, Session initial, String password) {
        if (initial == null || state.sessions.get(uniqueId) != initial) {
            return Prepared.done(AuthResult.NOT_JOINED);
        }
        AuthRecord record = initial.record();
        if (record == null) {
            return Prepared.done(AuthResult.NOT_REGISTERED);
        }
        if (initial.status() == AuthStatus.AUTHENTICATED) {
            return Prepared.done(AuthResult.ALREADY_AUTHENTICATED);
        }
        if (state.protection.frozen(record.uniqueId())) {
            return Prepared.done(AuthResult.LOCKED_OUT);
        }
        CredentialAuthority authority = state.credentialAuthority;
        if (authority != null) {
            return prepareRemoteLogin(authority, uniqueId, initial, record, password);
        } else {
            return prepareLocalLogin(uniqueId, initial, password);
        }
    }

    private Prepared prepareRemoteLogin(CredentialAuthority authority, UUID uniqueId, Session session, AuthRecord record, String password) {
        CredentialDecision decision = Credentials.await(authority.verify(uniqueId, record.realName(), password, session.ip()));
        AuthResult result = Credentials.toAuthResult(decision.status());
        if (result != AuthResult.SUCCESS && result != AuthResult.TOTP_REQUIRED) {
            return Prepared.done(result);
        }
        AuthRecord remote = Credentials.toRemoteRecord(decision, uniqueId, record.realName(), state.clock.millis());
        if (remote == null) {
            return Prepared.done(AuthResult.OPERATION_DENIED);
        }
        AuthStatus status = result == AuthResult.TOTP_REQUIRED ? AuthStatus.TOTP_PENDING : session.status();
        Session updated = session.with(remote, status);
        state.replaceSession(uniqueId, session, updated);
        return result == AuthResult.TOTP_REQUIRED ? Prepared.done(result) : Prepared.ready(updated);
    }

    private Prepared prepareLocalLogin(UUID uniqueId, Session initial, String password) {
        // Событие другого узла могло отозвать сессию после смены пароля,
        // поэтому перед проверкой всегда читаем свежую запись из общей базы.
        AuthRecord record = state.repository.findByUniqueId(uniqueId).orElse(null);
        if (record == null) {
            return Prepared.done(AuthResult.NOT_REGISTERED);
        }
        Session session = initial.with(record);
        state.replaceSession(uniqueId, initial, session);
        UUID attemptKey = session.attemptKey(uniqueId);
        if (authenticator.isLocked(attemptKey)) {
            return Prepared.done(AuthResult.LOCKED_OUT);
        }
        if (!authenticator.passwordMatches(password, record)) {
            return Prepared.done(authenticator.failedLogin(attemptKey, session));
        }
        session = authenticator.upgradePasswordHash(uniqueId, session, password);
        AuthRecord current = session.record() != null ? session.record() : record;
        if (state.files.methods.TOTP.ENABLED && current.totpSecret() != null && !current.totpSecret().isBlank()) {
            state.replaceSession(uniqueId, session, session.with(current, AuthStatus.TOTP_PENDING));
            return Prepared.done(AuthResult.TOTP_REQUIRED);
        }
        return Prepared.ready(session);
    }
}
