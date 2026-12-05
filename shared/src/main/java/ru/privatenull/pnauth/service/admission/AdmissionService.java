package ru.privatenull.pnauth.service.admission;

import ru.privatenull.pnauth.service.premium.PremiumTrial;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.api.AccessBlocks;
import ru.privatenull.pnauth.api.AdmissionDecision;
import ru.privatenull.pnauth.event.AdmissionEvaluatedEvent;
import ru.privatenull.pnauth.event.PreAuthOperationEvent;
import ru.privatenull.pnauth.extension.AuthOperation;
import ru.privatenull.pnauth.extension.AuthOperationContext;
import ru.privatenull.pnauth.extension.AuthPolicyDecision;
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority;
import ru.privatenull.pnauth.service.core.AuthState;
import ru.privatenull.pnauth.service.core.Credentials;
import ru.privatenull.pnauth.storage.AuthRecord;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.UUID;
import java.util.function.Supplier;

/** Решает, пускать ли игрока на сервер: задержка перезахода, баны IP, лимиты аккаунтов с одного IP, правила расширений. */
public class AdmissionService {
    private final AuthState state;

    public AdmissionService(AuthState state) {
        this.state = state;
    }

    public CompletableFuture<AdmissionDecision> checkAdmission(String username, String ip, int onlineAccountsFromIp) {
        AuthOperationContext context = new AuthOperationContext(
                AuthOperation.ADMISSION,
                null,
                username,
                ip,
                Map.of("onlineAccountsFromIp", Integer.toString(onlineAccountsFromIp))
        );
        PreAuthOperationEvent event = new PreAuthOperationEvent(context);
        state.events.callEvent(event);
        if (event.cancelled()) {
            return completed(username, ip, denied(AdmissionDecision.Reason.POLICY_DENIED));
        }
        return state.extensions.evaluate(context).thenCompose(policy -> onWorker(() -> {
            if (!(policy instanceof AuthPolicyDecision.Allow)) {
                return completed(username, ip, denied(AdmissionDecision.Reason.POLICY_DENIED));
            }
            if (state.settings.NICKNAME.CHECK_ON_JOIN && !state.settings.NICKNAME.matches(username)) {
                return completed(username, ip, denied(AdmissionDecision.Reason.INVALID_NAME));
            }
            long wait = state.rejoin.remainingSeconds(username);
            if (wait > 0 && !state.settings.ACCOUNTS_PER_IP.ignores(ip)) {
                return completed(username, ip,
                    new AdmissionDecision(false, false, AdmissionDecision.Reason.REJOIN_DELAY, List.of(), wait));
            }
            CentralAccountAuthority central = state.centralAccountAuthority;
            if (central != null && state.bans.isBanned(ip)) {
                return completed(username, ip, denied(AdmissionDecision.Reason.BANNED));
            }
            return decide(central, username, ip, onlineAccountsFromIp).thenApply(decision -> publish(username, ip, decision));
        })).toCompletableFuture();
    }

    /** В режиме HUB задержки и баны — запросы по сети: поток прокси их ждать не должен. */
    private CompletableFuture<AdmissionDecision> onWorker(
            Supplier<CompletableFuture<AdmissionDecision>> check) {
        return state.addonDataAuthority == null ? check.get()
            : state.async(check::get).thenCompose(result -> result);
    }

    private CompletableFuture<AdmissionDecision> decide(
            CentralAccountAuthority central,
            String username,
            String ip,
            int onlineAccountsFromIp
    ) {
        SecurityFile.AccountsPerIp perIp = state.settings.ACCOUNTS_PER_IP;
        boolean excluded = perIp.ignores(ip);
        if (central != null) {
            return central.checkAdmission(
                    username,
                    ip,
                    onlineAccountsFromIp,
                    perIp.MAX_ONLINE,
                    perIp.MAX_REGISTERED,
                    excluded
            ).toCompletableFuture();
        }
        return state.async(() -> {
            if (state.bans.isBanned(ip)) {
                return denied(AdmissionDecision.Reason.BANNED);
            }
            if (!excluded && onlineAccountsFromIp >= perIp.MAX_ONLINE) {
                return denied(AdmissionDecision.Reason.ONLINE_IP_LIMIT);
            }
            AuthRecord record = state.repository.findByUsername(Credentials.normalizeUsername(username)).orElse(null);
            if (record == null && !excluded && registeredFrom(ip, perIp) >= perIp.MAX_REGISTERED) {
                List<String> accounts = !perIp.SHOW_NAMES ? List.of()
                    : recentFrom(ip, perIp).stream()
                        .map(other -> other.realName() != null && !other.realName().isBlank() ? other.realName() : other.username())
                        .toList();
                return new AdmissionDecision(false, false, AdmissionDecision.Reason.REGISTERED_IP_LIMIT, accounts);
            }
            if (record != null && state.settings.NICKNAME.REQUIRE_ORIGINAL_CASE && record.realName() != null
                && !record.realName().isBlank() && !record.realName().equals(username)) {
                return new AdmissionDecision(false, false, AdmissionDecision.Reason.WRONG_NAME_CASE,
                    List.of(record.realName()));
            }
            if (record != null && state.protection.frozen(record.uniqueId())) {
                return denied(AdmissionDecision.Reason.FROZEN);
            }
            long locked = record == null ? 0 : Math.max(state.failedAttempts.lockedSecondsFrom(record.uniqueId(), ip),
                state.failedTotpAttempts.lockedSecondsFrom(record.uniqueId(), ip));
            if (locked > 0) {
                return new AdmissionDecision(false, false, AdmissionDecision.Reason.LOCKED_OUT, List.of(), locked);
            }
            boolean premium = record != null && record.premium() && state.files.methods.PREMIUM.ENABLED
                && !PremiumTrial.rollbackExpired(state.repository, record, state.clock.millis());
            return new AdmissionDecision(true, premium, AdmissionDecision.Reason.ALLOWED);
        });
    }

