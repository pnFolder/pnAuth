package ru.privatenull.pnauth.service.account;

import ru.privatenull.pnauth.service.premium.PremiumTrial;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.event.PasswordChangedEvent;
import ru.privatenull.pnauth.event.PremiumStateChangedEvent;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.event.UserRegisteredEvent;
import ru.privatenull.pnauth.event.UserUnregisteredEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.security.authority.CredentialAuthority;
import ru.privatenull.pnauth.security.authority.CredentialDecision;
import ru.privatenull.pnauth.security.password.PasswordHasher;
import ru.privatenull.pnauth.security.password.PasswordPolicy;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Authenticator;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.service.core.OperationGuard;
import ru.privatenull.pnauth.service.core.Session;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.PasswordHash;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Регистрация, смена пароля, удаление аккаунта и команды администратора.
 *
 * Каждая операция работает либо с внешним источником (Hub), либо со своей базой:
 * ветки разнесены по методам {@code ...Remote} и {@code ...Local}.
 */
public class AccountService {
    private final AuthState state;
    private final OperationGuard guard;
    private final Authenticator authenticator;

    public AccountService(AuthState state, OperationGuard guard, Authenticator authenticator) {
        this.state = state;
        this.guard = guard;
        this.authenticator = authenticator;
    }

    public CompletableFuture<AuthResult> register(UUID uniqueId, String username, String password, String confirmation) {
        Session existing = state.sessions.get(uniqueId);
        AuthOperationContext context = new AuthOperationContext(
                AuthOperation.REGISTER,
                uniqueId,
                username,
                existing != null ? existing.ip() : null,
                Map.of()
        );
        return guard.guarded(context, () -> {
            Session session = state.sessions.get(uniqueId);
            if (session == null) {
                return AuthResult.NOT_JOINED;
            }
            if (session.record() != null) {
                return AuthResult.ALREADY_REGISTERED;
            }
            if (!state.settings.PASSWORD.isValid(password)) {
                return AuthResult.INVALID_PASSWORD_FORMAT;
            }
            if (!Objects.equals(password, confirmation)) {
                return AuthResult.PASSWORDS_DO_NOT_MATCH;
            }
            AuthResult weak = PasswordPolicy.check(state.settings.PASSWORD, username, password);
            if (weak != null) {
                return weak;
            }
            String normalizedUsername = Credentials.normalizeUsername(username);
            if (!state.settings.NICKNAME.matches(normalizedUsername)) {
                return AuthResult.INVALID_USERNAME;
            }
            CredentialAuthority authority = state.credentialAuthority;
            if (authority != null) {
                return registerRemote(authority, uniqueId, username, password, session);
            } else {
                return registerLocal(uniqueId, username, normalizedUsername, password, session);
            }
        });
    }

    public CompletableFuture<AuthResult> changePassword(UUID uniqueId, String oldPassword, String newPassword) {
        return guard.guarded(AuthOperation.CHANGE_PASSWORD, uniqueId, () -> {
            Session session = state.sessions.get(uniqueId);
            if (session == null) {
                return AuthResult.NOT_JOINED;
            }
            AuthRecord record = session.record();
            if (session.status() != AuthStatus.AUTHENTICATED || record == null) {
                return AuthResult.NOT_AUTHENTICATED;
            }
            CredentialAuthority authority = state.credentialAuthority;
            if (authority != null) {
                if (!state.settings.PASSWORD.isValid(newPassword)) {
                    return AuthResult.INVALID_PASSWORD_FORMAT;
                }
                AuthResult weak = PasswordPolicy.check(state.settings.PASSWORD, record.realName(), newPassword);
                if (weak != null) {
                    return weak;
                }
                AuthResult result = Credentials.toAuthResult(
                        Credentials.await(authority.changePassword(uniqueId, oldPassword, newPassword)).status()
                );
                if (result == AuthResult.SUCCESS) {
                    state.revokeClusterSession(uniqueId);
                    state.events.callEvent(new PasswordChangedEvent(uniqueId, record.realName(), false));
                }
                return result;
            }
            UUID attemptKey = session.attemptKey(uniqueId);
            if (authenticator.isLocked(attemptKey)) {
                return AuthResult.LOCKED_OUT;
            }
            if (!PasswordHasher.matches(oldPassword, record.passwordHash())) {
                return authenticator.failedLogin(attemptKey, session);
            }
            if (!state.settings.PASSWORD.isValid(newPassword)) {
                return AuthResult.INVALID_PASSWORD_FORMAT;
            }
            AuthResult weak = PasswordPolicy.check(state.settings.PASSWORD, record.realName(), newPassword);
            if (weak != null) {
                return weak;
            }
            PasswordHash passwordHash = PasswordHasher.hash(newPassword, state.settings);
            state.repository.updatePassword(uniqueId, passwordHash);
            state.repository.updateLastIp(uniqueId, null);
            AuthRecord updated = record.withPasswordHash(passwordHash).withLastIp(null);
            // Смена пароля отзывает текущую сессию: следующий вход уже по новому паролю.
            state.replaceSession(uniqueId, session, session.with(updated, AuthStatus.UNAUTHENTICATED));
            state.events.callEvent(new PasswordChangedEvent(uniqueId, updated.realName(), false));
            return AuthResult.SUCCESS;
        });
    }

