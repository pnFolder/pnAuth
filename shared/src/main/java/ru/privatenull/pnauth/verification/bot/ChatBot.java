package ru.privatenull.pnauth.verification.bot;

import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.event.BotInputEvent;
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
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import ru.privatenull.pnauth.config.settings.HttpSettings;
import ru.privatenull.pnauth.config.files.SecurityFile;
import ru.privatenull.pnauth.security.password.PasswordPolicy;
import ru.privatenull.pnauth.verification.VerificationLinkCode;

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
    final String displayName;
    private final Limits limits;
    final BotTexts texts;
    final BotButtons buttons;
    private final Markup markup;
    final AuthApi api;
    final VerificationService verification;
    final AddonStorage chats;
    final GamePlayers players;
    final AuthMessages messages;
    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, PendingLink> pending = new ConcurrentHashMap<>();
    private volatile BotNetwork network;
    private volatile BiConsumer<UUID, String> pendingListener = (player, account) -> {
    };
    private volatile BooleanSupplier leader = () -> true;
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
    private final BotFlood flood = new BotFlood();
    private final BotAdminPanel adminPanel = new BotAdminPanel(this);
    private final BotMiniApp miniApp = new BotMiniApp(this, adminPanel);
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile String botName = "";
    private volatile SecurityFile.Password passwordRules;
    /** Чаты, от которых ждём новый пароль следующим сообщением. */
    final Map<String, Awaiting> awaiting = new ConcurrentHashMap<>();

    record Awaiting(Input input, UUID player, Instant expiresAt) {
    }

    enum Input {
        PASSWORD, PLAYER, ADMIN_ID
    }

    volatile BotAdmins admins = new BotAdmins(BotAdmins.Config.NONE, null);
    volatile Function<String, Optional<UUID>> lookup = name -> Optional.empty();

    /** Администраторы бота и поиск игрока по нику (для админ-панели). */
    public void admins(BotAdmins admins, Function<String, Optional<UUID>> lookup) {
        this.admins = admins;
        this.lookup = lookup;
    }

    public BotAdmins admins() {
        return admins;
    }

    /** Сбой защиты: сообщение всем администраторам бота. */
    public void adminAlert(String kind, String detail) {
        BotAdminAlert.send(this, kind, detail);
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

    void showCard(Banner banner, String chat, String messageId, String html, String text,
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
                state.put("unlink", Config.MESSENGERS.LINK.unlinkInBot(id));
                state.put("en", !messages.formats().russian());
                return state;
            }));
    }

    private volatile Function<UUID, Optional<AuthUser>> records = id -> Optional.empty();

    /** Где взять аккаунт игрока, которого сейчас нет в игре: {@code AuthApi.user} знает только вошедших. */
    public void records(Function<UUID, Optional<AuthUser>> records) {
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

    Awaiting await(Input input, UUID player) {
        return new Awaiting(input, player, Instant.now().plus(Duration.ofMinutes(2)));
    }

    /** Выданные коды: пока код действует, /link показывает тот же самый. */
    private final Map<UUID, VerificationLinkCode> codes = new ConcurrentHashMap<>();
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
    public void passwordRules(SecurityFile.Password rules) {
        this.passwordRules = rules;
    }

    /** Постоянные кнопки под полем ввода (там, где мессенджер это умеет). */
    protected final List<List<String>> keyboard() {
        return List.of(List.of(buttons.home), List.of(buttons.accounts, buttons.help));
    }

    // ---------------------------------------------------------------- запуск

    /** Несколько прокси: куда пересылать нажатия и кто принимает сообщения. */
    public void network(BotNetwork value, BooleanSupplier leads) {
        this.network = value;
        this.leader = leads;
    }

    /** Кому сообщать, что привязка ждёт подтверждения ({@code account}) или больше не ждёт ({@code ""}). */
    public void pendingListener(BiConsumer<UUID, String> listener) {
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
        Optional<String> node = switch (action) {
            case "ok", "no" -> sent.containsKey(target) ? Optional.empty() : others.requestNode(target);
            case "xl" -> pending.containsKey(target) ? Optional.empty() : others.playerNode(target);
            case "rm" -> places.containsKey(target) ? Optional.empty() : others.playerNode(target);
            default -> Optional.empty();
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
            String route = HttpSettings.active().describeRoute(id);
            boolean proxied = !"напрямую".equals(route);
            if (error != null) {
                String sourceHint = proxied
                    ? "проверьте messengers/common.yml → " + id + " и config.yml → network.proxy (прокси " + route + ")"
                    : "проверьте messengers/common.yml → " + id;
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
        if (!flood.accepts(this, BotInputEvent.Kind.MESSAGE, chat, text)) {
            return;
        }
        String said = text == null ? "" : text.trim();
        boolean menu = said.equals(buttons.home) || said.equals(buttons.accounts) || said.equals(buttons.help)
            || said.equals("/menu") || said.equals("/help") || said.equals("/start") || BotRules.menuWord(id, said);
        Awaiting expected = awaiting.remove(chat);
        if (expected != null && !menu && !said.startsWith("/") && expected.expiresAt().isAfter(Instant.now())) {
            switch (expected.input()) {
                case PASSWORD -> {
                    if (messageId != null) {
                        erase(chat, messageId);
                        changePassword(chat, expected.player(), text);
                    }
                }
                case PLAYER -> adminPanel.player(chat, null, said);
                case ADMIN_ID -> adminPanel.askRole(chat, said);
            }
            return;
        }
        if (said.equals("/id")) {
            reply(chat, texts.myId.joined(), Map.of("id", chat)).exceptionally(this::failed);
            return;
        }
        if (said.equals("/admin") || said.equals(buttons.admin)) {
            adminPanel.button(chat, null, "menu");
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
            BotRules.gate(this, chat, () -> useCode(chat, account, code));
        } else {
            showAccounts(chat, null);
        }
    }

    @Override
    public CompletableFuture<Boolean> sendMessage(String chat, String text) {
        return send(chat, text, List.of()).thenApply(sentId -> true).exceptionally(error -> false);
    }

    /** Нажатие кнопки под сообщением {@code messageId} в чате {@code chat}. */
    protected final void onButton(String chat, String messageId, String data) {
        if (!flood.accepts(this, BotInputEvent.Kind.BUTTON, chat, data)) {
            return;
        }
        int split = data.indexOf(':');
        String action = split < 0 ? data : data.substring(0, split);
        String argument = split < 0 ? "" : data.substring(split + 1);
        awaiting.remove(chat);
        if ("a".equals(action)) {
            adminPanel.button(chat, messageId, argument);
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
                    boolean kicked = players.kick(target, Config.TEXTS.MESSENGERS.LINK.KICKED.text(Map.of("service", displayName)));
                    reply(chat, kicked ? texts.kicked.joined() : texts.notOnline.joined(), Map.of("player", player));
                }
                case "R" -> {
                    showMenu(chat, messageId, target);
                    resetPassword(chat, target);
                }
                case "u", "U" -> {
                    if (!Config.MESSENGERS.LINK.unlinkInBot(id)) {
                        reply(chat, Config.MESSENGERS.LINK.unlinkInGame(id) ? texts.unlinkInGame.joined() : texts.unlinkByAdmin.joined(), Map.of());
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
        VerificationLinkCode known = codes.get(playerId);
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
        VerificationLinkCode known = codes.get(playerId);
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
            Optional<String> node = others == null ? Optional.empty() : others.playerNode(playerId);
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
                Config.TEXTS.MESSENGERS.LINK.CONFIRM.play(playerId, Map.of("service", displayName));
                boolean shown = players.send(playerId, Config.TEXTS.MESSENGERS.LINK.CONFIRM.linkCard(playerId, GhastCard.Mood.IDLE, Map.of("account", account, "service", displayName, "id", id), Config.MESSENGERS.LINK.FIGURE));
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
                    Config.TEXTS.MESSENGERS.LINK.DONE.play(playerId, Map.of("service", displayName));
                    players.send(playerId, Config.TEXTS.MESSENGERS.LINK.DONE.linkCard(playerId, GhastCard.Mood.SUCCESS, Map.of("account", link.account(), "service", displayName, "id", id), Config.MESSENGERS.LINK.FIGURE));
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
        players.send(playerId, Config.TEXTS.MESSENGERS.LINK.CANCELLED.text(Map.of("service", displayName, "id", id)));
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
            : Config.TEXTS.MESSENGERS.LINK.WAITING.text(Map.of("service", displayName));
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
        GeoPlace.describe(request.ip()).thenCompose(place -> sendBanner(Banner.LOGIN, chat, fill(texts.loginRequest.joined(), Map.of(
                "player", request.username(),
                "ip", request.ip() == null || request.ip().isBlank() ? "—" : request.ip()), place),
            List.of(List.of(new Button(buttons.approve, "ok:" + requestId), new Button(buttons.deny, "no:" + requestId)))))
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
        AccountProtection guard = protection;
        List<Button> row = new ArrayList<>();
        row.add(new Button(buttons.wasMe, "me:" + playerId));
        row.add(guard != null && guard.settings().freeze()
            ? new Button(buttons.notMe, "FZ:" + playerId)
            : canErase() ? new Button(buttons.change, "w:" + playerId) : new Button(buttons.reset, "r:" + playerId));
        alert(playerId, ip, Banner.WARNING, texts.newPlace.joined(), Map.of("player", name(playerId), "ip", ip),
            List.of(row), "не удалось сообщить о входе с нового места");
    }

    /** Пишет в привязанный чат: адрес и место берутся из {@code ip}, сбой только в лог. */
    private void alert(UUID playerId, String ip, Banner banner, String template, Map<String, String> values,
                       List<List<Button>> rows, String failure) {
        binding(playerId).thenAccept(binding -> binding.ifPresent(found ->
            GeoPlace.describe(ip).thenCompose(place -> sendBanner(banner, found.target(), fill(template, values, place), rows))
                .exceptionally(error -> {
                    logger.warning(displayName + ": " + failure + ": " + cause(error));
                    return null;
                }))).exceptionally(this::failed);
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
        players.kick(playerId, Config.TEXTS.LOGIN.KICK.FROZEN.text(Map.of("service", displayName)));
        logger.info(displayName + ": " + chat + " заморозил аккаунт " + name(playerId));
        List<Button> row = new ArrayList<>();
        row.add(new Button(buttons.unfreeze, "uf:" + playerId));
        row.add(canErase() ? new Button(buttons.change, "w:" + playerId) : new Button(buttons.reset, "r:" + playerId));
        show(chat, messageId, fill(texts.frozen.joined(), Map.of("player", name(playerId))), List.of(row));
    }

    // ---------------------------------------------------------------- оповещения

    private volatile Consumer<UUID> securityAcknowledge = id -> {
    };

    /** Что сделать по кнопке «Это был я» под предупреждением о подборе пароля. */
    public void securityAcknowledge(Consumer<UUID> action) {
        this.securityAcknowledge = action;
    }

    /** Кто-то подбирает пароль: пишем в привязанный чат этого мессенджера. */
    public void securityAlert(UUID playerId, String ip, int count) {
        String player = playerId.toString();
        alert(playerId, ip, Banner.WARNING, texts.securityAlert.joined(),
            Map.of("player", name(playerId), "ip", ip, "count", Integer.toString(count)),
            List.of(List.of(new Button(buttons.wasMe, "sk:" + player),
                canErase() ? new Button(buttons.change, "w:" + player) : new Button(buttons.reset, "r:" + player))),
            "не удалось предупредить о подборе пароля");
    }

    /** Успешный вход: «вошли, способ такой-то». {@code method} — {@code PASSWORD}, {@code TOTP}, {@code PREMIUM}, {@code SESSION}. */
    public void loggedIn(UUID playerId, String ip, String method) {
        alert(playerId, ip, Banner.LOGIN, texts.loginDone.joined(),
            Map.of("player", name(playerId), "ip", ip, "methods", texts.method(method)), List.of(),
            "не удалось сообщить об успешном входе");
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
            rows.add(Config.MESSENGERS.LINK.unlinkInBot(id)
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
    CompletableFuture<String> newPassword(String player, String password) {
        return CompletableFuture
            .supplyAsync(() -> PasswordPolicy.check(passwordRules, player, password), executor)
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

    String randomPassword() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            password.append(PASSWORD_ALPHABET.charAt(random.nextInt(PASSWORD_ALPHABET.length())));
        }
        return password.toString();
    }

    /** Аккаунт привязан именно к этому чату; устаревшую запись индекса заодно убирает. */
    CompletableFuture<Boolean> owns(String chat, UUID playerId) {
        return chats.get(chat, playerId.toString()).thenCompose(entry -> entry.isEmpty()
            ? CompletableFuture.completedFuture(false)
            : binding(playerId).thenCompose(binding -> binding.isPresent() && binding.get().target().equals(chat)
                ? CompletableFuture.completedFuture(true)
                : chats.delete(chat, playerId.toString()).thenApply(ignored -> false)));
    }

    // ---------------------------------------------------------------- мини-приложение

    Map<String, String> info(UUID playerId) {
        Optional<AuthUser> user = user(playerId);
        Instant last = user.map(AuthUser::lastLoginAt).orElse(null);
        return Map.of(
            "name", name(playerId),
            "lastLogin", last != null ? messages.formats().date(last) : texts.never.joined(),
            "ip", user.map(AuthUser::lastIp).filter(value -> !value.isBlank()).orElse("—"));
    }

    CompletableFuture<Map<String, Object>> account(UUID playerId) {
        return binding(playerId).thenApply(binding -> {
            Map<String, Object> result = new LinkedHashMap<>(info(playerId));
            result.put("id", playerId.toString());
            result.put("online", players.online(playerId));
            result.put("confirm", binding.map(b -> !"false".equals(b.metadata().get(DefaultVerificationService.CONFIRM_LOGIN)))
                .orElse(false));
            return result;
        });
    }

    /** Действие из мини-приложения; {@code chat} — проверенный по подписи пользователь. */
    public CompletableFuture<Map<String, Object>> app(String chat, Map<String, String> args) {
        return miniApp.handle(chat, args);
    }

    // ---------------------------------------------------------------- мелочи

    /** Меняет сообщение с кнопкой, а если это не вышло — присылает новое. */
    void show(String chat, String messageId, String text, List<List<Button>> rows) {
        show(null, chat, messageId, text, rows);
    }

    void show(Banner banner, String chat, String messageId, String text, List<List<Button>> rows) {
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

    CompletableFuture<String> reply(String chat, String template, Map<String, String> values) {
        return send(chat, fill(template, values), List.of());
    }

    String name(UUID playerId) {
        return user(playerId).map(AuthUser::username).orElse(playerId.toString());
    }

    /** {@link #fill} с городом и страной: нет места — строка с {@code {place}} пропадает. */
    String fill(String template, Map<String, String> values, String place) {
        return fill(GeoPlace.applyPlace(template, markup.escape(place)), values);
    }

    String fill(String template, Map<String, String> values) {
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
        return BotErrors.cause(error);
    }
}
