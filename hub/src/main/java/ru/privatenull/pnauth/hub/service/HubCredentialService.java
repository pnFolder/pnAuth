package ru.privatenull.pnauth.hub.service;

import ru.privatenull.pnauth.service.premium.PremiumTrial;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.security.IpBanStore;
import ru.privatenull.pnauth.security.SharedLimits;
import ru.privatenull.pnauth.service.core.AuthAttempts;
import ru.privatenull.pnauth.hub.wire.request.AddonEntriesRequest;
import ru.privatenull.pnauth.hub.wire.request.AddonKeyRequest;
import ru.privatenull.pnauth.hub.wire.request.AddonPutRequest;
import ru.privatenull.pnauth.hub.wire.request.AdminPasswordRequest;
import ru.privatenull.pnauth.hub.wire.request.AdmissionRequest;
import ru.privatenull.pnauth.hub.wire.response.AddonAckResult;
import ru.privatenull.pnauth.hub.wire.response.AddonDeleteResult;
import ru.privatenull.pnauth.hub.wire.response.AddonEntriesResult;
import ru.privatenull.pnauth.hub.wire.response.AddonValueResult;
import ru.privatenull.pnauth.hub.wire.response.AdmissionResult;
import ru.privatenull.pnauth.hub.wire.request.BeginTotpRequest;
import ru.privatenull.pnauth.hub.wire.request.ChangePasswordRequest;
import ru.privatenull.pnauth.hub.wire.request.CredentialRequest;
import ru.privatenull.pnauth.hub.wire.response.CredentialResult;
import ru.privatenull.pnauth.hub.wire.request.DisableTotpRequest;
import ru.privatenull.pnauth.hub.wire.request.PlayerRequest;
import ru.privatenull.pnauth.hub.wire.response.PremiumResult;
import ru.privatenull.pnauth.hub.wire.request.TotpCodeRequest;
import ru.privatenull.pnauth.hub.wire.response.TotpResult;
import ru.privatenull.pnauth.hub.wire.request.UnregisterRequest;
import ru.privatenull.pnauth.hub.wire.request.UsernameRequest;
import ru.privatenull.pnauth.security.password.PasswordHasher;
import ru.privatenull.pnauth.security.totp.TotpService;
import ru.privatenull.pnauth.storage.AuthRecord;
import ru.privatenull.pnauth.storage.AuthRepository;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.privatenull.pnauth.security.AccountProtection;

public class HubCredentialService {
    private static final long ADDON_PRUNE_INTERVAL_MILLIS = 60_000L;

    private final AuthRepository repository;
    private final TotpService totp;
    private volatile SecurityFile settings;
    private volatile LoginMethodsFile methods;
    private final Clock clock;
    private final SharedLimits limits;
    private final IpBanStore bans;
    private volatile AuthAttempts passwordAttempts;
    private volatile AuthAttempts codeAttempts;
    private final ConcurrentHashMap<UUID, PendingTotp> pendingTotp = new ConcurrentHashMap<>();
    private final AtomicLong lastAddonPrune = new AtomicLong();

    public HubCredentialService(AuthRepository repository, TotpService totp) {
        this(repository, totp, SecurityFile.plain(), Clock.systemUTC());
    }

    public HubCredentialService(AuthRepository repository, TotpService totp, SecurityFile settings) {
        this(repository, totp, settings, Clock.systemUTC());
    }

    public HubCredentialService(AuthRepository repository, TotpService totp, SecurityFile settings, Clock clock) {
        this.repository = repository;
        this.totp = totp;
        this.clock = clock;
        // Те же записи читают прокси, поэтому блокировки переживают перезапуск и снимаются /pnauth unlock.
        this.limits = new SharedLimits(repository, clock);
        this.bans = new IpBanStore(clock).share(limits);
        configure(settings, new LoginMethodsFile());
    }

    /** Правила паролей, лимиты попыток и сроки блокировок. */
    public final void configure(SecurityFile settings, LoginMethodsFile methods) {
        this.settings = settings;
        this.methods = methods;
        this.passwordAttempts = new AuthAttempts(settings.ATTEMPTS.MAX, settings.ATTEMPTS.LOCKOUT, clock)
                .share(limits, "login");
        this.codeAttempts = new AuthAttempts(methods.TOTP.MAX_ATTEMPTS, methods.TOTP.LOCKOUT, clock)
                .share(limits, "totp");
    }

