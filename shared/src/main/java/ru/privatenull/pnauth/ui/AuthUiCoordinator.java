package ru.privatenull.pnauth.ui;

import ru.privatenull.pnauth.message.Message;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.Config;
import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.commands.CommandRegistration;
import org.pnfolder.pnlibrary.api.logging.PnLogger;
import org.pnfolder.pnlibrary.api.network.NetworkPlayer;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthStatus;
import ru.privatenull.pnauth.command.AuthCommandRequest;
import ru.privatenull.pnauth.command.AuthCommandService;
import ru.privatenull.pnauth.dialog.AuthDialogFormFactory;
import ru.privatenull.pnauth.dialog.CustomActionTransport;
import ru.privatenull.pnauth.dialog.DialogHandle;
import ru.privatenull.pnauth.display.Screen;
import ru.privatenull.pnauth.display.ScreenAnimation;
import ru.privatenull.pnauth.display.handle.TitleHandle;
import ru.privatenull.pnauth.display.model.TitleOptions;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription;
import ru.privatenull.pnauth.event.UserAuthenticatedEvent;
import ru.privatenull.pnauth.platform.CaptchaMapView;
import ru.privatenull.pnauth.security.CaptchaGuard;
import ru.privatenull.pnauth.security.ClickCaptchaService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.time.Clock;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.format.TextDecoration;
import ru.privatenull.pnauth.command.CommandRoots;
import ru.privatenull.pnauth.command.UiCommand;
import ru.privatenull.pnauth.flow.ScreenPacing;
import ru.privatenull.pnauth.service.AuthService;

/**
 * Owns the complete platform-independent authentication UI lifecycle.
 * AuthEnvironment modules only forward native player events and the internal command.
 */
public class AuthUiCoordinator implements AutoCloseable {
    private static final String UI_COMMAND = "/" + UiCommand.NAME;
    private static final String ANSWER_COMMAND = CommandRoots.CAPTCHA;
    private static final String CAPTCHA_TITLE_ID = "pnauth:captcha";
    private static final String OPEN_DIALOG_ACTION = "pnauth:open_dialog";
    private static final String PROCESSING_TITLE_ID = "pnauth:password-result";
    /** Меньше этого title проверки не показывается, даже если пароль проверился сразу. */

    private final AuthApi auth;
    private final AuthCommandService commands;
    private final AuthMessages messages;
    private final PnAuthYamlConfig files;
    private final int maxPasswordLength;
    private final Predicate<String> authServer;
    private final AuthEnvironment platform;
    private final AuthUiRenderer renderer;
    private final PnLogger logger;
    private final ClickCaptchaService captcha;
    private final ConcurrentHashMap<UUID, Session> sessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Submission> submissions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, DialogHandle> dialogs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Integer> protocols = new ConcurrentHashMap<>();
    private final CommandRegistration commandRegistration;
    private final CommandRegistration answerRegistration;
    private final Set<UUID> holdingMap = ConcurrentHashMap.newKeySet();
    private final Map<UUID, byte[]> shownMaps = new ConcurrentHashMap<>();
    private volatile CaptchaMapView mapView;
    private volatile AutoCloseable chatCapture;
    private final CaptchaGuard guard;
    private final Map<UUID, String[]> captchaVisitors = new ConcurrentHashMap<>();
    private volatile Function<UUID, String> addresses = id -> null;
    private volatile BiConsumer<UUID, Component> disconnect;
    private final AutoCloseable actionRegistration;
    private final EventSubscription authenticatedSubscription;

    public AuthUiCoordinator(
        AuthApi auth,
        AuthCommandService commands,
        AuthMessages messages,
        PnAuthYamlConfig files,
        int maxPasswordLength,
        Predicate<String> authServer,
        AuthEnvironment platform,
        AuthUiRenderer renderer
    ) {
        this.auth = auth;
        this.commands = commands;
        this.messages = messages;
        this.files = files;
        this.maxPasswordLength = maxPasswordLength;
        this.authServer = authServer;
        this.platform = platform;
        this.renderer = renderer;
        this.logger = platform.getModule().getLogger().with("component", "auth-ui");
        this.captcha = new ClickCaptchaService(files.methods.CAPTCHA);
        this.authenticatedSubscription = platform.events().subscribe(UserAuthenticatedEvent.class, e -> dropCaptcha(e.uniqueId()));
        this.guard = new CaptchaGuard(files.methods.CAPTCHA.PROTECTION, Clock.systemUTC());
        if (auth instanceof AuthService service) {
            guard.share(service.limits());
        }
        commands.captchaGuard(guard);
        commands.passwordGate(playerId -> {
            if (allowAuthenticationCommand(playerId)) {
                return true;
            }
            requestCaptcha(playerId);
            return false;
        });
        commands.progress(this::checking);
        OfferBridge.wire(commands, this::player, this.renderer);
        this.commandRegistration = platform.getModule().registerCommand(UiCommand.NAME, command ->
            command.playerOnly().acceptsExtraArguments().executes(context ->
                context.getSender().get(Identity.UUID).ifPresent(id -> handleCommand(id, context.getArguments()))
            )
        );
        this.answerRegistration = platform.getModule().registerCommand(ANSWER_COMMAND, command ->
            command.playerOnly().acceptsExtraArguments().executes(context ->
                context.getSender().get(Identity.UUID).ifPresent(id -> handleAnswer(id, context.getArguments()))
            )
        );
        this.actionRegistration = (platform.getDialogs() instanceof CustomActionTransport transport)
            ? transport.onAction(OPEN_DIALOG_ACTION, (playerId, payload) -> dispatchOpenAction(playerId))
            : null;
    }

