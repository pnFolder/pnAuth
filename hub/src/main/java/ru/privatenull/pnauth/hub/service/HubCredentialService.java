package ru.privatenull.pnauth.hub.service;

import ru.privatenull.pnauth.api.TotpSetup;
import ru.privatenull.pnauth.config.settings.AuthSettings;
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

public class HubCredentialService {
    private static final long ADDON_PRUNE_INTERVAL_MILLIS = 60_000L;

    private final AuthRepository repository;
    private final TotpService totp;
    private final AuthSettings settings;
    private final Clock clock;
    private final ConcurrentHashMap<UUID, Attempt> attempts = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, PendingTotp> pendingTotp = new ConcurrentHashMap<>();
    private final AtomicLong lastAddonPrune = new AtomicLong();

    public HubCredentialService(AuthRepository repository, TotpService totp) {
        this(repository, totp, AuthSettings.defaults(), Clock.systemUTC());
    }

    public HubCredentialService(AuthRepository repository, TotpService totp, AuthSettings settings) {
        this(repository, totp, settings, Clock.systemUTC());
    }

    public HubCredentialService(AuthRepository repository, TotpService totp, AuthSettings settings, Clock clock) {
        this.repository = repository;
        this.totp = totp;
        this.settings = settings;
        this.clock = clock;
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
                record.totpSecret() != null && !record.totpSecret().isBlank()
        );
    }

    public CredentialResult register(CredentialRequest request) {
        UUID id = parseId(request.uniqueId);
        if (id == null) {
            return new CredentialResult("INVALID_REQUEST");
        }
        if (!settings.isUsernameValid(request.username) || !settings.isPasswordValid(request.password)) {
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
        long now = clock.millis();
        Attempt attempt = attempts.get(id);
        if (attempt != null && attempt.lockedUntil() > now) {
            return new CredentialResult("LOCKED_OUT");
        }
        AuthRecord record = find(request);
        if (record == null) {
            return new CredentialResult("NOT_REGISTERED");
        }
        if (!PasswordHasher.matches(request.password, record.passwordHash())) {
            int failures = (attempt != null ? attempt.failures() : 0) + 1;
            attempts.put(
                    id,
                    failures >= settings.maxLoginAttempts()
                            ? new Attempt(0, now + settings.lockoutDuration().toMillis())
                            : new Attempt(failures, 0)
            );
            return new CredentialResult("INVALID_CREDENTIALS");
        }
        attempts.remove(id);
        if (PasswordHasher.needsRehash(record.passwordHash(), settings)) {
            repository.updatePassword(record.uniqueId(), PasswordHasher.hash(request.password, settings));
        }
        repository.updateLastLogin(record.uniqueId(), now);
        repository.updateLastIp(record.uniqueId(), (request.ip != null && !request.ip.isBlank()) ? request.ip : null);
        boolean totpEnabled = record.totpSecret() != null && !record.totpSecret().isBlank();
        return new CredentialResult(
                totpEnabled ? "TOTP_REQUIRED" : "SUCCESS",
                record.uniqueId().toString(),
                record.realName(),
                record.premium(),
                totpEnabled
        );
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
        if (!PasswordHasher.matches(request.currentPassword, record.passwordHash())) {
            return new CredentialResult("INVALID_CREDENTIALS");
        }
        if (!settings.isPasswordValid(request.newPassword)) {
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
        if (!PasswordHasher.matches(request.password, record.passwordHash())) {
            return new TotpResult("INVALID_CREDENTIALS");
        }
        String secret = totp.generateSecret();
        String issuer = (request.issuer == null || request.issuer.isBlank()) ? "pnAuth" : request.issuer;
        TotpSetup setup = new TotpSetup(
                secret,
                totp.provisioningUri(issuer, record.realName(), secret),
                totp.generateRecoveryCodes(16)
        );
        pendingTotp.put(id, new PendingTotp(setup, clock.millis() + 300_000L));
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
        String encrypted = record.totpSecret();
        if (encrypted == null) {
            return new CredentialResult("TOTP_NOT_ENABLED");
        }
        boolean totpValid;
        try {
            totpValid = totp.verify(totp.decrypt(encrypted), request.code);
        } catch (RuntimeException ignored) {
            totpValid = false;
        }
        boolean valid = totpValid || totp.consumeRecoveryCode(id, request.code);
        return new CredentialResult(valid ? "SUCCESS" : "TOTP_INVALID", id.toString(), record.realName());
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
        if (!PasswordHasher.matches(request.password, record.passwordHash())) {
            return new CredentialResult("INVALID_CREDENTIALS");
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
        if (!PasswordHasher.matches(request.password, record.passwordHash())) {
            return new CredentialResult("INVALID_CREDENTIALS");
        }
        repository.deleteByUniqueId(id);
        attempts.remove(id);
        pendingTotp.remove(id);
        return new CredentialResult("SUCCESS", id.toString(), record.realName());
    }

    public CredentialResult adminUnregister(UsernameRequest request) {
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (record == null) {
            return new CredentialResult("PLAYER_NOT_FOUND");
        }
        repository.deleteByUniqueId(record.uniqueId());
        attempts.remove(record.uniqueId());
        pendingTotp.remove(record.uniqueId());
        return new CredentialResult("SUCCESS", record.uniqueId().toString(), record.realName());
    }

    public CredentialResult adminChangePassword(AdminPasswordRequest request) {
        if (!settings.isPasswordValid(request.password)) {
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
        if (!settings.isUsernameValid(request.username) || !settings.isPasswordValid(request.password)) {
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
        if (record == null) {
            return new CredentialResult("PLAYER_NOT_FOUND");
        }
        boolean toggledPremium = !record.premium();
        repository.updatePremium(record.uniqueId(), toggledPremium);
        return new CredentialResult(
                "SUCCESS",
                record.uniqueId().toString(),
                record.realName(),
                toggledPremium,
                record.totpSecret() != null && !record.totpSecret().isBlank()
        );
    }

    public PremiumResult premium(UsernameRequest request) {
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        return new PremiumResult(record != null && record.premium());
    }

    public AdmissionResult admission(AdmissionRequest request) {
        if (!request.excluded && request.onlineAccounts >= request.maxOnline) {
            return new AdmissionResult(false, false, "ONLINE_IP_LIMIT");
        }
        AuthRecord record = repository.findByUsername(safeLower(request.username)).orElse(null);
        if (record == null && !request.excluded && repository.countRegisteredIp(request.ip) >= request.maxRegistered) {
            return new AdmissionResult(false, false, "REGISTERED_IP_LIMIT");
        }
        return new AdmissionResult(true, record != null && record.premium(), "ALLOWED");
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

    private record Attempt(int failures, long lockedUntil) {
    }

    private record PendingTotp(TotpSetup setup, long expiresAt) {
    }
}