    /** Проверка пароля с учётом попыток: {@code null} — верный. */
    private String checkPassword(AuthRecord record, String password, String ip) {
        UUID id = record.uniqueId();
        if (passwordAttempts.isLocked(id)) {
            return "LOCKED_OUT";
        }
        if (password != null && PasswordHasher.matches(password, record.passwordHash())) {
            passwordAttempts.reset(id);
            return null;
        }
        if (!passwordAttempts.fail(id, ip)) {
            return "INVALID_CREDENTIALS";
        }
        if (settings.ATTEMPTS.IP_BAN) {
            bans.ban(ip, settings.ATTEMPTS.IP_BAN_TIME);
        }
        return "LOCKED_OUT";
    }

    /** Код 2FA или код восстановления с учётом попыток. */
    private String checkCode(AuthRecord record, String code) {
        UUID id = record.uniqueId();
        if (codeAttempts.isLocked(id)) {
            return "LOCKED_OUT";
        }
        boolean valid = false;
        try {
            valid = code != null && totp.verify(totp.decrypt(record.totpSecret()), code);
        } catch (RuntimeException ignored) {
            // Повреждённый секрет не должен закрывать коды восстановления.
        }
        if (valid || code != null && totp.consumeRecoveryCode(id, code)) {
            codeAttempts.reset(id);
            return null;
        }
        return codeAttempts.fail(id) ? "LOCKED_OUT" : "TOTP_INVALID";
    }

    /** Вход состоялся: пароль, 2FA и подтверждение пройдены. С этого момента действует сессия. */
    public CredentialResult recordLogin(CredentialRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        repository.updateLastLogin(id, clock.millis());
        if (request.ip != null && !request.ip.isBlank()) {
            repository.updateLastIp(id, request.ip);
        }
        return new CredentialResult("SUCCESS", id.toString());
    }

    /** Игрок вошёл под другим UUID (сменился лицензионный режим): переносим аккаунт. */
    public CredentialResult reassign(PlayerRequest request) {
        UUID id = parseId(request.uniqueId);
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (id == null || record == null) {
            return new CredentialResult("PLAYER_NOT_FOUND");
        }
        boolean moved = record.uniqueId().equals(id) || repository.reassignUniqueId(record.uniqueId(), id);
        return new CredentialResult(moved ? "SUCCESS" : "INVALID_REQUEST", id.toString());
    }

    public CredentialResult lookup(PlayerRequest request) {
        AuthRecord record = find(request);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        return new CredentialResult(
                "REGISTERED",
                record.uniqueId().toString(),
                record.realName(),
                record.premium(),
                record.totpSecret() != null && !record.totpSecret().isBlank(),
                record.lastIp(),
                record.lastLoginAt() == null ? null : Math.max(0, clock.millis() - record.lastLoginAt())
        );
    }

    /** Выход или заморозка на прокси: следующий вход только по паролю. */
    public CredentialResult forgetSession(PlayerRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        repository.updateLastIp(id, null);
        return new CredentialResult("SUCCESS", id.toString());
    }

    public CredentialResult register(CredentialRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        if (!settings.NICKNAME.matches(request.username) || !settings.PASSWORD.isValid(request.password)) {
            return new CredentialResult("INVALID_CREDENTIALS");
        }
        long now = clock.millis();
        String ip = (request.ip != null && !request.ip.isBlank()) ? request.ip : null;
        AuthRecord record = AuthRecord.registered(
                id,
                request.username.toLowerCase(Locale.ROOT),
                request.username,
                PasswordHasher.hash(request.password, settings),
                now,
                ip
        );
        return repository.create(record)
                ? new CredentialResult("SUCCESS", id.toString(), request.username)
                : new CredentialResult("ALREADY_REGISTERED");
    }

    public CredentialResult verify(CredentialRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        AuthRecord record = find(request);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        // Заморозить могли, пока игрок набирал пароль.
        if (frozen(record)) {
            return new CredentialResult("LOCKED_OUT");
        }
        String refused = checkPassword(record, request.password, request.ip);
        if (refused != null) {
            return new CredentialResult(refused);
        }
        if (PasswordHasher.needsRehash(record.passwordHash(), settings)) {
            repository.updatePassword(record.uniqueId(), PasswordHasher.hash(request.password, settings));
        }
        boolean totpEnabled = record.totpSecret() != null && !record.totpSecret().isBlank();
        return new CredentialResult(
                totpEnabled && methods.TOTP.ENABLED ? "TOTP_REQUIRED" : "SUCCESS",
                record.uniqueId().toString(),
                record.realName(),
                record.premium(),
                totpEnabled
        );
    }