    /** Пароль из чата или команды: «Проверяем пароль», потом подтверждение. Окно входа рисует это само. */
    private Consumer<Boolean> checking(UUID playerId) {
        OnlinePlayer player = player(playerId);
        if (player == null || submissions.containsKey(playerId)) {
            return success -> { };
        }
        try {
            // Крупная надпись этапа обновляется каждую секунду и перекрыла бы проверку.
            messages.steps().pause(playerId, true);
            // Код 2FA проверяется со своей надписью.
            ProcessingFeedback feedback = startProcessing(player,
                auth.status(playerId) == AuthStatus.TOTP_PENDING ? "processing-code" : "processing");
            return success -> {
                messages.steps().pause(playerId, false);
                if (!success) {
                    ScreenPacing.forget(playerId);
                }
                if (feedback == null) {
                    return;
                }
                // На прокси приветствие покажет переход на сервер, когда «Проверяем» отстоит своё.
                if (success && platform.getProxy() != null) {
                    Duration left = ScreenPacing.checkingLeft(playerId);
                    CompletableFuture.delayedExecutor(left.toMillis(),
                        TimeUnit.MILLISECONDS).execute(feedback::release);
                    return;
                }
                feedback.release();
                if (success && player(playerId) != null) {
                    showResult(playerId, messages.screen(Config.TEXTS.LOGIN.SCREEN.LOGIN_SUCCESS.TITLE, Map.of()), true);
                }
            };
        } catch (RuntimeException failure) {
            messages.steps().pause(playerId, false);
            logger.debug("Could not show the password check screen", failure);
            return success -> { };
        }
    }

    /** Без этого капча картинкой заменяется капчей в чате. */
    public void mapView(CaptchaMapView view) { this.mapView = view; }

    /** Откуда брать IP игрока и как его отключать: нужно для блокировки за подбор капчи. */
    public void connection(Function<UUID, String> addresses, BiConsumer<UUID, Component> disconnect) {
        this.addresses = addresses; this.disconnect = disconnect;
    }

    /** Перехватчик чата, который нужно снять вместе с координатором. */
    public void chatCapture(AutoCloseable capture) { this.chatCapture = capture; }

    /**
     * Сообщение игрока в чат. Пока он проходит капчу, это ответ на неё: возвращает true,
     * и сообщение никуда дальше идти не должно.
     */
    public boolean answerFromChat(UUID playerId, String message) {
        if (message.startsWith("/")) {
            return false;
        }
        if (!requiresCaptcha(playerId)) {
            return passwordFromChat(playerId, message);
        }
        OnlinePlayer player = player(playerId);
        // Чат приходит из сетевого потока, а дальше могут открываться окна.
        schedule(player, Duration.ZERO, null, () -> handleAnswer(playerId, List.of(message.replace(" ", ""))));
        return true;
    }

    /** Первый ввод пароля при регистрации из чата, пока ждём повтор. */
    private final Map<UUID, String> chatPasswords = new ConcurrentHashMap<>();

    /** Пока первый пароль проверяется (в том числе по базам утечек), следующие сообщения не принимаются. */
    private final Set<UUID> checkingPasswords = ConcurrentHashMap.newKeySet();

    /**
     * Пароль или код 2FA, написанные прямо в чат. Возвращает true, если сообщение забрано:
     * тогда оно не уходит ни на сервер, ни другим игрокам.
     */
    private boolean passwordFromChat(UUID playerId, String message) {
        if (!Config.MAIN.LOGIN.PASSWORD_IN_CHAT
            || auth.isAuthenticated(playerId)) {
            return false;
        }
        AuthStatus status = auth.status(playerId);
        if (status != AuthStatus.UNREGISTERED && status != AuthStatus.UNAUTHENTICATED && status != AuthStatus.TOTP_PENDING) {
            return false;
        }
        OnlinePlayer player = player(playerId);
        if (player == null || !onAuthServer(player)) {
            return false;
        }
        List<String> words = List.of(message.trim().split("\\s+"));
        schedule(player, Duration.ZERO, null, () -> submitFromChat(player, status, words));
        return true;
    }

