package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.verification.VerificationBinding;
import ru.privatenull.pnauth.verification.VerificationLinkCode;
import ru.privatenull.pnauth.verification.VerificationService;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Бот, который работает в Hub, глазами прокси. Код привязки кладётся в общее хранилище, а подтверждение,
 * отмена и отвязка отправляются в Hub.
 */
public final class RemoteBot implements GameLink {
    /** Хранилище, где Hub описывает своих ботов. */
    public static final String NAMESPACE = "pnauth-hub-bots";
    /** Метка кода в шаблоне ссылки. */
    public static final String CODE = "PNCODE";

    private record Pending(String account, Instant until) {
    }

    private final String id;
    private final VerificationService verification;
    private final BiConsumer<UUID, Map<String, String>> toHub;
    private final Map<UUID, VerificationLinkCode> codes = new ConcurrentHashMap<>();
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();
    private volatile String name = "";
    private volatile String hint = "";
    private volatile String url = "";
    private volatile int minutes = 5;
    private volatile Duration loginTimeout = Duration.ofMinutes(2);

    /** Сколько ждать подтверждения входа в этом боте. */
    public Duration loginTimeout() {
        return loginTimeout;
    }

    public RemoteBot(String id, VerificationService verification, BiConsumer<UUID, Map<String, String>> toHub) {
        this.id = id;
        this.verification = verification;
        this.toHub = toHub;
    }

    /** Описание бота одной строкой для хранилища. */
    public static String describe(ChatBot bot) {
        return String.join("\n", bot.displayName(), bot.openHint().replace('\n', ' '), bot.openUrl(CODE),
            Integer.toString(bot.codeMinutes()), Long.toString(bot.defaultTimeout().toSeconds()));
    }

    public RemoteBot update(String description) {
        String[] parts = description.split("\n", -1);
        if (parts.length >= 4) {
            name = parts[0];
            hint = parts[1];
            url = parts[2];
            minutes = Integer.parseInt(parts[3]);
            if (parts.length > 4) {
                loginTimeout = Duration.ofSeconds(Long.parseLong(parts[4]));
            }
        }
        return this;
    }

    /** Hub сообщает, что привязка ждёт подтверждения; пустой аккаунт — больше не ждёт. */
    public void pending(UUID playerId, String account) {
        if (account == null || account.isEmpty()) {
            codes.remove(playerId);
            pending.remove(playerId);
            return;
        }
        codes.remove(playerId);
        pending.put(playerId, new Pending(account, Instant.now().plus(Duration.ofMinutes(minutes))));
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String displayName() {
        return name;
    }

    @Override
    public boolean ready() {
        return !name.isEmpty();
    }

    @Override
    public String openHint() {
        return hint;
    }

    @Override
    public String openUrl(String code) {
        return url.replace(CODE, code);
    }

    @Override
    public CompletableFuture<String> issueCode(UUID playerId) {
        VerificationLinkCode known = codes.get(playerId);
        if (known != null && known.expiresAt().isAfter(Instant.now().plusSeconds(30))) {
            return CompletableFuture.completedFuture(known.code());
        }
        return verification.issueLinkCode(playerId, id, Duration.ofMinutes(minutes)).thenApply(link -> {
            codes.put(playerId, link);
            return link.code();
        });
    }

    @Override
    public int codeMinutesLeft(UUID playerId) {
        VerificationLinkCode known = codes.get(playerId);
        return known == null ? minutes
            : (int) Math.max(1L, (Duration.between(Instant.now(), known.expiresAt()).toSeconds() + 59) / 60);
    }

    @Override
    public boolean hasPending(UUID playerId) {
        Pending link = pending.get(playerId);
        return link != null && link.until().isAfter(Instant.now());
    }

    @Override
    public String pendingAccount(UUID playerId) {
        return hasPending(playerId) ? pending.get(playerId).account() : null;
    }

    @Override
    public CompletableFuture<Boolean> accept(UUID playerId) {
        boolean waiting = hasPending(playerId);
        if (waiting) {
            pending.remove(playerId);
            send(playerId, "accept");
        }
        return CompletableFuture.completedFuture(waiting);
    }

    @Override
    public boolean deny(UUID playerId) {
        boolean waiting = hasPending(playerId);
        if (waiting) {
            pending.remove(playerId);
            send(playerId, "deny");
        }
        return waiting;
    }

    @Override
    public CompletableFuture<Boolean> unlink(UUID playerId) {
        return binding(playerId).thenApply(found -> {
            found.ifPresent(binding -> send(playerId, "unlink"));
            return found.isPresent();
        });
    }

    @Override
    public CompletableFuture<Optional<VerificationBinding>> binding(UUID playerId) {
        return verification.bindings(playerId)
            .thenApply(all -> all.stream().filter(binding -> id.equals(binding.providerId())).findFirst());
    }

    private void send(UUID playerId, String operation) {
        toHub.accept(playerId, Map.of("bot", id, "op", operation));
    }
}