    private boolean frozen(AuthRecord record) {
        return repository.findAddonData(AccountProtection.NAMESPACE,
                record.uniqueId().toString(), AccountProtection.FROZEN,
                clock.millis()).isPresent();
    }

    public CredentialResult changePassword(ChangePasswordRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        AuthRecord record = repository.findByUniqueId(id).orElse(null);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        String refused = checkPassword(record, request.currentPassword, null);
        if (refused != null) {
            return new CredentialResult(refused);
        }
        if (!settings.PASSWORD.isValid(request.newPassword)) {
            return new CredentialResult("INVALID_NEW_PASSWORD");
        }
        repository.updatePassword(record.uniqueId(), PasswordHasher.hash(request.newPassword, settings));
        repository.updateLastIp(record.uniqueId(), null);
        return new CredentialResult("SUCCESS", record.uniqueId().toString(), record.realName());
    }

    public TotpResult beginTotp(BeginTotpRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new TotpResult("INVALID_REQUEST");
        }
        AuthRecord record = repository.findByUniqueId(id).orElse(null);
        if (record == null) {
            return new TotpResult("NOT_REGISTERED");
        }
        if (record.totpSecret() != null && !record.totpSecret().isBlank()) {
            return new TotpResult("TOTP_ALREADY_ENABLED");
        }
        if (!methods.TOTP.ENABLED) {
            return new TotpResult("INVALID_REQUEST");
        }
        String refused = checkPassword(record, request.password, null);
        if (refused != null) {
            return new TotpResult(refused);
        }
        String secret = totp.generateSecret();
        String issuer = (request.issuer == null || request.issuer.isBlank()) ? "pnAuth" : request.issuer;
        TotpSetup setup = new TotpSetup(
                secret,
                totp.provisioningUri(issuer, record.realName(), secret),
                totp.generateRecoveryCodes(methods.TOTP.RECOVERY_CODES)
        );
        pendingTotp.put(id, new PendingTotp(setup, clock.millis() + methods.TOTP.SETUP_TIME.toMillis()));
        return new TotpResult("SUCCESS", setup.secret(), setup.provisioningUri(), setup.recoveryCodes());
    }

    public CredentialResult confirmTotp(TotpCodeRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        PendingTotp pending = pendingTotp.get(id);
        if (pending == null) {
            return new CredentialResult("TOTP_SETUP_REQUIRED");
        }
        if (pending.expiresAt() < clock.millis()) {
            pendingTotp.remove(id, pending);
            return new CredentialResult("TOTP_SETUP_REQUIRED");
        }
        if (!totp.verify(pending.setup().secret(), request.code)) {
            return new CredentialResult("TOTP_INVALID");
        }
        totp.replaceTotpData(id, totp.encrypt(pending.setup().secret()), pending.setup().recoveryCodes());
        pendingTotp.remove(id, pending);
        return new CredentialResult("SUCCESS", id.toString());
    }

    public CredentialResult verifyTotp(TotpCodeRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        AuthRecord record = repository.findByUniqueId(id).orElse(null);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        if (record.totpSecret() == null) {
            return new CredentialResult("TOTP_NOT_ENABLED");
        }
        String refused = checkCode(record, request.code);
        return new CredentialResult(refused == null ? "SUCCESS" : refused, id.toString(), record.realName());
    }

    public CredentialResult disableTotp(DisableTotpRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        AuthRecord record = repository.findByUniqueId(id).orElse(null);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        String refused = checkPassword(record, request.password, null);
        if (refused != null) {
            return new CredentialResult(refused);
        }
        TotpCodeRequest codeRequest = new TotpCodeRequest();
        codeRequest.uniqueId = request.uniqueId;
        codeRequest.code = request.code;
        CredentialResult verified = verifyTotp(codeRequest);
        if (!"SUCCESS".equals(verified.status())) {
            return verified;
        }
        totp.clearTotpData(id);
        return new CredentialResult("SUCCESS", id.toString(), record.realName());
    }

    public CredentialResult unregister(UnregisterRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        AuthRecord record = repository.findByUniqueId(id).orElse(null);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        String refused = checkPassword(record, request.password, null);
        if (refused != null) {
            return new CredentialResult(refused);
        }
        repository.deleteByUniqueId(id);
        pendingTotp.remove(id);
        return new CredentialResult("SUCCESS", id.toString(), record.realName());
    }

    public CredentialResult adminUnregister(UsernameRequest request) {
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (record == null) {
            return new CredentialResult("PLAYER_NOT_FOUND");
        }
        repository.deleteByUniqueId(record.uniqueId());
        passwordAttempts.reset(record.uniqueId());
        codeAttempts.reset(record.uniqueId());
        pendingTotp.remove(record.uniqueId());
        return new CredentialResult("SUCCESS", record.uniqueId().toString(), record.realName());
    }

    public CredentialResult adminChangePassword(AdminPasswordRequest request) {
        if (!settings.PASSWORD.isValid(request.password)) {
            return new CredentialResult("INVALID_NEW_PASSWORD");
        }
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (record == null) {
            return new CredentialResult("PLAYER_NOT_FOUND");
        }
        repository.updatePassword(record.uniqueId(), PasswordHasher.hash(request.password, settings));
        repository.updateLastIp(record.uniqueId(), null);
        return new CredentialResult("SUCCESS", record.uniqueId().toString(), record.realName());
    }

    public CredentialResult forceRegister(AdminPasswordRequest request) {
        if (!settings.NICKNAME.matches(request.username) || !settings.PASSWORD.isValid(request.password)) {
            return new CredentialResult("INVALID_REQUEST");
        }
        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + request.username).getBytes(StandardCharsets.UTF_8));
        AuthRecord record = AuthRecord.registered(
                id,
                request.username.toLowerCase(Locale.ROOT),
                request.username,
                PasswordHasher.hash(request.password, settings),
                clock.millis(),
                null
        );
        return repository.create(record)
                ? new CredentialResult("SUCCESS", id.toString(), request.username)
                : new CredentialResult("ALREADY_REGISTERED");
    }

    public CredentialResult togglePremium(UsernameRequest request) {
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (record == null) return new CredentialResult("PLAYER_NOT_FOUND");
        boolean toggledPremium = !record.premium();
        repository.updatePremium(record.uniqueId(), toggledPremium);
        PremiumTrial.clear(repository, record.username());
        return new CredentialResult("SUCCESS", record.uniqueId().toString(), record.realName(), toggledPremium,
            record.totpSecret() != null && !record.totpSecret().isBlank());
    }

    public PremiumResult premium(UsernameRequest request) {
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        return new PremiumResult(record != null && record.premium());
    }

    public PremiumResult premiumTrial(Map<?, ?> request) {
        String name = safeLower(String.valueOf(request.get("username")));
        return new PremiumResult(PremiumTrial.apply(repository, name, Long.parseLong(String.valueOf(request.get("seconds"))), clock.millis()));
    }

    public AdmissionResult admission(AdmissionRequest request) {
        if (!request.excluded && request.onlineAccounts >= request.maxOnline) {
            return new AdmissionResult(false, false, "ONLINE_IP_LIMIT");
        }
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (record == null && !request.excluded) {
            int days = settings.ACCOUNTS_PER_IP.RECENT_DAYS;
            List<AuthRecord> recent = recentFrom(request.ip, days);
            long registered = days == 0 ? repository.countRegisteredIp(request.ip) : recent.size();
            if (registered >= request.maxRegistered) {
                List<String> names = !settings.ACCOUNTS_PER_IP.SHOW_NAMES ? List.of()
                        : recent.stream().map(other -> other.realName() != null && !other.realName().isBlank()
                                ? other.realName() : other.username()).toList();
                return new AdmissionResult(false, false, "REGISTERED_IP_LIMIT", names, 0);
            }
        }
        if (record != null && settings.NICKNAME.REQUIRE_ORIGINAL_CASE && record.realName() != null
                && !record.realName().isBlank() && !record.realName().equals(request.username)) {
            return new AdmissionResult(false, false, "WRONG_NAME_CASE", List.of(record.realName()), 0);
        }
        // Заморозку ставят из бота в Hub: прокси о ней узнаёт здесь, в том числе для входа без пароля.
        if (record != null && frozen(record)) {
            return new AdmissionResult(false, false, "FROZEN");
        }
        long locked = record == null ? 0 : Math.max(
                passwordAttempts.lockedSecondsFrom(record.uniqueId(), request.ip),
                codeAttempts.lockedSecondsFrom(record.uniqueId(), request.ip));
        if (locked > 0) {
            return new AdmissionResult(false, false, "LOCKED_OUT", List.of(), locked);
        }
        return new AdmissionResult(true, record != null && record.premium() && methods.PREMIUM.ENABLED
                && !PremiumTrial.rollbackExpired(repository, record, clock.millis()), "ALLOWED");
    }

    private List<AuthRecord> recentFrom(String ip, int days) {
        long since = days == 0 ? Long.MIN_VALUE : clock.millis() - days * 86_400_000L;
        return repository.findByIp(ip).stream()
                .filter(other -> ip != null && ip.equals(other.registeredIp()))
                .filter(other -> Math.max(other.registeredAt(),
                        other.lastLoginAt() != null ? other.lastLoginAt() : 0L) >= since)
                .toList();
    }

    /** Аккаунты для команд администратора на прокси: хеши паролей и секреты 2FA не отдаются. */
    public Map<String, Object> accounts(Map<?, ?> request) {
        String by = String.valueOf(request.get("by"));
        String value = String.valueOf(request.get("value"));
        List<AuthRecord> found = switch (by) {
            case "uuid" -> repository.findByUniqueId(UUID.fromString(value)).stream().toList();
            case "name" -> repository.findByUsername(safeLower(value)).stream().toList();
            case "ip" -> repository.findByIp(value);
            default -> List.of();
        };
        return Map.of("accounts", found.stream().map(record -> {
            Map<String, Object> account = new LinkedHashMap<>();
            account.put("uniqueId", record.uniqueId().toString());
            account.put("username", record.username());
            account.put("realName", record.realName());
            account.put("registeredAt", record.registeredAt());
            account.put("lastLoginAt", record.lastLoginAt());
            account.put("premium", record.premium());
            account.put("registeredIp", record.registeredIp());
            account.put("lastIp", record.lastIp());
            account.put("totpEnabled", record.totpSecret() != null && !record.totpSecret().isBlank());
            account.put("dialogPreference", record.dialogPreference().name());
            return account;
        }).toList());
    }

    public Map<String, String> addonClaim(Map<?, ?> request) {
        long now = clock.millis();
        long ttl = Long.parseLong(String.valueOf(request.get("ttl")));
        return Map.of("holder", repository.claimAddonData(String.valueOf(request.get("namespace")),
            String.valueOf(request.get("owner")), String.valueOf(request.get("key")),
            String.valueOf(request.get("value")), now + ttl, now));
    }

    public Map<String, String> addonRelease(Map<?, ?> request) {
        repository.releaseAddonData(String.valueOf(request.get("namespace")), String.valueOf(request.get("owner")),
            String.valueOf(request.get("key")), String.valueOf(request.get("value")), clock.millis());
        return Map.of();
    }

    public AddonValueResult addonGet(AddonKeyRequest request) {
        Optional<String> value = repository.findAddonData(
                request.namespace,
                request.owner != null ? request.owner : "",
                request.key,
                clock.millis()
        );
        return value.map(found -> new AddonValueResult(true, found))
                .orElseGet(() -> new AddonValueResult(false, null));
    }

    public AddonEntriesResult addonEntries(AddonEntriesRequest request) {
        long now = clock.millis();
        pruneExpiredAddonDataPeriodically(now);
        return new AddonEntriesResult(
                repository.findAddonEntries(
                        request.namespace,
                        request.owner != null ? request.owner : "",
                        now
                )
        );
    }

    public AddonAckResult addonPut(AddonPutRequest request) {
        long now = clock.millis();
        pruneExpiredAddonDataPeriodically(now);
        Long expiresAt = request.ttlMillis != null ? now + request.ttlMillis : null;
        repository.putAddonData(
                request.namespace,
                request.owner != null ? request.owner : "",
                request.key,
                request.value,
                expiresAt,
                now
        );
        return new AddonAckResult(true);
    }

    public AddonDeleteResult addonDelete(AddonKeyRequest request) {
        boolean deleted = repository.deleteAddonData(
                request.namespace,
                request.owner != null ? request.owner : "",
                request.key
        );
        return new AddonDeleteResult(deleted);
    }

    private void pruneExpiredAddonDataPeriodically(long now) {
        long previous = lastAddonPrune.get();
        if (now - previous >= ADDON_PRUNE_INTERVAL_MILLIS && lastAddonPrune.compareAndSet(previous, now)) {
            repository.pruneExpiredAddonData(now);
        }
    }

    private AuthRecord find(PlayerRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id != null) {
            Optional<AuthRecord> byId = repository.findByUniqueId(id);
            if (byId.isPresent()) {
                return byId.get();
            }
        }
        if (request.username != null && !request.username.isBlank()) {
            return repository.findByUsername(request.username.toLowerCase(Locale.ROOT)).orElse(null);
        }
        return null;
    }

    private static String safeLower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private static UUID parseId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private record PendingTotp(TotpSetup setup, long expiresAt) {
    }
}