    private void submitFromChat(OnlinePlayer player, AuthStatus status, List<String> words) {
        UUID playerId = player.getUniqueId();
        String command;
        List<String> arguments;
        if (status == AuthStatus.TOTP_PENDING) {
            command = "totp";
            arguments = List.of("verify", String.join("", words));
        } else if (status == AuthStatus.UNAUTHENTICATED) {
            command = "login";
            arguments = List.of(String.join(" ", words));
        } else if (!files.security.PASSWORD.REPEAT_ON_REGISTER) {
            command = "register";
            arguments = List.of(String.join(" ", words));
        } else {
            command = "register";
            if (checkingPasswords.contains(playerId)) {
                return;
            }
            String first = chatPasswords.remove(playerId);
            if (words.size() == 2) {
                arguments = words;
            } else if (first == null) {
                askRepeat(player, status, String.join(" ", words));
                return;
            } else {
                arguments = List.of(first, String.join(" ", words));
            }
            messages.steps().repeating(playerId, false);
        }
        commands.executeFromChat(AuthCommandRequest.from(playerId, player, command, arguments))
            .thenAccept(output -> output.forEach(line -> player.sendMessage(renderer.renderText(line))))
            .exceptionally(error -> {
                logger.with("player", playerId).error("Password from chat failed", error);
                return null;
            });
    }

    /** Первый пароль: сначала проверяем, и только годный просим повторить. */
    private void askRepeat(OnlinePlayer player, AuthStatus status, String password) {
        UUID playerId = player.getUniqueId();
        String name = AudienceExtensions.name(player);
        checkingPasswords.add(playerId);
        commands.checkNewPassword(playerId, name, password).whenComplete((refusal, error) -> {
            checkingPasswords.remove(playerId);
            if (error != null) {
                logger.with("player", playerId).error("Password check failed", error);
            }
            if (refusal != null) {
                player.sendMessage(renderer.renderText(refusal));
                return;
            }
            // Пока шла проверка, игрок мог выйти: пароль за ним не оставляем.
            if (player(playerId) == null) {
                return;
            }
            chatPasswords.put(playerId, password);
            messages.steps().repeating(playerId, true);
            String column = messages.steps().chat(status, name, playerId);
            player.sendMessage(renderer.renderText(column != null ? column : Config.TEXTS.LOGIN.PROMPT.REPEAT_PASSWORD.text()));
        });
    }

    /** Returns false when the adapter should display the command fallback. */
    public boolean show(UUID playerId, AuthStatus status, int protocol) {
        protocols.put(playerId, protocol);
        OnlinePlayer player = player(playerId);
        if (player == null) {
            logger.debug("AuthUiCoordinator.show: player is NULL for " + playerId);
            return false;
        }
        boolean isOnAuth = onAuthServer(player);
        String currentServerName = (player instanceof NetworkPlayer networkPlayer && networkPlayer.getCurrentServer() != null)
            ? networkPlayer.getCurrentServer().getName()
            : null;
        logger.debug(
            "AuthUiCoordinator.show: player=" + AudienceExtensions.name(player)
                + ", onAuthServer=" + isOnAuth
                + ", currentServer=" + currentServerName
                + ", authServer=" + authServer
        );
        if (!isOnAuth) {
            return false;
        }
        Session session = sessions.computeIfAbsent(playerId, ignored -> new Session());
        Submission running = submissions.get(playerId);
        if (running != null && running.session == session) {
            return true;
        }
        clear(playerId);
        if (!passwordStage(status)) {
            logger.debug("AuthUiCoordinator.show: status " + status + " is NOT passwordStage");
            return false;
        }
        boolean isSupported = platform.getDialogs().supported(player);
        boolean useDialog = auth.shouldUseDialog(playerId, protocol, isSupported);
        logger.debug("AuthUiCoordinator.show: supported=" + isSupported + ", shouldUseDialog=" + useDialog + ", protocol=" + protocol);
        // Капча идёт первой и для командного входа: иначе она перехватывает уже набранную команду.
        if (!captcha.verified(playerId)) {
            captchaVisitors.put(playerId, new String[] {addresses.apply(playerId), AudienceExtensions.name(player)});
            if (kickIfBlocked(playerId)) {
                return true;
            }
            if (!captcha.pending(playerId)) {
                sendCaptcha(player);
            }
            return true;
        }
        if (!useDialog) {
            return false;
        }
        logger.debug("AuthUiCoordinator.show: calling open() for " + AudienceExtensions.name(player));
        open(player, status, null, session);
        return true;
    }

    public boolean allowAuthenticationCommand(UUID playerId) {
        return !requiresCaptcha(playerId);
    }

    public void requestCaptcha(UUID playerId) {
        OnlinePlayer player = player(playerId);
        if (player != null && requiresCaptcha(playerId) && !kickIfBlocked(playerId)) {
            // Действующее задание не меняется: иначе его можно было бы перебирать без счёта.
            if (captcha.pending(playerId)) {
                sendTypeHint(player, true);
            } else {
                sendCaptcha(player);
            }
        }
    }

    private void handleCommand(UUID playerId, List<String> args) {
        OnlinePlayer player = player(playerId);
        if (player != null && OfferBridge.skip(commands, playerId, args)) {
            return;
        }
        if (player != null && args.size() == 1 && "view".equalsIgnoreCase(args.get(0))) {
            switchView(player, playerId);
            return;
        }
        if (player == null || !onAuthServer(player) || auth.isAuthenticated(playerId)) {
            return;
        }
        if (args.size() == 1 && "open".equalsIgnoreCase(args.get(0))) {
            show(playerId, auth.status(playerId), protocols.getOrDefault(playerId, Integer.MAX_VALUE));
            return;
        }
    }

