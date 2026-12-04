package ru.privatenull.pnauth.verification.bot;

import org.pnfolder.pnlibrary.api.logging.PnLogger;
import ru.privatenull.pnauth.api.AddonStorage;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthResult;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.GhastCard;
import ru.privatenull.pnauth.security.AccountProtection;
import ru.privatenull.pnauth.verification.DefaultVerificationService;
import ru.privatenull.pnauth.verification.VerificationBinding;
import ru.privatenull.pnauth.verification.VerificationEndReason;
import ru.privatenull.pnauth.verification.VerificationProvider;
import ru.privatenull.pnauth.verification.VerificationRequest;
import ru.privatenull.pnauth.verification.VerificationService;
import ru.privatenull.pnauth.verification.bot.Banners.Banner;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * Общий бот pnAuth для мессенджеров (Telegram, VK, Discord). Игрок привязывает аккаунт кодом из
 * {@code /link <мессенджер>} и подтверждает привязку в игре; после этого вход в аккаунт подтверждается
 * кнопкой в боте, а в меню бота можно посмотреть статус, кикнуть себя, получить новый пароль,
 * выключить подтверждение и отвязать аккаунт.
 *
 * <p>Наследник отвечает только за связь с мессенджером: подключение, отправку и правку сообщений
 * с кнопками. Входящие сообщения он передаёт в {@link #onText} и {@link #onButton}.
 */
public abstract class ChatBot implements GameLink, VerificationProvider, AutoCloseable {
    /** Имя аккаунта в мессенджере в метаданных привязки. */
    public static final String ACCOUNT = "account";

    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9]{6}");
    private static final String PASSWORD_ALPHABET = "abcdefghijkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    /** Кнопка под сообщением: подпись и данные, которые вернутся боту при нажатии. */
    public record Button(String text, String data) {
    }

    /** Ограничения бота из его файла настроек. */
    public record Limits(int maxAccountsPerChat, int linkCodeMinutes, int loginTimeoutSeconds) {
    }

    /** Привязка, которую игрок ещё должен подтвердить в игре. */
    private record PendingLink(String chat, String account, Instant expiresAt,
                               CompletableFuture<String> notice) {
    }

    /** Отправленный запрос на вход: в какой чат и каким сообщением. */
    private static final class Sent {
        private final VerificationRequest request;
        private final String chat;
        private volatile String messageId;

        private Sent(VerificationRequest request, String chat) {
            this.request = request;
            this.chat = chat;
        }
    }

    protected final PnLogger logger;
    protected final Executor executor;
    private final String id;
    private final String displayName;
    private final Limits limits;
    private final BotTexts texts;
    private final BotButtons buttons;
    private final Markup markup;
    private final AuthApi api;
    private final VerificationService verification;
    private final AddonStorage chats;
    private final GamePlayers players;
    private final AuthMessages messages;
    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, PendingLink> pending = new ConcurrentHashMap<>();
    private volatile BotNetwork network;
    private volatile java.util.function.BiConsumer<UUID, String> pendingListener = (player, account) -> {
    };
    private volatile java.util.function.BooleanSupplier leader = () -> true;
    private final Map<UUID, Sent> sent = new ConcurrentHashMap<>();
    /** Подтверждённые входы, под которыми ещё висит кнопка «Запомнить это место»: по id запроса. */
    private final Map<UUID, Place> places = new ConcurrentHashMap<>();

    private record Place(String chat, UUID player, String ip, Instant expiresAt) {
    }

    private volatile AccountProtection protection;

    /** Заморозка и запомненные места; без них эти кнопки не показываются. */
    public void protection(AccountProtection value) {
        this.protection = value;
    }
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile String botName = "";
    private volatile ru.privatenull.pnauth.config.settings.PasswordRules passwordRules;
    /** Чаты, от которых ждём новый пароль следующим сообщением. */
    private final Map<String, Awaiting> awaiting = new ConcurrentHashMap<>();

    private record Awaiting(Input input, UUID player, Instant expiresAt) {
    }

    private enum Input {
        PASSWORD, PLAYER, ADMIN_ID
    }

    private volatile BotAdmins admins = new BotAdmins(BotAdmins.Config.NONE, null);
    private volatile java.util.function.Function<String, Optional<UUID>> lookup = name -> Optional.empty();

    /** Администраторы бота и поиск игрока по нику (для админ-панели). */
    public void admins(BotAdmins admins, java.util.function.Function<String, Optional<UUID>> lookup) {
        this.admins = admins;
        this.lookup = lookup;
    }

    public BotAdmins admins() {
        return admins;
    }

    /**
     * Присылает карточку аккаунта виджетом (сайт прямо в сообщении). {@code false} — виджетов нет или
     * отправить не вышло, тогда придёт обычное меню.
     */
    protected CompletableFuture<Boolean> sendCard(String chat, Map<String, Object> state, List<List<Button>> rows) {
        return CompletableFuture.completedFuture(false);
    }

    /**
     * Показывает карточку с таблицей (новым сообщением или на месте старого). {@code false} — мессенджер
     * этого не умеет или отказал, тогда идёт обычный текст.
     */
    protected CompletableFuture<Boolean> showTable(String chat, String messageId, String html, List<List<Button>> rows) {
        return CompletableFuture.completedFuture(false);
    }

    private void showCard(Banner banner, String chat, String messageId, String html, String text,
                          List<List<Button>> rows) {
        showTable(chat, messageId, html, rows)
            .exceptionally(error -> {
                logger.warning(displayName + ": карточка с таблицей не отправилась: " + cause(error));
                return false;
            })
            .thenAccept(done -> {
                if (!done) {
                    show(banner, chat, messageId, text, rows);
                }
            });
    }

    /** Данные карточки аккаунта этого чата; пустые — аккаунт не его. */
    protected final CompletableFuture<Map<String, Object>> card(String chat, UUID playerId) {
        return owns(chat, playerId).thenCompose(owned -> !owned
            ? CompletableFuture.completedFuture(Map.<String, Object>of())
            : account(playerId).thenApply(account -> {
                Map<String, Object> state = new LinkedHashMap<>();
                state.put("id", account.get("id"));
                state.put("name", account.get("name"));
                state.put("online", account.get("online"));
                state.put("last", account.get("lastLogin"));
                state.put("ip", account.get("ip"));
                state.put("confirm", account.get("confirm"));
                state.put("unlink", linkRules.unlinkInBot(id));
                state.put("en", !messages.formats().russian());
                return state;
            }));
    }

    private volatile java.util.function.Function<UUID, Optional<AuthUser>> records = id -> Optional.empty();

    /** Где взять аккаунт игрока, которого сейчас нет в игре: {@code AuthApi.user} знает только вошедших. */
    public void records(java.util.function.Function<UUID, Optional<AuthUser>> records) {
        this.records = records;
    }

    /** Аккаунт из базы (там настоящий ник), а если её нет — из сессии. */
    private Optional<AuthUser> user(UUID playerId) {
        return records.apply(playerId).or(() -> api.user(playerId));
    }

    /** Адрес мини-приложения; пусто — его нет. */
    protected String appUrl() {
        return "";
    }

    private Awaiting await(Input input, UUID player) {
        return new Awaiting(input, player, Instant.now().plus(Duration.ofMinutes(2)));
    }

    /** Выданные коды: пока код действует, /link показывает тот же самый. */
    private final Map<UUID, ru.privatenull.pnauth.verification.VerificationLinkCode> codes = new ConcurrentHashMap<>();
    private volatile ru.privatenull.pnauth.config.settings.LinkSettings linkRules =
        ru.privatenull.pnauth.config.settings.LinkSettings.DEFAULTS;

    /** Где разрешено отвязывать ({@code messengers.yml → link.unlink}). */
    public void unlinkRules(ru.privatenull.pnauth.config.settings.LinkSettings rules) {
        this.linkRules = rules;
    }

    protected ChatBot(
        String id,
        String displayName,
        Limits limits,
        BotTexts texts,
        BotButtons buttons,
        Markup markup,
        AuthApi api,
        AddonStorage chats,
        GamePlayers players,
        AuthMessages messages,
        PnLogger logger,
        Executor executor
    ) {
        this.id = id;
        this.displayName = displayName;
        this.limits = limits;
        this.texts = texts != null ? texts : new BotTexts();
        this.buttons = buttons != null ? buttons : new BotButtons();
        this.markup = markup;
        this.api = api;
        this.verification = api.verification();
        this.chats = chats;
        this.players = players;
        this.messages = messages;
        this.logger = logger;
        this.executor = executor;
    }

    // ---------------------------------------------------------------- что делает наследник

    /** Подключается к мессенджеру, начинает получать сообщения и возвращает имя бота для ссылок. */
    protected abstract CompletableFuture<String> connect();

    /** Останавливает получение сообщений. */
    protected abstract void disconnect();

    /** Отправляет сообщение с кнопками и возвращает его id. */
    protected abstract CompletableFuture<String> send(String chat, String text, List<List<Button>> rows);

    /** Сообщение с картинкой. Мессенджер без картинок присылает обычное. */
    protected CompletableFuture<String> sendBanner(Banner banner, String chat, String text, List<List<Button>> rows) {
        return send(chat, text, rows);
    }

    /** Меняет сообщение вместе с картинкой. */
    protected CompletableFuture<?> editBanner(Banner banner, String chat, String messageId, String text,
                                              List<List<Button>> rows) {
        return edit(chat, messageId, text, rows);
    }

    /** Меняет текст и кнопки уже отправленного сообщения. */
    protected abstract CompletableFuture<?> edit(String chat, String messageId, String text, List<List<Button>> rows);

    /** Ссылка для кнопки «Открыть» в игровой карточке с кодом. */
    public abstract String openUrl(String code);

    /** Умеет ли бот удалить сообщение игрока: только тогда пароль можно прислать прямо в чат. */
    protected boolean canErase() {
        return false;
    }

    /** Удаляет сообщение игрока (в нём пароль). */
    protected void erase(String chat, String messageId) {
    }

    /** Правила паролей сервера: их проходит и пароль, присланный боту. */
    public void passwordRules(ru.privatenull.pnauth.config.settings.PasswordRules rules) {
        this.passwordRules = rules;
    }

    /** Постоянные кнопки под полем ввода (там, где мессенджер это умеет). */
    protected final List<List<String>> keyboard() {
        return List.of(List.of(buttons.home), List.of(buttons.accounts, buttons.help));
    }

    // ---------------------------------------------------------------- запуск

    /** Несколько прокси: куда пересылать нажатия и кто принимает сообщения. */
    public void network(BotNetwork value, java.util.function.BooleanSupplier leads) {
        this.network = value;
        this.leader = leads;
    }

    /** Кому сообщать, что привязка ждёт подтверждения ({@code account}) или больше не ждёт ({@code ""}). */
    public void pendingListener(java.util.function.BiConsumer<UUID, String> listener) {
        this.pendingListener = listener;
    }

    /** Этот прокси сейчас принимает сообщения бота. */
    protected final boolean leads() {
        return leader.getAsBoolean();
    }

    /** Действие, присланное другим прокси: оно касается игрока или запроса отсюда. */
    public void forwarded(String operation, UUID playerId, Map<String, String> values) {
        if ("button".equals(operation)) {
            onButton(values.get("chat"), values.get("message"), values.get("data"));
        } else if ("link".equals(operation)) {
            offerLink(values.get("chat"), values.get("account"), playerId).exceptionally(this::failed);
        }
    }

    /** Кнопка про то, что лежит на другом прокси; {@code true} — отдана ему. */
    private boolean passOn(String chat, String messageId, String data, String action, UUID target) {
        BotNetwork others = network;
        if (others == null) {
            return false;
        }
        java.util.Optional<String> node = switch (action) {
            case "ok", "no" -> sent.containsKey(target) ? java.util.Optional.empty() : others.requestNode(target);
            case "xl" -> pending.containsKey(target) ? java.util.Optional.empty() : others.playerNode(target);
            case "rm" -> places.containsKey(target) ? java.util.Optional.empty() : others.playerNode(target);
            default -> java.util.Optional.empty();
        };
        node.ifPresent(there -> others.forward(there, id, "button", target,
            Map.of("chat", chat, "message", messageId == null ? "" : messageId, "data", data)));
        return node.isPresent();
    }

    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        verification.registerProvider(this);
        connect().whenComplete((name, error) -> {
            String route = ru.privatenull.pnauth.config.settings.HttpSettings.active().describeRoute(id);
            boolean proxied = !"напрямую".equals(route);
            if (error != null) {
                String sourceHint = proxied
                    ? "проверьте messengers.yml → " + id + " и network.yml → proxy (прокси " + route + ")"
                    : "проверьте messengers.yml → " + id;
                logger.error(displayName + "-бот не запустился, " + sourceHint + ": " + cause(error));
                return;
            }
            botName = name == null ? "" : name;
            logger.info(displayName + "-бот " + botName + " запущен" + (proxied ? " (прокси: " + route + ")" : "") + ".");
        });
    }

    @Override
    public void close() {
        if (running.compareAndSet(true, false)) {
            verification.unregisterProvider(id);
            disconnect();
        }
    }

    /** Имя бота; пустое, пока бот не подключился. */
    public String botName() {
        return botName;
    }

    public boolean ready() {
        return running.get() && !botName.isEmpty();
    }

    public boolean running() {
        return running.get();
    }

    /** Подсказка на кнопке «Открыть» в игровой карточке с кодом. */
    public String openHint() {
        return texts.openHint.joined();
    }

    // ---------------------------------------------------------------- входящие сообщения

    /** Личное сообщение боту: код привязки (можно с {@code /start}) или что угодно — тогда меню. */
    protected final void onText(String chat, String account, String text) {
        onText(chat, account, text, null);
    }

    protected final void onText(String chat, String account, String text, String messageId) {
        String said = text == null ? "" : text.trim();
        boolean menu = said.equals(buttons.home) || said.equals(buttons.accounts) || said.equals(buttons.help)
            || said.equals("/menu") || said.equals("/help") || said.equals("/start");
        Awaiting expected = awaiting.remove(chat);
        if (expected != null && !menu && !said.startsWith("/") && expected.expiresAt().isAfter(Instant.now())) {
            switch (expected.input()) {
                case PASSWORD -> {
                    if (messageId != null) {
                        erase(chat, messageId);
                        changePassword(chat, expected.player(), text);
                    }
                }
                case PLAYER -> adminPlayer(chat, null, said);
                case ADMIN_ID -> askRole(chat, said);
            }
            return;
        }
        if (said.equals("/id")) {
            reply(chat, texts.myId.joined(), Map.of("id", chat)).exceptionally(this::failed);
            return;
        }
        if (said.equals("/admin") || said.equals(buttons.admin)) {
            adminButton(chat, null, "menu");
            return;
        }
        if (said.equals(buttons.help) || said.equals("/help")) {
            reply(chat, texts.help.joined(), Map.of()).exceptionally(this::failed);
            return;
        }
        if (said.equals(buttons.accounts)) {
            showList(chat, null);
            return;
        }
        String[] parts = text == null ? new String[0] : text.trim().split("\\s+");
        String code = parts.length == 0 ? "" : parts[parts.length - 1];
        if (parts.length <= 2 && CODE.matcher(code).matches()) {
            useCode(chat, account, code);
        } else {
            showAccounts(chat, null);
        }
    }

    /** Нажатие кнопки под сообщением {@code messageId} в чате {@code chat}. */
    protected final void onButton(String chat, String messageId, String data) {
        int split = data.indexOf(':');
        String action = split < 0 ? data : data.substring(0, split);
        String argument = split < 0 ? "" : data.substring(split + 1);
        awaiting.remove(chat);
        if ("a".equals(action)) {
            adminButton(chat, messageId, argument);
            return;
        }
        if ("l".equals(action)) {
            showList(chat, messageId);
            return;
        }
        if ("h".equals(action)) {
            show(chat, messageId, fill(texts.help.joined(), Map.of()), List.of(List.of(new Button(buttons.back, "l"))));
            return;
        }
        UUID target;
        try {
            target = UUID.fromString(argument);
        } catch (IllegalArgumentException ignored) {
            return;
        }
        if (passOn(chat, messageId, data, action, target)) {
            return;
        }
        if ("rm".equals(action)) {
            remember(chat, messageId, target);
            return;
        }
        if ("xl".equals(action)) {
            cancelLink(chat, messageId, target);
            return;
        }
        if ("ok".equals(action) || "no".equals(action)) {
            Sent entry = sent.get(target);
            if (entry != null && entry.chat.equals(chat) && entry.request.isPending()) {
                if ("ok".equals(action)) {
                    entry.request.approve();
                } else {
                    entry.request.deny("Denied in " + displayName);
                }
            } else {
                // Старая кнопка: запрос уже решён или устарел.
                show(chat, messageId, fill(texts.nothingToConfirm.joined(), Map.of()), List.of());
            }
            return;
        }
        owns(chat, target).thenAccept(owned -> {
            if (!owned) {
                show(chat, messageId, fill(texts.notLinked.joined(), Map.of()), List.of(List.of(new Button(buttons.accounts, "l"))));
                return;
            }
            switch (action) {
                case "m" -> showMenu(chat, messageId, target);
                case "sk" -> {
                    securityAcknowledge.accept(target);
                    show(chat, messageId, fill(texts.securityAcknowledged.joined(), Map.of("player", name(target))), List.of());
                }
                case "c" -> toggleConfirm(chat, messageId, target);
                case "me" -> show(chat, messageId, fill(texts.placeAcknowledged.joined(),
                    Map.of("player", name(target))), List.of());
                case "fz" -> show(chat, messageId, fill(texts.freezeAsk.joined(), Map.of("player", name(target))),
                    List.of(List.of(new Button(buttons.freezeYes, "FZ:" + target), new Button(buttons.back, "m:" + target))));
                case "FZ" -> freeze(chat, messageId, target);
                case "uf" -> {
                    if (protection != null) {
                        protection.unfreeze(target);
                        logger.info(displayName + ": " + chat + " разморозил аккаунт " + name(target));
                        showMenu(chat, messageId, target);
                    }
                }
                case "fp" -> {
                    if (protection != null) {
                        protection.forgetPlaces(target);
                        showMenu(chat, messageId, target);
                    }
                }
                case "k" -> ask(chat, messageId, target, texts.confirmKick.joined(), "K");
                case "r" -> ask(chat, messageId, target, texts.confirmReset.joined(), "R");
                case "w" -> {
                    if (canErase()) {
                        awaiting.put(chat, await(Input.PASSWORD, target));
                        show(Banner.PASSWORD, chat, messageId, fill(texts.askPassword.joined(), Map.of("player", name(target))),
                            List.of(List.of(new Button(buttons.cancel, "m:" + target))));
                    }
                }
                case "K" -> {
                    showMenu(chat, messageId, target);
                    String player = name(target);
                    boolean kicked = players.kick(target, messages.text("link.kicked", Map.of("service", displayName)));
                    reply(chat, kicked ? texts.kicked.joined() : texts.notOnline.joined(), Map.of("player", player));
                }
                case "R" -> {
                    showMenu(chat, messageId, target);
                    resetPassword(chat, target);
                }
                case "u", "U" -> {
                    if (!linkRules.unlinkInBot(id)) {
                        reply(chat, linkRules.unlinkInGame(id) ? texts.unlinkInGame.joined() : texts.unlinkByAdmin.joined(), Map.of());
                    } else if ("U".equals(action)) {
                        unlink(target).thenRun(() -> showAccounts(chat, messageId));
                    } else {
                        show(chat, messageId, fill(texts.unlinkAsk.joined(), Map.of("player", name(target))),
                            List.of(List.of(new Button(buttons.unlinkYes, "U:" + target), new Button(buttons.back, "m:" + target))));
                    }
                }
                default -> {
                }
            }
        }).exceptionally(this::failed);
    }

    // ---------------------------------------------------------------- привязка

    /** Выдаёт код для {@code /link <мессенджер>}; карточку с ним рисует команда. */
    public CompletableFuture<String> issueCode(UUID playerId) {
        ru.privatenull.pnauth.verification.VerificationLinkCode known = codes.get(playerId);
        if (known != null && known.expiresAt().isAfter(Instant.now().plusSeconds(30))) {
            return CompletableFuture.completedFuture(known.code());
        }
        return verification.issueLinkCode(playerId, id, Duration.ofMinutes(codeMinutes())).thenApply(link -> {
            codes.put(playerId, link);
            return link.code();
        });
    }

    /** Сколько ещё действует выданный код, в минутах с округлением вверх. */
    public int codeMinutesLeft(UUID playerId) {
        ru.privatenull.pnauth.verification.VerificationLinkCode known = codes.get(playerId);
        return known == null ? codeMinutes()
            : (int) Math.max(1L, (Duration.between(Instant.now(), known.expiresAt()).toSeconds() + 59) / 60);
    }

    /** Аккаунт мессенджера, ожидающий подтверждения в игре; {@code null} — такого нет. */
    public String pendingAccount(UUID playerId) {
        return hasPending(playerId) ? pending.get(playerId).account() : null;
    }

    public int codeMinutes() {
        return Math.max(1, limits.linkCodeMinutes());
    }

    private void useCode(String chat, String account, String code) {
        verification.consumeLinkCode(code).thenAccept(link -> {
            if (link.isEmpty() || !id.equals(link.get().providerId())) {
                reply(chat, texts.codeUnknown.joined(), Map.of()).exceptionally(this::failed);
                return;
            }
            UUID playerId = link.get().uniqueId();
            codes.remove(playerId);
            BotNetwork others = network;
            java.util.Optional<String> node = others == null ? java.util.Optional.empty() : others.playerNode(playerId);
            if (node.isPresent()) {
                others.forward(node.get(), id, "link", playerId, Map.of("chat", chat, "account", account));
                return;
            }
            offerLink(chat, account, playerId).exceptionally(this::failed);
        }).exceptionally(this::failed);
    }

    private CompletableFuture<?> offerLink(String chat, String account, UUID playerId) {
            codes.remove(playerId);
            String player = name(playerId);
            return chats.entries(chat).thenCompose(linked -> {
                int max = Math.max(1, limits.maxAccountsPerChat());
                if (!linked.containsKey(playerId.toString()) && linked.size() >= max) {
                    // Код уже потрачен: прокси должен выдать новый.
                    pendingListener.accept(playerId, "");
                    return reply(chat, texts.tooMany.joined(), Map.of("max", String.valueOf(max)));
                }
                CompletableFuture<String> notice = new CompletableFuture<>();
                PendingLink waiting = new PendingLink(chat, account,
                    Instant.now().plus(Duration.ofMinutes(codeMinutes())), notice);
                pending.put(playerId, waiting);
                pendingListener.accept(playerId, account);
                messages.play(playerId, "link.confirm", Map.of("service", displayName));
                boolean shown = players.send(playerId, messages.linkCard("link.confirm", playerId, GhastCard.Mood.IDLE,
                    Map.of("account", account, "service", displayName, "id", id), linkRules.figure()));
                if (!shown) {
                    pending.remove(playerId);
                    pendingListener.accept(playerId, "");
                    return reply(chat, texts.playerOffline.joined(), Map.of("player", player));
                }
                return sendBanner(Banner.LINK, chat, fill(texts.confirmInGame.joined(), Map.of("player", player)),
                    List.of(List.of(new Button(buttons.cancelLink, "xl:" + playerId))))
                    .whenComplete((messageId, error) -> notice.complete(messageId));
            });
    }

    /** Ждёт ли игрок подтверждения привязки в игре. */
    public boolean hasPending(UUID playerId) {
        PendingLink link = pending.get(playerId);
        return link != null && link.expiresAt().isAfter(Instant.now());
    }

    /** {@code /link accept}: игрок в игре подтверждает привязку. {@code false}, если подтверждать нечего. */
    public CompletableFuture<Boolean> accept(UUID playerId) {
        PendingLink link = pending.remove(playerId);
        if (link == null || link.expiresAt().isBefore(Instant.now())) {
            return CompletableFuture.completedFuture(false);
        }
        String player = name(playerId);
        // Убираем кнопку «Отменить» под «Почти готово».
        close(link, texts.linkAccepted.joined(), player);
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put(ACCOUNT, link.account());
        meta.put(DefaultVerificationService.CONFIRM_LOGIN, "true");
        return binding(playerId).thenCompose(previous -> {
            CompletableFuture<?> cleanup = previous.isPresent() && !previous.get().target().equals(link.chat())
                ? chats.delete(previous.get().target(), playerId.toString())
                : CompletableFuture.completedFuture(null);
            return cleanup
                .thenCompose(ignored -> verification.bind(playerId, id, link.chat(), meta))
                .thenCompose(ignored -> chats.put(link.chat(), playerId.toString(), player))
                .thenCompose(ignored -> sendBanner(Banner.LINKED, link.chat(),
                    fill(texts.linked.joined(), Map.of("player", player)), List.of()))
                .thenApply(ignored -> {
                    messages.play(playerId, "link.done", Map.of("service", displayName));
                    players.send(playerId, messages.linkCard("link.done", playerId, GhastCard.Mood.SUCCESS,
                        Map.of("account", link.account(), "service", displayName, "id", id), linkRules.figure()));
                    return true;
                });
        });
    }

    /** {@code /link deny}: игрок в игре отклоняет чужую или ошибочную привязку. */
    public boolean deny(UUID playerId) {
        PendingLink link = pending.remove(playerId);
        if (link == null || link.expiresAt().isBefore(Instant.now())) {
            return false;
        }
        close(link, texts.linkRejected.joined(), name(playerId));
        return true;
    }

    /** Кнопка «Отменить» в мессенджере: только тот чат, что прислал код. */
    private void cancelLink(String chat, String messageId, UUID playerId) {
        PendingLink link = pending.get(playerId);
        if (link == null || !link.chat().equals(chat) || !pending.remove(playerId, link)) {
            show(chat, messageId, fill(texts.nothingToConfirm.joined(), Map.of()), List.of());
            return;
        }
        pendingListener.accept(playerId, "");
        show(chat, messageId, fill(texts.linkCancelled.joined(), Map.of("player", name(playerId))), List.of());
        players.send(playerId, messages.text("link.cancelled", Map.of("service", displayName, "id", id)));
    }

    private void close(PendingLink link, String template, String player) {
        link.notice().thenAccept(messageId -> {
            if (messageId != null) {
                show(link.chat(), messageId, fill(template, Map.of("player", player)), List.of());
            }
        });
    }

    /** Отвязывает мессенджер от игрока; {@code false}, если привязки не было. */
    public CompletableFuture<Boolean> unlink(UUID playerId) {
        return binding(playerId).thenCompose(previous -> {
            if (previous.isEmpty()) {
                return CompletableFuture.completedFuture(false);
            }
            String chat = previous.get().target();
            // Без привязки разморозить из бота было бы нечем.
            if (protection != null) {
                protection.unfreeze(playerId);
                protection.forgetPlaces(playerId);
            }
            return verification.unbind(playerId, id)
                .thenCompose(ignored -> chats.delete(chat, playerId.toString()))
                .thenCompose(ignored -> reply(chat, texts.unlinked.joined(), Map.of("player", name(playerId)))
                    .handle((sentMessage, error) -> null))
                .thenApply(ignored -> true);
        });
    }

    public CompletableFuture<Optional<VerificationBinding>> binding(UUID playerId) {
        return verification.bindings(playerId)
            .thenApply(all -> all.stream().filter(binding -> id.equals(binding.providerId())).findFirst());
    }

    // ---------------------------------------------------------------- подтверждение входа

    @Override
    public final String id() {
        return id;
    }

    @Override
    public final String displayName() {
        return displayName;
    }

    @Override
    public Duration defaultTimeout() {
        return Duration.ofSeconds(Math.max(15, limits.loginTimeoutSeconds()));
    }

    @Override
    public String waitingMessage(VerificationBinding binding) {
        // Свой экран ожидания рисует AuthDeadlines: пустая строка отключает второй боссбар.
        return messages.formats().steps().waiting().enabled() ? ""
            : messages.text("link.waiting", Map.of("service", displayName));
    }

    @Override
    public void verify(VerificationRequest request) {
        String chat = request.binding().target();
        Sent entry = new Sent(request, chat);
        sent.put(request.requestId(), entry);
        if (network != null) {
            network.requested(request.requestId(), defaultTimeout().plusSeconds(30));
        }
        String requestId = request.requestId().toString();
        sendBanner(Banner.LOGIN, chat, fill(texts.loginRequest.joined(), Map.of(
                "player", request.username(),
                "ip", request.ip() == null || request.ip().isBlank() ? "—" : request.ip())),
            List.of(List.of(new Button(buttons.approve, "ok:" + requestId), new Button(buttons.deny, "no:" + requestId))))
            .whenComplete((messageId, error) -> {
                if (error != null) {
                    sent.remove(request.requestId());
                    logger.warning(displayName + ": не удалось отправить запрос на вход: " + cause(error));
                    return;
                }
                entry.messageId = messageId;
                if (!request.isPending()) {
                    // Запрос закрылся, пока сообщение отправлялось.
                    onClose(request, VerificationEndReason.TIMEOUT);
                }
            });
    }

    @Override
    public void onClose(VerificationRequest request, VerificationEndReason reason) {
        Sent entry = sent.get(request.requestId());
        if (entry == null || entry.messageId == null) {
            return;
        }
        sent.remove(request.requestId());
        if (network != null) {
            network.finished(request.requestId());
        }
        String text = switch (reason) {
            case APPROVED -> texts.loginApproved.joined();
            case DENIED -> texts.loginDenied.joined();
            default -> texts.loginExpired.joined();
        };
        String result = fill(text, Map.of("player", request.username()));
        List<List<Button>> remember = reason == VerificationEndReason.APPROVED
            ? rememberButtons(request, entry.chat) : List.of();
        (reason == VerificationEndReason.DENIED
            ? editBanner(Banner.DENIED, entry.chat, entry.messageId, result, List.of())
            : edit(entry.chat, entry.messageId, result, remember))
            .exceptionally(error -> null);
    }

    private List<List<Button>> rememberButtons(VerificationRequest request, String chat) {
        AccountProtection guard = protection;
        String ip = request.ip();
        if (guard == null || ip == null || ip.isBlank() || guard.settings().rememberPlace().isZero()
                || guard.settings().rememberButton().isZero()) {
            return List.of();
        }
        places.values().removeIf(place -> place.expiresAt().isBefore(Instant.now()));
        places.put(request.requestId(), new Place(chat, request.uniqueId(), ip, Instant.now().plus(guard.settings().rememberButton())));
        return List.of(List.of(new Button(buttons.remember.replace("{days}", days(guard)), "rm:" + request.requestId())));
    }

    private static String days(AccountProtection guard) {
        return Long.toString(Math.max(1, guard.settings().rememberPlace().toDays()));
    }

    private void remember(String chat, String messageId, UUID requestId) {
        Place place = places.get(requestId);
        AccountProtection guard = protection;
        if (guard == null || place == null || !place.chat().equals(chat) || place.expiresAt().isBefore(Instant.now())) {
            show(chat, messageId, fill(texts.nothingToConfirm.joined(), Map.of()), List.of());
            return;
        }
        places.remove(requestId);
        owns(chat, place.player()).thenAccept(owned -> {
            boolean done = owned && guard.trust(place.player(), place.ip());
            show(chat, messageId, fill((done ? texts.placeRemembered : texts.failed).joined(), Map.of(
                    "player", name(place.player()), "ip", place.ip(), "days", days(guard))),
                done ? List.of(List.of(new Button(buttons.forgetPlaces, "fp:" + place.player()))) : List.of());
        }).exceptionally(this::failed);
    }

    /** Вход с незнакомого IP. */
    public void newPlace(UUID playerId, String ip) {
        binding(playerId).thenAccept(binding -> binding.ifPresent(found -> {
            AccountProtection guard = protection;
            List<Button> row = new ArrayList<>();
            row.add(new Button(buttons.wasMe, "me:" + playerId));
            row.add(guard != null && guard.settings().freeze()
                ? new Button(buttons.notMe, "FZ:" + playerId)
                : canErase() ? new Button(buttons.change, "w:" + playerId) : new Button(buttons.reset, "r:" + playerId));
            sendBanner(Banner.WARNING, found.target(), fill(texts.newPlace.joined(),
                    Map.of("player", name(playerId), "ip", ip)), List.of(row))
                .exceptionally(error -> {
                    logger.warning(displayName + ": не удалось сообщить о входе с нового места: " + cause(error));
                    return null;
                });
        })).exceptionally(this::failed);
    }

    private void freeze(String chat, String messageId, UUID playerId) {
        AccountProtection guard = protection;
        if (guard == null || !guard.settings().freeze()) {
            return;
        }
        guard.freeze(playerId);
        // Ждущий подтверждения вход тоже отклоняется.
        sent.values().stream().filter(entry -> entry.request.uniqueId().equals(playerId) && entry.request.isPending())
            .toList().forEach(entry -> entry.request.deny("Denied in " + displayName));
        players.kick(playerId, messages.text("kick.frozen", Map.of("service", displayName)));
        logger.info(displayName + ": " + chat + " заморозил аккаунт " + name(playerId));
        List<Button> row = new ArrayList<>();
        row.add(new Button(buttons.unfreeze, "uf:" + playerId));
        row.add(canErase() ? new Button(buttons.change, "w:" + playerId) : new Button(buttons.reset, "r:" + playerId));
        show(chat, messageId, fill(texts.frozen.joined(), Map.of("player", name(playerId))), List.of(row));
    }

    // ---------------------------------------------------------------- оповещения

    private volatile java.util.function.Consumer<UUID> securityAcknowledge = id -> {
    };

    /** Что сделать по кнопке «Это был я» под предупреждением о подборе пароля. */
    public void securityAcknowledge(java.util.function.Consumer<UUID> action) {
        this.securityAcknowledge = action;
    }

    /** Кто-то подбирает пароль: пишем в привязанный чат этого мессенджера. */
    public void securityAlert(UUID playerId, String ip, int count) {
        binding(playerId).thenAccept(binding -> binding.ifPresent(found -> {
            String player = playerId.toString();
            sendBanner(Banner.WARNING, found.target(), fill(texts.securityAlert.joined(), Map.of(
                    "player", name(playerId), "ip", ip, "count", Integer.toString(count))),
                List.of(List.of(new Button(buttons.wasMe, "sk:" + player),
                    canErase() ? new Button(buttons.change, "w:" + player) : new Button(buttons.reset, "r:" + player))))
                .exceptionally(error -> {
                    logger.warning(displayName + ": не удалось предупредить о подборе пароля: " + cause(error));
                    return null;
                });
        })).exceptionally(this::failed);
    }

    // ---------------------------------------------------------------- меню

    /** Список привязанных аккаунтов; если аккаунт один, сразу его меню. */
    private void showAccounts(String chat, String messageId) {
        accounts(chat, messageId, true);
    }

    /** Список аккаунтов, даже если он один. */
    private void showList(String chat, String messageId) {
        accounts(chat, messageId, false);
    }

    private void accounts(String chat, String messageId, boolean openSingle) {
        chats.entries(chat).thenAccept(linked -> {
            if (linked.isEmpty()) {
                admins.role(chat).thenAccept(role -> show(Banner.WELCOME, chat, messageId, fill(texts.welcome.joined(), Map.of()),
                    role.atLeast(BotAdmins.Role.ADMIN) ? List.of(List.of(new Button(buttons.admin, "a:menu"))) : List.of()))
                    .exceptionally(this::failed);
                return;
            }
            if (linked.size() == 1 && openSingle) {
                showMenu(chat, messageId, UUID.fromString(linked.keySet().iterator().next()));
                return;
            }
            List<List<Button>> rows = new ArrayList<>();
            List<Button> row = new ArrayList<>();
            for (Map.Entry<String, String> entry : linked.entrySet()) {
                row.add(new Button(entry.getValue(), "m:" + entry.getKey()));
                if (row.size() == 2) {
                    rows.add(row);
                    row = new ArrayList<>();
                }
            }
            if (!row.isEmpty()) {
                rows.add(row);
            }
            show(chat, messageId, fill(texts.select.joined(), Map.of()), rows);
        }).exceptionally(this::failed);
    }

    private void showMenu(String chat, String messageId, UUID playerId) {
        binding(playerId).thenAccept(binding -> {
            boolean confirm = binding.map(b -> !"false".equals(b.metadata().get(DefaultVerificationService.CONFIRM_LOGIN)))
                .orElse(false);
            Optional<AuthUser> user = user(playerId);
            Instant last = user.map(AuthUser::lastLoginAt).orElse(null);
            String ip = user.map(AuthUser::lastIp).filter(value -> !value.isBlank()).orElse("—");
            Map<String, String> values = Map.of(
                "player", name(playerId),
                "online", players.online(playerId) ? texts.online.joined() : texts.offline.joined(),
                "last_login", last != null ? messages.formats().date(last) : texts.never.joined(),
                "ip", ip,
                "confirm", confirm ? texts.enabled.joined() : texts.disabled.joined());
            AccountProtection guard = protection;
            boolean frozen = guard != null && guard.frozen(playerId);
            int remembered = guard == null ? 0 : guard.places(playerId).size();
            String mark = frozen ? fill(texts.frozenMark.joined(), Map.of()) : "";
            String text = fill(texts.menu.joined(), values) + (frozen ? "\n\n" + mark : "");
            String html = fill(texts.menuCard.joined(), values) + (frozen ? "<p>" + mark + "</p>" : "");
            String player = playerId.toString();
            List<List<Button>> rows = new ArrayList<>();
            rows.add(List.of(new Button(buttons.refresh, "m:" + player),
                new Button(confirm ? buttons.confirmOn : buttons.confirmOff, "c:" + player)));
            if (canErase()) {
                rows.add(List.of(new Button(buttons.change, "w:" + player), new Button(buttons.reset, "r:" + player)));
                rows.add(List.of(new Button(buttons.kick, "k:" + player), new Button(buttons.help, "h")));
            } else {
                rows.add(List.of(new Button(buttons.kick, "k:" + player), new Button(buttons.reset, "r:" + player)));
            }
            if (frozen) {
                rows.add(0, List.of(new Button(buttons.unfreeze, "uf:" + player)));
            }
            rows.addAll(protectionRows(guard, frozen, remembered, player));
            rows.add(linkRules.unlinkInBot(id)
                ? List.of(new Button(buttons.unlink, "u:" + player), new Button(buttons.accounts, "l"))
                : List.of(new Button(buttons.accounts, "l")));
            if (!appUrl().isBlank()) {
                rows.add(List.of(new Button(buttons.app, "app:")));
            }
            admins.role(chat).thenAccept(role -> {
                if (role.atLeast(BotAdmins.Role.ADMIN)) {
                    rows.add(List.of(new Button(buttons.admin, "a:menu")));
                }
                if (messageId != null) {
                    showCard(Banner.ACCOUNT, chat, messageId, html, text, rows);
                    return;
                }
                if (frozen) {
                    // Виджет не знает про заморозку: показываем меню с кнопкой «Разморозить».
                    showCard(Banner.ACCOUNT, chat, null, html, text, rows);
                    return;
                }
                // Новое меню: сначала пробуем карточку-виджет, под ней — пароль, обычное меню и админка.
                List<List<Button>> under = new ArrayList<>();
                under.add(canErase()
                    ? List.of(new Button(buttons.change, "w:" + player), new Button(buttons.accounts, "l"))
                    : List.of(new Button(buttons.accounts, "l")));
                under.addAll(protectionRows(guard, frozen, remembered, player));
                if (role.atLeast(BotAdmins.Role.ADMIN)) {
                    under.add(List.of(new Button(buttons.admin, "a:menu")));
                }
                card(chat, playerId)
                    .thenCompose(state -> state.isEmpty()
                        ? CompletableFuture.completedFuture(false) : sendCard(chat, state, under))
                    .exceptionally(error -> {
                        logger.warning(displayName + ": карточка-виджет не отправилась: " + cause(error));
                        return false;
                    })
                    .thenAccept(sentCard -> {
                        if (!sentCard) {
                            showCard(Banner.ACCOUNT, chat, null, html, text, rows);
                        }
                    });
            }).exceptionally(this::failed);
        }).exceptionally(this::failed);
    }

    private List<List<Button>> protectionRows(AccountProtection guard, boolean frozen, int remembered, String player) {
        List<List<Button>> rows = new ArrayList<>();
        if (!frozen && guard != null && guard.settings().freeze()) {
            rows.add(List.of(new Button(buttons.freeze, "fz:" + player)));
        }
        if (remembered > 0) {
            rows.add(List.of(new Button(buttons.forgetPlaces + " (" + remembered + ")", "fp:" + player)));
        }
        return rows;
    }

    private void toggleConfirm(String chat, String messageId, UUID playerId) {
        binding(playerId).thenCompose(binding -> {
            if (binding.isEmpty()) {
                return CompletableFuture.completedFuture(null);
            }
            Map<String, String> meta = new LinkedHashMap<>(binding.get().metadata());
            boolean confirm = !"false".equals(meta.get(DefaultVerificationService.CONFIRM_LOGIN));
            meta.put(DefaultVerificationService.CONFIRM_LOGIN, Boolean.toString(!confirm));
            return verification.bind(playerId, id, binding.get().target(), meta);
        }).thenRun(() -> showMenu(chat, messageId, playerId)).exceptionally(this::failed);
    }

    private void resetPassword(String chat, UUID playerId) {
        String player = name(playerId);
        String password = randomPassword();
        api.adminChangePassword(player, password).thenAccept(result -> {
            if (result == AuthResult.SUCCESS) {
                sendBanner(Banner.PASSWORD, chat, fill(texts.passwordReset.joined(),
                    Map.of("player", player, "password", password)), List.of()).exceptionally(this::failed);
            } else {
                reply(chat, texts.failed.joined(), Map.of());
            }
        }).exceptionally(this::failed);
    }

    private void ask(String chat, String messageId, UUID playerId, String question, String action) {
        show(chat, messageId, fill(question, Map.of("player", name(playerId))),
            List.of(List.of(new Button(buttons.yes, action + ":" + playerId), new Button(buttons.back, "m:" + playerId))));
    }

    private void changePassword(String chat, UUID playerId, String password) {
        String player = name(playerId);
        owns(chat, playerId).thenCompose(owned -> {
            if (!owned) {
                return reply(chat, texts.notLinked.joined(), Map.of());
            }
            return newPassword(player, password).thenCompose(refusal -> {
                if (refusal == null) {
                    return sendBanner(Banner.PASSWORD, chat,
                        fill(texts.passwordChanged.joined(), Map.of("player", player)), List.of());
                }
                if (!refusal.equals(texts.failed.joined())) {
                    awaiting.put(chat, await(Input.PASSWORD, playerId));
                }
                return reply(chat, refusal, Map.of());
            });
        }).exceptionally(this::failed);
    }

    /** Ставит новый пароль по правилам сервера; {@code null} — получилось, иначе текст отказа. */
    private CompletableFuture<String> newPassword(String player, String password) {
        return CompletableFuture
            .supplyAsync(() -> ru.privatenull.pnauth.security.password.PasswordPolicy.check(passwordRules, player, password), executor)
            .thenCompose(refusal -> refusal != null
                ? CompletableFuture.completedFuture(refusal)
                : api.adminChangePassword(player, password))
            .thenApply(result -> {
                if (result == AuthResult.SUCCESS) {
                    return null;
                }
                String reason = switch (result) {
                    case INVALID_PASSWORD_FORMAT -> texts.badLength.joined();
                    case PASSWORD_TOO_COMMON -> texts.badCommon.joined();
                    case PASSWORD_LEAKED -> texts.badLeaked.joined();
                    case PASSWORD_CONTAINS_USERNAME, PASSWORD_ONLY_DIGITS, PASSWORD_NEEDS_DIGITS,
                         PASSWORD_NEEDS_LETTERS -> texts.badContent.joined();
                    default -> null;
                };
                return reason == null ? texts.failed.joined() : texts.passwordRejected.joined().replace("{reason}", reason);
            });
    }

    private String randomPassword() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            password.append(PASSWORD_ALPHABET.charAt(random.nextInt(PASSWORD_ALPHABET.length())));
        }
        return password.toString();
    }

    /** Аккаунт привязан именно к этому чату; устаревшую запись индекса заодно убирает. */
    private CompletableFuture<Boolean> owns(String chat, UUID playerId) {
        return chats.get(chat, playerId.toString()).thenCompose(entry -> {
            if (entry.isEmpty()) {
                return CompletableFuture.completedFuture(false);
            }
            return binding(playerId).thenCompose(binding -> {
                if (binding.isPresent() && binding.get().target().equals(chat)) {
                    return CompletableFuture.completedFuture(true);
                }
                return chats.delete(chat, playerId.toString()).thenApply(ignored -> false);
            });
        });
    }

    // ---------------------------------------------------------------- админ-панель

    private String roleName(BotAdmins.Role role) {
        return switch (role) {
            case OWNER -> texts.roleOwner.joined();
            case SUPER -> texts.roleSuper.joined();
            default -> texts.roleAdmin.joined();
        };
    }

    /** Кнопки {@code a:...}: роль проверяется заново на каждое нажатие. */
    private void adminButton(String chat, String messageId, String data) {
        String[] parts = data.split(":");
        admins.role(chat).thenAccept(role -> {
            if (!role.atLeast(BotAdmins.Role.ADMIN)) {
                reply(chat, texts.adminDenied.joined(), Map.of()).exceptionally(this::failed);
                return;
            }
            Button back = new Button(buttons.back, "a:menu");
            switch (parts[0]) {
                case "menu" -> {
                    List<List<Button>> rows = new ArrayList<>();
                    rows.add(List.of(new Button(buttons.find, "a:find")));
                    if (role.atLeast(BotAdmins.Role.SUPER)) {
                        rows.add(List.of(new Button(buttons.admins, "a:list")));
                    }
                    rows.add(List.of(new Button(buttons.accounts, "l")));
                    show(Banner.ADMIN, chat, messageId, fill(texts.adminMenu.joined(), Map.of("role", roleName(role))), rows);
                }
                case "find" -> {
                    awaiting.put(chat, await(Input.PLAYER, null));
                    show(chat, messageId, fill(texts.adminAskPlayer.joined(), Map.of()), List.of(List.of(back)));
                }
                case "p" -> adminPlayer(chat, messageId, name(UUID.fromString(parts[1])));
                case "kick", "reset", "unlink" -> show(chat, messageId, fill(
                        ("kick".equals(parts[0]) ? texts.confirmKick : "reset".equals(parts[0]) ? texts.confirmReset
                            : texts.unlinkAsk).joined(), Map.of("player", name(UUID.fromString(parts[1])))),
                    List.of(List.of(new Button(buttons.yes, "a:do" + parts[0] + ":" + parts[1]),
                        new Button(buttons.back, "a:p:" + parts[1]))));
                case "dokick", "doreset", "dounlink" -> adminDo(chat, parts[0].substring(2), UUID.fromString(parts[1]))
                    .thenCompose(result -> reply(chat, result.message(), Map.of()))
                    .exceptionally(this::failed);
                case "list" -> adminList(chat, messageId, role);
                case "add" -> {
                    if (role.atLeast(BotAdmins.Role.SUPER)) {
                        awaiting.put(chat, await(Input.ADMIN_ID, null));
                        show(chat, messageId, fill(texts.adminAskId.joined(), Map.of()), List.of(List.of(back)));
                    }
                }
                case "set" -> admins.set(chat, parts[2], BotAdmins.Role.of(parts[1])).thenCompose(done -> {
                    if (done) {
                        logger.info(displayName + ": " + chat + " выдал " + parts[2] + " роль " + parts[1]);
                    }
                    return reply(chat, done ? texts.adminDone.joined() : texts.adminDenied.joined(), Map.of());
                }).thenRun(() -> adminList(chat, null, role)).exceptionally(this::failed);
                default -> {
                }
            }
        }).exceptionally(this::failed);
    }

    private void adminPlayer(String chat, String messageId, String wanted) {
        admins.role(chat).thenCompose(role -> {
            if (!role.atLeast(BotAdmins.Role.ADMIN)) {
                return reply(chat, texts.adminDenied.joined(), Map.of());
            }
            return CompletableFuture.supplyAsync(() -> lookup.apply(wanted), executor).thenAccept(found -> {
                if (found.isEmpty()) {
                    show(chat, messageId, fill(texts.adminNoPlayer.joined(), Map.of("player", wanted)),
                        List.of(List.of(new Button(buttons.find, "a:find"), new Button(buttons.back, "a:menu"))));
                    return;
                }
                UUID id = found.get();
                Map<String, String> info = info(id);
                Map<String, String> values = Map.of(
                    "player", info.get("name"),
                    "online", players.online(id) ? texts.online.joined() : texts.offline.joined(),
                    "last_login", info.get("lastLogin"),
                    "ip", info.get("ip"));
                String text = fill(texts.adminPlayer.joined(), values);
                List<List<Button>> rows = new ArrayList<>();
                rows.add(List.of(new Button(buttons.kick, "a:kick:" + id), new Button(buttons.refresh, "a:p:" + id)));
                if (role.atLeast(BotAdmins.Role.SUPER)) {
                    rows.add(List.of(new Button(buttons.reset, "a:reset:" + id), new Button(buttons.unlink, "a:unlink:" + id)));
                }
                rows.add(List.of(new Button(buttons.find, "a:find"), new Button(buttons.back, "a:menu")));
                showCard(null, chat, messageId, fill(texts.adminPlayerCard.joined(), values), text, rows);
            }).thenApply(done -> "");
        }).exceptionally(this::failed);
    }

    /** Итог действия админа: готовый текст и, для сброса, новый пароль. */
    private record Outcome(String message, String password) {
    }

    private CompletableFuture<Outcome> adminDo(String chat, String what, UUID target) {
        return admins.role(chat).thenCompose(role -> {
            boolean allowed = "kick".equals(what) ? role.atLeast(BotAdmins.Role.ADMIN) : role.atLeast(BotAdmins.Role.SUPER);
            if (!allowed) {
                return CompletableFuture.completedFuture(new Outcome(fill(texts.adminDenied.joined(), Map.of()), null));
            }
            String player = name(target);
            logger.info(displayName + ": админ " + chat + " — " + what + " " + player);
            return switch (what) {
                case "kick" -> {
                    boolean kicked = players.kick(target, messages.text("link.kicked", Map.of("service", displayName)));
                    yield CompletableFuture.completedFuture(new Outcome(
                        fill((kicked ? texts.kicked : texts.notOnline).joined(), Map.of("player", player)), null));
                }
                case "reset" -> {
                    String password = randomPassword();
                    yield api.adminChangePassword(player, password).thenApply(result -> result == AuthResult.SUCCESS
                        ? new Outcome(fill(texts.passwordReset.joined(), Map.of("player", player, "password", password)), password)
                        : new Outcome(fill(texts.failed.joined(), Map.of()), null));
                }
                default -> unlink(target).thenApply(removed -> new Outcome(fill(
                    (removed ? texts.unlinked : texts.adminNothingLinked).joined(), Map.of("player", player)), null));
            };
        });
    }

    private void adminList(String chat, String messageId, BotAdmins.Role role) {
        if (!role.atLeast(BotAdmins.Role.SUPER)) {
            return;
        }
        admins.list().thenAccept(entries -> {
            StringBuilder list = new StringBuilder();
            List<List<Button>> rows = new ArrayList<>();
            for (BotAdmins.Entry entry : entries) {
                list.append(list.length() == 0 ? "" : "\n").append(entry.id()).append(" — ")
                    .append(roleName(entry.role())).append(entry.fixed() ? " 🔒" : "");
                if (!entry.fixed() && role.manages(entry.role())) {
                    rows.add(List.of(new Button("✖ " + entry.id(), "a:set:NONE:" + entry.id())));
                }
            }
            rows.add(List.of(new Button(buttons.addAdmin, "a:add"), new Button(buttons.back, "a:menu")));
            show(chat, messageId, fill(texts.adminList.joined(), Map.of("list", list.toString())), rows);
        }).exceptionally(this::failed);
    }

    private void askRole(String chat, String id) {
        if (!id.matches("-?\\d{3,20}")) {
            awaiting.put(chat, await(Input.ADMIN_ID, null));
            reply(chat, texts.adminAskId.joined(), Map.of()).exceptionally(this::failed);
            return;
        }
        admins.role(chat).thenAccept(role -> {
            List<Button> choices = new ArrayList<>();
            for (BotAdmins.Role option : BotAdmins.Role.values()) {
                if (role.manages(option)) {
                    choices.add(new Button(roleName(option), "a:set:" + option.name() + ":" + id));
                }
            }
            show(chat, null, fill(texts.adminAskRole.joined(), Map.of("id", id)),
                choices.isEmpty() ? List.of() : List.of(choices, List.of(new Button(buttons.back, "a:menu"))));
        }).exceptionally(this::failed);
    }

    // ---------------------------------------------------------------- мини-приложение

    private Map<String, String> info(UUID playerId) {
        Optional<AuthUser> user = user(playerId);
        Instant last = user.map(AuthUser::lastLoginAt).orElse(null);
        return Map.of(
            "name", name(playerId),
            "lastLogin", last != null ? messages.formats().date(last) : texts.never.joined(),
            "ip", user.map(AuthUser::lastIp).filter(value -> !value.isBlank()).orElse("—"));
    }

    private CompletableFuture<Map<String, Object>> account(UUID playerId) {
        return binding(playerId).thenApply(binding -> {
            Map<String, Object> result = new LinkedHashMap<>(info(playerId));
            result.put("id", playerId.toString());
            result.put("online", players.online(playerId));
            result.put("confirm", binding.map(b -> !"false".equals(b.metadata().get(DefaultVerificationService.CONFIRM_LOGIN)))
                .orElse(false));
            return result;
        });
    }

    /** Текст без разметки бота: для всплывающих окон приложения. */
    private static Map<String, Object> note(String text) {
        return Map.of("message", text.replaceAll("<[^>]+>", ""));
    }

    /**
     * Всё, что умеет мини-приложение. {@code chat} — проверенный по подписи пользователь; чужой аккаунт и чужие
     * права здесь проверяются так же, как у кнопок.
     */
    public CompletableFuture<Map<String, Object>> app(String chat, Map<String, String> args) {
        String action = args.getOrDefault("action", "");
        switch (action) {
            case "state" -> {
                return appState(chat);
            }
            case "find" -> {
                return admins.role(chat).thenCompose(role -> {
                    if (!role.atLeast(BotAdmins.Role.ADMIN)) {
                        return CompletableFuture.completedFuture(note(texts.adminDenied.joined()));
                    }
                    Optional<UUID> found = lookup.apply(args.getOrDefault("name", "").trim());
                    return found.isEmpty() ? CompletableFuture.completedFuture(Map.<String, Object>of())
                        : account(found.get()).thenApply(value -> Map.<String, Object>of("account", value));
                });
            }
            case "adminAdd", "adminRemove" -> {
                BotAdmins.Role wanted = "adminAdd".equals(action) ? BotAdmins.Role.of(args.getOrDefault("role", ""))
                    : BotAdmins.Role.NONE;
                String id = args.getOrDefault("id", "").trim();
                if (!id.matches("-?\\d{3,20}") || "adminAdd".equals(action) && wanted == BotAdmins.Role.NONE) {
                    return CompletableFuture.completedFuture(note(texts.failed.joined()));
                }
                return admins.set(chat, id, wanted).thenApply(done -> note((done ? texts.adminDone : texts.adminDenied).joined()));
            }
            default -> {
            }
        }
        UUID target;
        try {
            target = UUID.fromString(args.getOrDefault("player", ""));
        } catch (IllegalArgumentException invalid) {
            return CompletableFuture.completedFuture(note(texts.failed.joined()));
        }
        if (action.startsWith("admin")) {
            return adminDo(chat, action.substring(5).toLowerCase(java.util.Locale.ROOT), target).thenApply(outcome -> {
                Map<String, Object> result = new LinkedHashMap<>(note(outcome.message()));
                if (outcome.password() != null) {
                    result.put("password", outcome.password());
                }
                return result;
            });
        }
        return owns(chat, target).thenCompose(owned -> {
            if (!owned) {
                return CompletableFuture.completedFuture(note(fill(texts.notLinked.joined(), Map.of())));
            }
            String player = name(target);
            switch (action) {
                case "kick" -> {
                    boolean kicked = players.kick(target, messages.text("link.kicked", Map.of("service", displayName)));
                    return CompletableFuture.completedFuture(
                        note(fill((kicked ? texts.kicked : texts.notOnline).joined(), Map.of("player", player))));
                }
                case "confirm" -> {
                    return binding(target).thenCompose(binding -> {
                        Map<String, String> meta = new LinkedHashMap<>(binding.orElseThrow().metadata());
                        boolean on = !"false".equals(meta.get(DefaultVerificationService.CONFIRM_LOGIN));
                        meta.put(DefaultVerificationService.CONFIRM_LOGIN, Boolean.toString(!on));
                        return verification.bind(target, id, binding.orElseThrow().target(), meta);
                    }).thenApply(done -> Map.<String, Object>of());
                }
                case "reset" -> {
                    String password = randomPassword();
                    return api.adminChangePassword(player, password).thenApply(result -> result == AuthResult.SUCCESS
                        ? Map.<String, Object>of("password", password) : note(texts.failed.joined()));
                }
                case "password" -> {
                    String password = args.getOrDefault("password", "");
                    return newPassword(player, password).thenApply(refusal -> note(fill(
                        refusal == null ? texts.passwordChanged.joined() : refusal, Map.of("player", player))));
                }
                case "unlink" -> {
                    if (!linkRules.unlinkInBot(id)) {
                        return CompletableFuture.completedFuture(note(texts.unlinkByAdmin.joined()));
                    }
                    return unlink(target).thenApply(done -> note(fill(texts.unlinked.joined(), Map.of("player", player))));
                }
                default -> {
                    return CompletableFuture.completedFuture(note(texts.failed.joined()));
                }
            }
        });
    }

    private CompletableFuture<Map<String, Object>> appState(String chat) {
        return chats.entries(chat).thenCompose(linked -> {
            List<CompletableFuture<Map<String, Object>>> accounts = new ArrayList<>();
            for (String key : linked.keySet()) {
                UUID playerId = UUID.fromString(key);
                accounts.add(owns(chat, playerId).thenCompose(owned -> owned
                    ? account(playerId) : CompletableFuture.completedFuture(null)));
            }
            return CompletableFuture.allOf(accounts.toArray(new CompletableFuture<?>[0]))
                .thenCompose(done -> admins.role(chat))
                .thenCompose(role -> {
                    Map<String, Object> state = new LinkedHashMap<>();
                    state.put("accounts", accounts.stream().map(CompletableFuture::join)
                        .filter(java.util.Objects::nonNull).toList());
                    state.put("role", role.name());
                    state.put("canUnlink", linkRules.unlinkInBot(id));
                    if (!role.atLeast(BotAdmins.Role.SUPER)) {
                        return CompletableFuture.completedFuture(state);
                    }
                    state.put("grantable", java.util.Arrays.stream(BotAdmins.Role.values())
                        .filter(role::manages).map(Enum::name).toList());
                    return admins.list().thenApply(entries -> {
                        state.put("admins", entries.stream().map(entry -> Map.of(
                            "id", entry.id(), "role", entry.role().name(), "fixed", entry.fixed(),
                            "removable", !entry.fixed() && role.manages(entry.role()))).toList());
                        return state;
                    });
                });
        });
    }

    // ---------------------------------------------------------------- мелочи

    /** Меняет сообщение с кнопкой, а если это не вышло — присылает новое. */
    private void show(String chat, String messageId, String text, List<List<Button>> rows) {
        show(null, chat, messageId, text, rows);
    }

    private void show(Banner banner, String chat, String messageId, String text, List<List<Button>> rows) {
        CompletableFuture<?> result = messageId != null
            ? banner != null ? editBanner(banner, chat, messageId, text, rows) : edit(chat, messageId, text, rows)
            : banner != null ? sendBanner(banner, chat, text, rows) : send(chat, text, rows);
        result.exceptionally(error -> {
            if (messageId != null && !cause(error).contains("not modified")) {
                (banner != null ? sendBanner(banner, chat, text, rows) : send(chat, text, rows))
                    .exceptionally(this::failed);
            } else if (messageId == null) {
                failed(error);
            }
            return null;
        });
    }

    private CompletableFuture<String> reply(String chat, String template, Map<String, String> values) {
        return send(chat, fill(template, values), List.of());
    }

    private String name(UUID playerId) {
        return user(playerId).map(AuthUser::username).orElse(playerId.toString());
    }

    private String fill(String template, Map<String, String> values) {
        String result = template
            .replace("{service}", displayName)
            .replace("{command}", "/link " + id);
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", markup.escape(entry.getValue() == null ? "" : entry.getValue()));
        }
        return result;
    }

    protected <T> T failed(Throwable error) {
        logger.warning(displayName + ": " + cause(error));
        return null;
    }

    protected static String cause(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root != root.getCause()) {
            root = root.getCause();
        }
        return root.getMessage() != null ? root.getMessage() : root.getClass().getSimpleName();
    }
}