    public CompletableFuture<Boolean> isPremium(String username) {
        CentralAccountAuthority authority = state.centralAccountAuthority;
        if (authority != null) {
            return authority.isPremium(username).toCompletableFuture();
        }
        return state.async(() -> state.repository.findByUsername(Credentials.normalizeUsername(username))
                .map(AuthRecord::premium)
                .orElse(false));
    }

    /** Удаление аккаунта самим игроком: нужен пароль. */
    public CompletableFuture<AuthResult> unregister(UUID uniqueId, String password) {
        return guard.guarded(AuthOperation.UNREGISTER, uniqueId, () -> {
            Session session = state.sessions.get(uniqueId);
            if (session == null) {
                return AuthResult.NOT_JOINED;
            }
            AuthRecord record = session.record();
            if (record == null) {
                return AuthResult.NOT_JOINED;
            }
            if (session.status() != AuthStatus.AUTHENTICATED) {
                return AuthResult.NOT_AUTHENTICATED;
            }
            CentralAccountAuthority authority = state.centralAccountAuthority;
            if (authority != null) {
                AuthResult result = Credentials.toAuthResult(
                        Credentials.await(authority.unregister(uniqueId, password)).status()
                );
                if (result == AuthResult.SUCCESS) {
                    state.invalidateClusterSession(uniqueId);
                    state.events.callEvent(new UserUnregisteredEvent(uniqueId, record.realName(), false));
                }
                return result;
            }
            UUID attemptKey = session.attemptKey(uniqueId);
            if (authenticator.isLocked(attemptKey)) {
                return AuthResult.LOCKED_OUT;
            }
            if (!authenticator.passwordMatches(password, record)) {
                return authenticator.failedLogin(attemptKey, session);
            }
            state.repository.deleteByUniqueId(uniqueId);
            state.forget(uniqueId);
            state.events.callEvent(new UserUnregisteredEvent(uniqueId, record.realName(), false));
            return AuthResult.SUCCESS;
        });
    }

    /** Удаление аккаунта администратором по имени. */
    public CompletableFuture<AuthResult> unregister(String username) {
        return guard.guarded(guard.adminContext(AuthOperation.ADMIN_UNREGISTER, username), () -> {
            CentralAccountAuthority authority = state.centralAccountAuthority;
            if (authority != null) {
                CredentialDecision decision = Credentials.await(authority.adminUnregister(username));
                AuthResult result = Credentials.toAuthResult(decision.status());
                if (result == AuthResult.SUCCESS && decision.uniqueId() != null) {
                    state.invalidateClusterSession(decision.uniqueId());
                    state.events.callEvent(new UserUnregisteredEvent(decision.uniqueId(), decision.username(), true));
                }
                return result;
            }
            AuthRecord record = findByName(username);
            if (record == null) {
                return AuthResult.PLAYER_NOT_FOUND;
            }
            state.repository.deleteByUniqueId(record.uniqueId());
            state.forget(record.uniqueId());
            state.events.callEvent(new UserUnregisteredEvent(record.uniqueId(), record.realName(), true));
            return AuthResult.SUCCESS;
        });
    }

    public CompletableFuture<AuthResult> adminChangePassword(String username, String newPassword) {
        return guard.guarded(guard.adminContext(AuthOperation.ADMIN_CHANGE_PASSWORD, username), () -> {
            CentralAccountAuthority authority = state.centralAccountAuthority;
            if (authority != null) {
                CredentialDecision decision = Credentials.await(authority.adminChangePassword(username, newPassword));
                AuthResult result = Credentials.toAuthResult(decision.status());
                if (result == AuthResult.SUCCESS && decision.uniqueId() != null) {
                    state.events.callEvent(new PasswordChangedEvent(decision.uniqueId(), decision.username(), true));
                }
                return result;
            }
            AuthRecord record = findByName(username);
            if (record == null) {
                return AuthResult.PLAYER_NOT_FOUND;
            }
            if (!state.settings.PASSWORD.isValid(newPassword)) {
                return AuthResult.INVALID_PASSWORD_FORMAT;
            }
            PasswordHash passwordHash = PasswordHasher.hash(newPassword, state.settings);
            state.repository.updatePassword(record.uniqueId(), passwordHash);
            state.repository.updateLastIp(record.uniqueId(), null);
            updateOnlineRecord(record.withPasswordHash(passwordHash).withLastIp(null));
            state.events.callEvent(new PasswordChangedEvent(record.uniqueId(), record.realName(), true));
            return AuthResult.SUCCESS;
        });
    }