    /** {@code /captcha ОТВЕТ}; без ответа — другое задание. */
    private void handleAnswer(UUID playerId, List<String> args) {
        OnlinePlayer player = player(playerId);
        if (player == null || !requiresCaptcha(playerId)) {
            return;
        }
        if (kickIfBlocked(playerId)) {
            return;
        }
        if (args.isEmpty() || !captcha.pending(playerId)) {
            String[] visitor = visitor(playerId);
            if (captcha.pending(playerId) && guard.reroll(visitor[0], visitor[1])) {
                kickIfBlocked(playerId);
                return;
            }
            sendCaptcha(player, 2);
            note(playerId, Config.TEXTS.CAPTCHA.SCREEN.NEW.TITLE);
            return;
        }
        finishCaptcha(player, playerId, captcha.answer(playerId, String.join("", args)));
    }

    private void finishCaptcha(OnlinePlayer player, UUID playerId, ClickCaptchaService.Result result) {
        if (result == ClickCaptchaService.Result.SUCCESS) {
            hideMap(playerId);
            messages.steps().pause(playerId, false);
            messages.steps().captchaSolved(playerId);
            guard.success(visitor(playerId)[0]);
            captchaVisitors.remove(playerId);
            player.sendMessage(renderer.render(Config.TEXTS.CAPTCHA.CAPTCHA.SUCCESS));
            Config.TEXTS.CAPTCHA.CAPTCHA.SUCCESS.play(playerId, Map.of());
            AuthStatus next = auth.status(playerId);
            if (!show(playerId, next, protocols.getOrDefault(playerId, Integer.MAX_VALUE))) {
                // Диалога не будет: говорим, какую команду вводить дальше.
                player.sendMessage(renderer.renderText(messages.steps().enabled()
                    ? messages.welcome(next, AudienceExtensions.name(player), playerId)
                    : messages.prompt(next)));
            }
            return;
        }
        Message key = switch (result) {
            case INVALID -> Config.TEXTS.CAPTCHA.CAPTCHA.INVALID;
            case EXPIRED -> Config.TEXTS.CAPTCHA.CAPTCHA.EXPIRED;
            default -> Config.TEXTS.CAPTCHA.CAPTCHA.INVALID;
        };
        String[] visitor = visitor(playerId);
        if (result != ClickCaptchaService.Result.EXPIRED && guard.failure(visitor[0], visitor[1])) {
            kickIfBlocked(playerId);
            return;
        }
        if (result != ClickCaptchaService.Result.INVALID) {
            player.sendMessage(renderer.render(key));
        }
        messages.play(playerId, key, Map.of());
        int left = guard.left(visitor[0]);
        if (left <= 2) {
            player.sendMessage(renderer.render(Config.TEXTS.CAPTCHA.CAPTCHA.ATTEMPTS_LEFT, Map.of("count", Integer.toString(left))));
        }
        if (result == ClickCaptchaService.Result.INVALID) {
            // После ошибки задание всегда новое: перебрать ответы к одной картинке нельзя.
            sendCaptcha(player, 1);
            note(playerId, Config.TEXTS.CAPTCHA.SCREEN.WRONG.TITLE);
        } else {
            player.sendMessage(
                renderer.render(Config.TEXTS.CAPTCHA.CAPTCHA.RETRY)
                    .clickEvent(ClickEvent.runCommand(UI_COMMAND + " open"))
            );
        }
    }

    private String[] visitor(UUID playerId) {
        return captchaVisitors.getOrDefault(playerId, new String[] {addresses.apply(playerId), null});
    }

    private boolean kickIfBlocked(UUID playerId) {
        long seconds = guard.blockedSeconds(visitor(playerId)[0]);
        BiConsumer<UUID, Component> kick = disconnect;
        NetworkPlayer remote = platform.getProxy() != null ? platform.getProxy().player(playerId) : null;
        if (seconds <= 0 || remote == null && kick == null) {
            return false;
        }
        captcha.clear(playerId);
        Component reason = renderer.render(Config.TEXTS.CAPTCHA.CAPTCHA.BLOCKED,
            Map.of("time", String.format("%d:%02d", seconds / 60, seconds % 60)));
        if (remote != null) {
            remote.disconnect(reason);
        } else {
            kick.accept(playerId, reason);
        }
        return true;
    }

    /** Выталкивает старую карточку из окна чата и рисует её в другом виде. */
    private void switchView(OnlinePlayer player, UUID playerId) {
        messages.views().toggle(playerId);
        String card = auth.isAuthenticated(playerId) ? null : messages.views().redraw(playerId);
        if (card == null) {
            player.sendMessage(renderer.render(Config.TEXTS.LOGIN.VIEW.SAVED));
            return;
        }
        player.sendMessage(Component.text("\n".repeat(12)));
        player.sendMessage(renderer.renderText(card));
    }

    public void clear(UUID playerId) {
        DialogHandle handle = dialogs.remove(playerId);
        if (handle != null) {
            handle.close();
        }
    }