    /** Сколько аккаунтов зарегистрировано с IP; при recent-days — только тех, кто заходил недавно. */
    private long registeredFrom(String ip, SecurityFile.AccountsPerIp perIp) {
        return perIp.RECENT_DAYS == 0
            ? state.repository.countRegisteredIp(ip)
            : recentFrom(ip, perIp).size();
    }

    private List<AuthRecord> recentFrom(String ip, SecurityFile.AccountsPerIp perIp) {
        int days = perIp.RECENT_DAYS;
        long since = days == 0 ? Long.MIN_VALUE : state.clock.millis() - days * 86_400_000L;
        return state.repository.findByIp(ip).stream()
            .filter(other -> ip.equals(other.registeredIp()))
            .filter(other -> Math.max(other.registeredAt(), other.lastLoginAt() != null ? other.lastLoginAt() : 0L) >= since)
            .toList();
    }

    /**
     * Временные блокировки ника или IP. Для ника: задержка перезахода, блокировка входа аккаунта
     * и бан его последнего IP. При {@code lift} снимает их и возвращает, что было снято.
     */
    public CompletableFuture<AccessBlocks> blocks(String target, boolean lift) {
        if (target == null || target.isBlank()) {
            return CompletableFuture.completedFuture(AccessBlocks.NONE);
        }
        if (target.contains(".") || target.contains(":")) {
            long ban = state.bans.remainingSeconds(target);
            if (lift) {
                state.bans.unban(target);
            }
            return CompletableFuture.completedFuture(new AccessBlocks(0, 0, ban));
        }
        return state.async(() -> {
            long rejoin = state.rejoin.remainingSeconds(target);
            AuthRecord record = accountFor(target);
            long lockout = 0;
            long ban = 0;
            String ip = null;
            if (record != null) {
                lockout = Math.max(state.failedAttempts.lockedSeconds(record.uniqueId()),
                    state.failedTotpAttempts.lockedSeconds(record.uniqueId()));
                ip = record.lastIp() != null && !record.lastIp().isBlank() ? record.lastIp() : record.registeredIp();
                ban = state.bans.remainingSeconds(ip);
            }
            if (lift) {
                state.rejoin.release(target);
                if (record != null) {
                    state.failedAttempts.reset(record.uniqueId());
                    state.failedTotpAttempts.reset(record.uniqueId());
                    state.bans.unban(ip);
                }
            }
            return new AccessBlocks(rejoin, lockout, ban);
        });
    }

    /** Аккаунт по нику: в своей базе или, в режиме HUB, в Hub. */
    private AuthRecord accountFor(String username) {
        String name = Credentials.normalizeUsername(username);
        var authority = state.credentialAuthority;
        if (authority == null) {
            return state.repository.findByUsername(name).orElse(null);
        }
        UUID nobody = new UUID(0, 0);
        return Credentials.toRemoteRecord(Credentials.await(authority.lookup(nobody, name)), nobody, username,
            state.clock.millis());
    }

    private CompletableFuture<AdmissionDecision> completed(String username, String ip, AdmissionDecision decision) {
        return CompletableFuture.completedFuture(publish(username, ip, decision));
    }

    private AdmissionDecision publish(String username, String ip, AdmissionDecision decision) {
        state.events.callEvent(new AdmissionEvaluatedEvent(username, ip, decision));
        return decision;
    }

    private AdmissionDecision denied(AdmissionDecision.Reason reason) {
        return new AdmissionDecision(false, false, reason);
    }
}