    public CompletableFuture<AuthResult> importBcryptPassword(String username, String bcryptHash) {
        return guard.guarded(guard.adminContext(AuthOperation.ADMIN_CHANGE_PASSWORD, username), () -> {
            if (state.centralAccountAuthority != null) {
                return AuthResult.OPERATION_DENIED;
            }
            AuthRecord record = findByName(username);
            if (record == null) {
                return AuthResult.PLAYER_NOT_FOUND;
            }
            PasswordHash passwordHash;
            try {
                passwordHash = PasswordHash.fromBcrypt(bcryptHash);
            } catch (IllegalArgumentException notBcrypt) {
                return AuthResult.INVALID_PASSWORD_FORMAT;
            }
            state.repository.updatePassword(record.uniqueId(), passwordHash);
            state.repository.updateLastIp(record.uniqueId(), null);
            updateOnlineRecord(record.withPasswordHash(passwordHash).withLastIp(null));
            state.events.callEvent(new PasswordChangedEvent(record.uniqueId(), record.realName(), true));
            return AuthResult.SUCCESS;
        });
    }

    public CompletableFuture<AuthResult> forceRegister(String username, String password) {
        return guard.guarded(guard.adminContext(AuthOperation.ADMIN_FORCE_REGISTER, username), () -> {
            CentralAccountAuthority authority = state.centralAccountAuthority;
            if (authority != null) {
                CredentialDecision decision = Credentials.await(authority.forceRegister(username, password));
                AuthResult result = Credentials.toAuthResult(decision.status());
                if (result == AuthResult.SUCCESS && decision.uniqueId() != null) {
                    state.events.callEvent(new UserRegisteredEvent(decision.uniqueId(), decision.username(), "", true));
                }
                return result;
            }
            String normalizedUsername = Credentials.normalizeUsername(username);
            if (!state.settings.NICKNAME.matches(normalizedUsername)) {
                return AuthResult.INVALID_USERNAME;
            }
            if (!state.settings.PASSWORD.isValid(password)) {
                return AuthResult.INVALID_PASSWORD_FORMAT;
            }
            if (state.repository.findByUsername(normalizedUsername).isPresent()) {
                return AuthResult.ALREADY_REGISTERED;
            }
            UUID uniqueId = offlineUniqueId(username);
            if (state.repository.findByUniqueId(uniqueId).isPresent()) {
                return AuthResult.ALREADY_REGISTERED;
            }
            AuthRecord record = new AuthRecord(
                    uniqueId,
                    normalizedUsername,
                    username,
                    PasswordHasher.hash(password, state.settings),
                    state.clock.millis(),
                    null
            );
            if (!state.repository.create(record)) {
                return AuthResult.ALREADY_REGISTERED;
            }
            Session online = state.sessions.get(uniqueId);
            String ip = (online != null && online.ip() != null) ? online.ip() : "";
            state.events.callEvent(new UserRegisteredEvent(uniqueId, record.realName(), ip, true));
            return AuthResult.SUCCESS;
        });
    }

    /** Пускает подключённого игрока без пароля. */
    public CompletableFuture<AuthResult> forceLogin(String username) {
        return guard.guarded(guard.adminContext(AuthOperation.ADMIN_FORCE_LOGIN, username), () -> {
            Map.Entry<UUID, Session> entry = null;
            for (Map.Entry<UUID, Session> candidate : state.sessions.entrySet()) {
                AuthRecord record = candidate.getValue().record();
                if (record != null && record.username().equalsIgnoreCase(username)) {
                    entry = candidate;
                    break;
                }
            }
            if (entry == null) {
                return AuthResult.PLAYER_NOT_FOUND;
            }
            if (entry.getValue().status() == AuthStatus.AUTHENTICATED) {
                return AuthResult.ALREADY_AUTHENTICATED;
            }
            return authenticator.authenticate(entry.getKey(), entry.getValue(), UserAuthenticatedEvent.Cause.ADMIN);
        });
    }