    public void clearSession(UUID playerId) {
        chatPasswords.remove(playerId);
        messages.steps().forget(playerId);
        messages.views().forget(playerId);
        Session removed = sessions.remove(playerId);
        Submission submission = submissions.get(playerId);
        if (submission != null && submission.session == removed && submissions.remove(playerId, submission)) {
            if (submission.feedback != null) {
                submission.feedback.close();
            }
        }
        // Ушёл, не ответив: так нельзя бесконечно выпрашивать задание полегче.
        String[] visitor = captchaVisitors.remove(playerId);
        if (visitor != null && captcha.pending(playerId)) {
            guard.reroll(visitor[0], visitor[1]);
        }
        captcha.clear(playerId);
        hideMap(playerId);
        shownMaps.remove(playerId);
        protocols.remove(playerId);
        clear(playerId);
    }

    @Override
    public void close() {
        dialogs.values().forEach(DialogHandle::close);
        dialogs.clear();
        submissions.values().forEach(submission -> {
            if (submission.feedback != null) {
                submission.feedback.close();
            }
        });
        submissions.clear();
        sessions.clear();
        captcha.clearAll();
        protocols.clear();
        authenticatedSubscription.close();
        try {
            commandRegistration.close();
            answerRegistration.close();
            if (chatCapture != null) {
                chatCapture.close();
            }
            if (mapView != null) {
                mapView.close();
            }
            if (actionRegistration != null) {
                actionRegistration.close();
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Could not unregister authentication UI commands", exception);
        }
    }

    private void open(OnlinePlayer player, AuthStatus status, Component notice, Session session) {
        boolean register = status == AuthStatus.UNREGISTERED;
        String command = register ? "register" : "login";
        AuthDialogFormFactory.Content content = new AuthDialogFormFactory.Content(
            renderer.render(register ? Config.TEXTS.LOGIN.DIALOG.REGISTER.TITLE : Config.TEXTS.LOGIN.DIALOG.LOGIN.TITLE),
            renderer.render(register ? Config.TEXTS.LOGIN.DIALOG.REGISTER.DESCRIPTION : Config.TEXTS.LOGIN.DIALOG.LOGIN.DESCRIPTION),
            notice,
            renderer.render(register ? Config.TEXTS.LOGIN.DIALOG.REGISTER.PASSWORD : Config.TEXTS.LOGIN.DIALOG.LOGIN.PASSWORD),
            register ? renderer.render(Config.TEXTS.LOGIN.DIALOG.REGISTER.REPEAT) : null,
            renderer.render(register ? Config.TEXTS.LOGIN.DIALOG.REGISTER.BUTTON : Config.TEXTS.LOGIN.DIALOG.LOGIN.BUTTON)
        );
        var form = AuthDialogFormFactory.create(
            register ? AuthDialogFormFactory.Mode.REGISTER : AuthDialogFormFactory.Mode.LOGIN,
            files.security.PASSWORD.REPEAT_ON_REGISTER,
            maxPasswordLength,
            content,
            credentials -> submit(player.getUniqueId(), command, credentials, session),
            () -> closeWithError(player.getUniqueId(), Config.TEXTS.COMMANDS.OPERATION_ERROR.text())
        );
        clear(player.getUniqueId());
        DialogHandle handle = platform.getDialogs().show(player, form);
        dialogs.put(player.getUniqueId(), handle);
    }

    private void submit(UUID playerId, String command, AuthDialogFormFactory.Credentials credentials, Session session) {
        dialogs.remove(playerId);
        OnlinePlayer player = player(playerId);
        logger.debug("Received " + command + " form response for " + playerId);
        if (player == null) {
            logger.debug("Response ignored because the player is no longer available");
            return;
        }
        if (sessions.get(playerId) != session) {
            logger.debug("Response ignored because its UI session is stale");
            return;
        }
        if (!onAuthServer(player)) {
            closeWithError(playerId, Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
            return;
        }
        if (auth.isAuthenticated(playerId)) {
            player.sendMessage(renderer.render(Config.TEXTS.LOGIN.AUTH.SUCCESS));
            return;
        }
        if (!captcha.verified(playerId)) {
            sendCaptcha(player);
            return;
        }
        Submission submission = new Submission(session, command, startProcessing(player, "processing"));
        if (submissions.putIfAbsent(playerId, submission) != null) {
            return;
        }
        AuthStatus current = auth.status(playerId);
        if (("register".equals(command) && current != AuthStatus.UNREGISTERED)
            || ("login".equals(command) && current != AuthStatus.UNAUTHENTICATED)) {
            submissions.remove(playerId, submission);
            if (submission.feedback != null) {
                submission.feedback.close();
            }
            showNotice(playerId, messages.prompt(current));
            return;
        }
        List<String> arguments = "register".equals(command)
            ? List.of(credentials.password(), credentials.confirmation())
            : List.of(credentials.password());
        commands.execute(
            AuthCommandRequest.from(playerId, player, command, arguments)
        ).whenComplete((output, error) -> {
            if (error != null) {
                logger.with("player", playerId).with("operation", command)
                    .error("Authentication operation failed", error);
            }
            logger.debug(
                command + " operation completed for " + playerId
                    + (error == null ? "" : " with an error")
            );
            dispatchFinish(playerId, submission, output, error);
        });
    }

    private void dispatchFinish(UUID playerId, Submission submission, List<String> output, Throwable error) {
        Runnable completion = () -> {
            logger.debug("Starting result delivery for " + playerId);
            try {
                finish(playerId, submission, output, error);
            } catch (Throwable failure) {
                logger.with("player", playerId).error("Authentication result delivery crashed", failure);
                submissions.remove(playerId, submission);
                closeWithError(playerId, Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
            }
        };
        OnlinePlayer current = player(playerId);
        if (current == null) {
            completion.run();
            return;
        }
        try {
            Duration remaining = submission.feedback != null
                ? ScreenPacing.checkingLeft(playerId)
                : Duration.ZERO;
            if (remaining.isZero() || remaining.isNegative()) {
                schedule(current, Duration.ZERO, null, completion);
            } else {
                schedule(current, remaining, null, completion);
            }
        } catch (RuntimeException schedulingFailure) {
            logger.debug("Result delivery cancelled because the owning task scope is closed", schedulingFailure);
        }
    }

    private void finish(UUID playerId, Submission submission, List<String> output, Throwable error) {
        if (!submissions.remove(playerId, submission)) {
            logger.debug("Completion ignored because this exact submission was already handled");
            return;
        }
        try {
            OnlinePlayer player = player(playerId);
            if (player == null) {
                logger.debug("Completion cannot be delivered because the player left");
                return;
            }
            if (error != null) {
                completeProcessing(player, submission, false, Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
                logger.debug("Delivering operation-error to " + playerId);
                closeWithError(playerId, Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
            } else if (auth.isAuthenticated(playerId)) {
                clear(playerId);
                String success = (output == null || output.isEmpty()) ? Config.TEXTS.LOGIN.AUTH.SUCCESS.text() : output.get(0);
                completeProcessing(player, submission, true, success);
                player.sendMessage(renderer.renderText(success));
                logger.debug("Delivered successful authentication result to " + playerId);
            } else {
                String notice = (output == null || output.isEmpty()) ? messages.prompt(auth.status(playerId)) : output.get(0);
                completeProcessing(player, submission, false, notice);
                AuthStatus next = auth.status(playerId);
                if (passwordStage(next)) {
                    closeWithError(playerId, notice);
                } else {
                    clear(playerId);
                    player.sendMessage(renderer.renderText(notice));
                }
                logger.debug("Delivered rejected authentication result to " + playerId);
            }
        } catch (RuntimeException exception) {
            logger.with("player", playerId).error("Failed to deliver authentication result", exception);
            closeWithError(playerId, Config.TEXTS.COMMANDS.OPERATION_ERROR.text());
        }
    }

    private void showNotice(UUID playerId, String notice) {
        OnlinePlayer player = player(playerId);
        AuthStatus status = auth.status(playerId);
        if (player != null && passwordStage(status)) {
            open(
                player,
                status,
                renderer.renderText(notice),
                sessions.computeIfAbsent(playerId, ignored -> new Session())
            );
        }
    }

    private void closeWithError(UUID playerId, String error) {
        clear(playerId);
        OnlinePlayer player = player(playerId);
        if (player == null) {
            return;
        }
        if (files.main.INTERFACE.DIALOGS.REOPEN_ON_FAILURE) {
            showNotice(playerId, error);
            return;
        }
        player.sendMessage(renderer.render(Config.TEXTS.LOGIN.DIALOG.ERROR, Map.of("error", visibleText(error))));
    }

    private void sendCaptcha(OnlinePlayer player) { sendCaptcha(player, 0); }

    /** {@code note}: 1 — прошлый ответ неверный, 2 — игрок попросил другое; карточка на секунду скажет об этом. */
    private void sendCaptcha(OnlinePlayer player, int note) {
        messages.steps().pause(player.getUniqueId(), true);
        List<String> modes = files.methods.CAPTCHA.MODES;
        String mode = modes.get(ThreadLocalRandom.current().nextInt(modes.size()));
        if ("map".equals(mode) && sendMapCaptcha(player, note)) {
            return;
        }
        hideMap(player.getUniqueId());
        if (note > 0 && notice("chat")) {
            player.sendMessage(renderer.render(note == 1 ? Config.TEXTS.CAPTCHA.CAPTCHA.INVALID : Config.TEXTS.CAPTCHA.CAPTCHA.NEW_TASK));
        }
        stage(player, null);
        ClickCaptchaService.Challenge challenge = captcha.issue(player.getUniqueId());
        String frame = messages.steps().captchaFrame(player.getUniqueId(), switch (challenge.type()) {
            case "code" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_DIGITS;
            case "sequence" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_SEQUENCE;
            default -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_EXAMPLE;
        });
        player.sendMessage(frame != null ? renderer.renderText(frame) : renderer.render(switch (challenge.type()) {
            case "code" -> Config.TEXTS.CAPTCHA.CAPTCHA.QUESTION_CODE;
            case "sequence" -> Config.TEXTS.CAPTCHA.CAPTCHA.QUESTION_SEQUENCE;
            default -> Config.TEXTS.CAPTCHA.CAPTCHA.QUESTION;
        }));
        CaptchaArt.draw(player, challenge);
        sendTypeHint(player, true);
    }

    private void stage(OnlinePlayer player, Message task) {
        messages.steps().captcha(auth.status(player.getUniqueId()), AudienceExtensions.name(player), player.getUniqueId(), task);
    }

    private boolean sendMapCaptcha(OnlinePlayer player, int note) {
        CaptchaMapView view = mapView;
        if (view == null) {
            return false;
        }
        UUID playerId = player.getUniqueId();
        ClickCaptchaService.Challenge challenge = captcha.issueImage(playerId);
        if (!view.show(playerId, challenge.image())) {
            return false;
        }
        holdingMap.add(playerId);
        shownMaps.put(playerId, challenge.image());
        stage(player, switch (challenge.type()) {
            case "map_code" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_CODE;
            case "map_sequence" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MAP_SEQUENCE;
            case "map_largest" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MAP_LARGEST;
            case "map_smallest" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MAP_SMALLEST;
            case "map_digit_sum" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MAP_DIGIT_SUM;
            case "map_double" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MAP_DOUBLE;
            case "map_reverse" -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MAP_REVERSE;
            default -> Config.TEXTS.LOGIN.STEPS.CAPTCHA.TASK_MATH;
        });
        String mistake = note > 0 && notice("chat") ? messages.steps().captchaMistake(playerId, note) : null;
        if (mistake != null) {
            // Сначала карточка с пометкой («Неверный ответ» или «Новое задание»), через секунду — обычная.
            player.sendMessage(renderer.renderText(mistake));
            schedule(player, note == 1 ? files.methods.CAPTCHA.NOTICE_WRONG_TIME : files.methods.CAPTCHA.NOTICE_NEW_TIME, null, () -> {
                if (captcha.pending(playerId) && shownMaps.get(playerId) == challenge.image()) {
                    // Надпись «Проверка» не повторяем: экран только что уже сказал про новое задание.
                    sendTypeHint(player, !notice("screen"));
                }
            });
        } else {
            if (messages.steps().captchaCard(playerId) == null) {
                player.sendMessage(renderer.render("map_code".equals(challenge.type())
                    ? Config.TEXTS.CAPTCHA.CAPTCHA.MAP_CODE : Config.TEXTS.CAPTCHA.CAPTCHA.MAP_MATH));
            }
            sendTypeHint(player, true);
        }
        // Лимбо может прислать свой инвентарь уже после нас, поэтому показываем ещё раз.
        schedule(player, files.methods.CAPTCHA.MAP_REFRESH, null, () -> {
            // Только если задание не сменилось: иначе вернулась бы старая картинка.
            if (holdingMap.contains(playerId) && !auth.isAuthenticated(playerId) && captcha.pending(playerId) && shownMaps.get(playerId) == challenge.image()) {
                view.show(playerId, challenge.image());
            }
        });
        return true;
    }

    /** Подсказка, как отвечать, кнопка другого задания и крупная надпись на экране. */
    private void sendTypeHint(OnlinePlayer player, boolean screen) {
        String card = messages.steps().captchaCard(player.getUniqueId());
        if (card != null) {
            player.sendMessage(renderer.renderText(card));
        } else {
            player.sendMessage(renderer.render(Config.TEXTS.CAPTCHA.CAPTCHA.HINT_TYPE));
            player.sendMessage(renderer.render(Config.TEXTS.CAPTCHA.CAPTCHA.HINT_OTHER)
                .clickEvent(ClickEvent.runCommand("/" + ANSWER_COMMAND)));
        }
        if (screen) {
            TimedScreen.show(platform, player.getUniqueId(), CAPTCHA_TITLE_ID, messages.screen(Config.TEXTS.CAPTCHA.SCREEN.CAPTCHA.TITLE, Map.of()),
                files.methods.CAPTCHA.TITLE_FADE_IN, files.methods.CAPTCHA.TITLE_TIME, files.methods.CAPTCHA.TITLE_FADE_OUT);
        }
    }

    /** Короткая надпись на экране (captcha.notice-*), чтобы было видно: задание сменилось. */
    private void note(UUID playerId, Message title) {
        var settings = files.methods.CAPTCHA;
        if (notice("screen")) {
            TimedScreen.show(platform, playerId, CAPTCHA_TITLE_ID, messages.screen(title, Map.of()), settings.NOTICE_FADE_IN,
                title == Config.TEXTS.CAPTCHA.SCREEN.WRONG.TITLE ? settings.NOTICE_WRONG_TIME : settings.NOTICE_NEW_TIME,
                settings.NOTICE_FADE_OUT);
        }
    }

    private boolean notice(String way) { return files.methods.CAPTCHA.NOTICE.contains(way); }

    /** Вошёл без ответа (сессия, премиум): капча и карта в инвентаре не нужны. */
    private void dropCaptcha(UUID id) { captcha.clear(id); captchaVisitors.remove(id); shownMaps.remove(id); hideMap(id); messages.steps().pause(id, false); }

    private void hideMap(UUID playerId) {
        CaptchaMapView view = mapView;
        if (holdingMap.remove(playerId) && view != null) {
            view.hide(playerId);
        }
    }

    private void dispatchOpenAction(UUID playerId) {
        OnlinePlayer player = player(playerId);
        if (player == null) {
            return;
        }
        schedule(
            player,
            Duration.ZERO,
            null,
            () -> {
                if (!auth.isAuthenticated(playerId)) {
                    show(playerId, auth.status(playerId), protocols.getOrDefault(playerId, Integer.MAX_VALUE));
                }
            }
        );
    }

    private ProcessingFeedback startProcessing(OnlinePlayer player, String name) {
        ScreenPacing.checkingStarted(player.getUniqueId());
        // Кадры и скорость пишутся прямо в текстах: screen.processing.
        Screen screen = messages.screen(name, Map.of());
        if (screen.empty()) {
            return null;
        }
        Duration stay = screen.speed().plus(screen.subtitleSpeed()).plusSeconds(5);
        TitleHandle title = platform.getDisplay().title(
            player.getUniqueId(),
            PROCESSING_TITLE_ID,
            new TitleOptions(
                screen.titleAt(Duration.ZERO),
                screen.subtitleAt(Duration.ZERO),
                Duration.ZERO,
                stay,
                Duration.ZERO,
                Duration.ZERO,
                Duration.ZERO
            )
        );
        return new ProcessingFeedback(title, ScreenAnimation.play(player.getUniqueId(), screen, null, (top, bottom, left) -> {
            title.title(top);
            title.subtitle(bottom);
        }));
    }

    private void completeProcessing(OnlinePlayer player, Submission submission, boolean success, String detail) {
        ProcessingFeedback feedback = submission.feedback;
        if (feedback == null) {
            return;
        }
        feedback.release();
        String name = !success ? "error" : "register".equals(submission.command) ? "register-success" : "login-success";
        Map<String, String> values = success ? Map.of() : Map.of("error", visibleText(detail));
        if (!success) {
            ScreenPacing.forget(player.getUniqueId());
        }
        showResult(player.getUniqueId(), messages.screen(name, values), success);
    }

    /** Итог проверки крупно: сколько держать — {@code config.yml → interface.welcome-time / error-time}. */
    private void showResult(UUID playerId, Screen screen, boolean success) {
        Duration stay = success ? ScreenPacing.welcome()
            : ScreenPacing.error();
        if (!stay.isZero()) {
            TimedScreen.show(platform, playerId, PROCESSING_TITLE_ID, screen, Duration.ZERO, stay, ScreenPacing.fade());
        }
    }

    private boolean requiresCaptcha(UUID playerId) {
        OnlinePlayer player = player(playerId);
        return player != null
            && onAuthServer(player)
            && !captcha.verified(playerId)
            && !auth.isAuthenticated(playerId)
            && passwordStage(auth.status(playerId));
    }

    private String visibleText(String value) {
        return MessageComponents.serializePlain(
            MessageComponents.deserialize(value, messages.format())
        );
    }

    private OnlinePlayer player(UUID playerId) {
        return platform.getAudiences().player(playerId);
    }

    private boolean onAuthServer(OnlinePlayer player) {
        String current = (player instanceof NetworkPlayer networkPlayer && networkPlayer.getCurrentServer() != null)
            ? networkPlayer.getCurrentServer().getName()
            : platform.getServerName();
        return platform.getAudiences().player(player.getUniqueId()) != null && authServer.test(current);
    }

    private TaskHandle schedule(OnlinePlayer player, Duration delay, Duration interval, Runnable task) {
        TaskExecution execution;
        if (platform.getProxy() == null) {
            Object target = platform.taskTarget(player.getUniqueId());
            if (target == null) {
                throw new IllegalArgumentException("Player left before task execution");
            }
            execution = TaskExecution.entity(target);
        } else {
            execution = TaskExecution.global();
        }
        return platform.getTasks().schedule(
            TaskSpec.builder()
                .execution(execution)
                .delay(delay)
                .interval(interval)
                .action(context -> task.run())
                .build()
        );
    }

    private static boolean passwordStage(AuthStatus status) {
        return status == AuthStatus.UNREGISTERED || status == AuthStatus.UNAUTHENTICATED;
    }

    private static final class Session {
    }

    private static final class Submission {
        private final Session session;
        private final String command;
        private final ProcessingFeedback feedback;

        private Submission(Session session, String command, ProcessingFeedback feedback) {
            this.session = session;
            this.command = command;
            this.feedback = feedback;
        }
    }

    private static final class ProcessingFeedback {
        private final TitleHandle title;
        private final Runnable stop;

        private ProcessingFeedback(TitleHandle title, Runnable stop) {
            this.title = title;
            this.stop = stop;
        }

        private void release() {
            stop.run();
            title.release();
        }

        private void close() {
            stop.run();
            title.close();
        }
    }
}