    /** Переключает лицензионный режим аккаунта по имени (команда администратора). */
    public CompletableFuture<AuthResult> togglePremium(String username) {
        return guard.guarded(guard.adminContext(AuthOperation.PREMIUM_CHANGE, username), () -> {
            CentralAccountAuthority authority = state.centralAccountAuthority;
            if (authority != null) {
                CredentialDecision decision = Credentials.await(authority.togglePremium(username));
                AuthResult result = Credentials.toAuthResult(decision.status());
                if (result == AuthResult.SUCCESS && decision.uniqueId() != null) {
                    state.events.callEvent(new PremiumStateChangedEvent(decision.uniqueId(), decision.username(), decision.premium()));
                }
                return result;
            }
            AuthRecord record = findByName(username);
            return record != null ? togglePremiumLocal(record) : AuthResult.PLAYER_NOT_FOUND;
        });
    }

    /** Переключает лицензионный режим своего аккаунта. */
    public CompletableFuture<AuthResult> togglePremium(UUID uniqueId) {
        Session session = state.sessions.get(uniqueId);
        String username = (session != null && session.record() != null) ? session.record().realName() : "";
        AuthOperationContext context = new AuthOperationContext(
                AuthOperation.PREMIUM_CHANGE,
                uniqueId,
                username,
                session != null ? session.ip() : null,
                Map.of()
        );
        return guard.guarded(context, () -> {
            CentralAccountAuthority authority = state.centralAccountAuthority;
            if (authority != null) {
                CredentialDecision decision = Credentials.await(authority.togglePremium(username));
                AuthResult result = Credentials.toAuthResult(decision.status());
                if (result == AuthResult.SUCCESS) {
                    if (session != null && session.record() != null) {
                        updateOnlineRecord(session.record().withPremium(decision.premium()));
                    }
                    state.events.callEvent(new PremiumStateChangedEvent(uniqueId, username, decision.premium()));
                }
                return result;
            }
            return state.repository.findByUniqueId(uniqueId).map(this::togglePremiumLocal).orElse(AuthResult.PLAYER_NOT_FOUND);
        });
    }

    private AuthResult registerRemote(CredentialAuthority authority, UUID uniqueId, String username, String password, Session session) {
        CredentialDecision decision = Credentials.await(authority.register(uniqueId, username, password, session.ip()));
        AuthResult result = Credentials.toAuthResult(decision.status());
        if (result != AuthResult.SUCCESS) {
            return result;
        }
        AuthRecord record = Credentials.toRemoteRecord(decision, uniqueId, username, state.clock.millis());
        if (record == null) {
            return AuthResult.OPERATION_DENIED;
        }
        return completeRegistration(uniqueId, session, record);
    }

    private AuthResult registerLocal(UUID uniqueId, String username, String normalizedUsername, String password, Session session) {
        if (state.repository.findByUsername(normalizedUsername).isPresent()) {
            return AuthResult.USERNAME_TAKEN;
        }
        long now = state.clock.millis();
        AuthRecord record = AuthRecord.registered(
                uniqueId,
                normalizedUsername,
                username,
                PasswordHasher.hash(password, state.settings),
                now,
                session.ip()
        );
        if (!state.repository.create(record)) {
            boolean exists = state.repository.findByUniqueId(uniqueId).isPresent();
            return exists ? AuthResult.ALREADY_REGISTERED : AuthResult.USERNAME_TAKEN;
        }
        return completeRegistration(uniqueId, session, record);
    }

    /** После регистрации игрок сразу считается вошедшим. */
    private AuthResult completeRegistration(UUID uniqueId, Session session, AuthRecord record) {
        state.replaceSession(uniqueId, session, session.with(record, AuthStatus.AUTHENTICATED));
        state.rejoin.authenticated(uniqueId);
        state.events.callEvent(new UserRegisteredEvent(uniqueId, record.realName(), session.ip() != null ? session.ip() : "", false));
        state.events.callEvent(new UserAuthenticatedEvent(uniqueId, record.realName(), UserAuthenticatedEvent.Cause.REGISTER));
        return AuthResult.SUCCESS;
    }

    private AuthResult togglePremiumLocal(AuthRecord record) {
        boolean premium = !record.premium();
        state.repository.updatePremium(record.uniqueId(), premium);
        PremiumTrial.clear(state.repository, record.username());
        updateOnlineRecord(record.withPremium(premium));
        state.events.callEvent(new PremiumStateChangedEvent(record.uniqueId(), record.realName(), premium));
        return AuthResult.SUCCESS;
    }

    /** Если владелец аккаунта сейчас на сервере, подменяет запись в его сессии, не трогая статус. */
    private void updateOnlineRecord(AuthRecord record) {
        Session session = state.sessions.get(record.uniqueId());
        if (session == null) {
            return;
        }
        state.replaceSession(record.uniqueId(), session, session.with(record));
    }

    private AuthRecord findByName(String username) {
        return state.repository.findByUsername(Credentials.normalizeUsername(username)).orElse(null);
    }

    /** UUID, который Minecraft выдаёт игроку без лицензии. */
    private static UUID offlineUniqueId(String username) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
    }
}
