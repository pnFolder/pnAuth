package ru.privatenull.pnauth.ui;

import net.kyori.adventure.identity.Identity;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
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
import ru.privatenull.pnauth.config.settings.FeatureSettings;
import ru.privatenull.pnauth.config.settings.ProcessingTitleSettings;
import ru.privatenull.pnauth.dialog.AuthDialogFormFactory;
import ru.privatenull.pnauth.dialog.CustomActionTransport;
import ru.privatenull.pnauth.dialog.DialogHandle;
import ru.privatenull.pnauth.display.ProcessingTitleAnimation;
import ru.privatenull.pnauth.display.handle.TitleHandle;
import ru.privatenull.pnauth.display.model.TitleOptions;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.security.ClickCaptchaService;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/**
 * Owns the complete platform-independent authentication UI lifecycle.
 * AuthEnvironment modules only forward native player events and the internal command.
 */
public class AuthUiCoordinator implements AutoCloseable {
    private static final String UI_COMMAND = "/pnauthui";
    private static final String OPEN_DIALOG_ACTION = "pnauth:open_dialog";
    private static final String PROCESSING_TITLE_ID = "pnauth:password-result";

    private final AuthApi auth;
    private final AuthCommandService commands;
    private final AuthMessages messages;
    private final FeatureSettings features;
    private final ProcessingTitleSettings processingTitle;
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
    private final AutoCloseable actionRegistration;

    public AuthUiCoordinator(
        AuthApi auth,
        AuthCommandService commands,
        AuthMessages messages,
        FeatureSettings features,
        ProcessingTitleSettings processingTitle,
        int maxPasswordLength,
        Predicate<String> authServer,
        AuthEnvironment platform,
        AuthUiRenderer renderer
    ) {
        this.auth = auth;
        this.commands = commands;
        this.messages = messages;
        this.features = features;
        this.processingTitle = processingTitle;
        this.maxPasswordLength = maxPasswordLength;
        this.authServer = authServer;
        this.platform = platform;
        this.renderer = renderer;
        this.logger = platform.getModule().getLogger().with("component", "auth-ui");
        this.captcha = new ClickCaptchaService(features.captcha());
        this.commandRegistration = platform.getModule().registerCommand("pnauthui", command ->
            command.playerOnly().acceptsExtraArguments().executes(context ->
                context.getSender().get(Identity.UUID).ifPresent(id -> handleCommand(id, context.getArguments()))
            )
        );
        this.actionRegistration = (platform.getDialogs() instanceof CustomActionTransport transport)
            ? transport.onAction(OPEN_DIALOG_ACTION, (playerId, payload) -> dispatchOpenAction(playerId))
            : null;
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
        if (!useDialog) {
            return false;
        }
        if (!captcha.verified(playerId)) {
            sendCaptcha(player);
            return true;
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
        if (player != null && requiresCaptcha(playerId)) {
            sendCaptcha(player);
        }
    }

    private void handleCommand(UUID playerId, List<String> args) {
        OnlinePlayer player = player(playerId);
        if (player == null || !onAuthServer(player) || auth.isAuthenticated(playerId)) {
            return;
        }
        if (args.size() == 1 && "open".equalsIgnoreCase(args.get(0))) {
            show(playerId, auth.status(playerId), protocols.getOrDefault(playerId, Integer.MAX_VALUE));
            return;
        }
        if (args.size() != 2 || !"captcha".equalsIgnoreCase(args.get(0))) {
            return;
        }
        ClickCaptchaService.Result result = captcha.verify(playerId, args.get(1));
        if (result == ClickCaptchaService.Result.SUCCESS) {
            player.sendMessage(renderer.render("captcha.success"));
            show(playerId, auth.status(playerId), protocols.getOrDefault(playerId, Integer.MAX_VALUE));
            return;
        }
        String key = switch (result) {
            case INVALID -> "captcha.invalid";
            case EXPIRED -> "captcha.expired";
            case LOCKED -> "captcha.locked";
            default -> "captcha.invalid";
        };
        player.sendMessage(renderer.render(key));
        if (result != ClickCaptchaService.Result.INVALID) {
            player.sendMessage(
                renderer.render("captcha.retry")
                    .clickEvent(ClickEvent.runCommand(UI_COMMAND + " open"))
            );
        }
    }

    public void clear(UUID playerId) {
        DialogHandle handle = dialogs.remove(playerId);
        if (handle != null) {
            handle.close();
        }
    }

    public void clearSession(UUID playerId) {
        Session removed = sessions.remove(playerId);
        Submission submission = submissions.get(playerId);
        if (submission != null && submission.session == removed && submissions.remove(playerId, submission)) {
            if (submission.feedback != null) {
                submission.feedback.close();
            }
        }
        captcha.clear(playerId);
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
        try {
            commandRegistration.close();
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
            renderer.render(register ? "dialog.register.title" : "dialog.login.title"),
            renderer.render(register ? "dialog.register.description" : "dialog.login.description"),
            notice,
            renderer.render(register ? "dialog.register.password" : "dialog.login.password"),
            register ? renderer.render("dialog.register.repeat") : null,
            renderer.render(register ? "dialog.register.button" : "dialog.login.button")
        );
        var form = AuthDialogFormFactory.create(
            register ? AuthDialogFormFactory.Mode.REGISTER : AuthDialogFormFactory.Mode.LOGIN,
            features.repeatPasswordWhenRegister(),
            maxPasswordLength,
            content,
            credentials -> submit(player.getUniqueId(), command, credentials, session),
            () -> closeWithError(player.getUniqueId(), messages.text("operation-error"))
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
            closeWithError(playerId, messages.text("operation-error"));
            return;
        }
        if (auth.isAuthenticated(playerId)) {
            player.sendMessage(renderer.render("auth.success"));
            return;
        }
        if (!captcha.verified(playerId)) {
            sendCaptcha(player);
            return;
        }
        Submission submission = new Submission(session, command, startProcessing(player));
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
            new AuthCommandRequest(
                playerId,
                AudienceExtensions.name(player),
                command,
                arguments,
                permission -> AudienceExtensions.hasPermission(player, permission)
            )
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
                closeWithError(playerId, messages.text("operation-error"));
            }
        };
        OnlinePlayer current = player(playerId);
        if (current == null) {
            completion.run();
            return;
        }
        try {
            Duration remaining = submission.feedback != null
                ? submission.feedback.remaining(processingTitle.timings().minimumDisplay())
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
                completeProcessing(player, submission, false, messages.text("operation-error"));
                logger.debug("Delivering operation-error to " + playerId);
                closeWithError(playerId, messages.text("operation-error"));
            } else if (auth.isAuthenticated(playerId)) {
                clear(playerId);
                String success = (output == null || output.isEmpty()) ? messages.text("auth.success") : output.get(0);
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
            closeWithError(playerId, messages.text("operation-error"));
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
        if (features.dialogs().reopenOnFailure()) {
            showNotice(playerId, error);
            return;
        }
        player.sendMessage(renderer.render("dialog.error", Map.of("error", visibleText(error))));
    }

    private void sendCaptcha(OnlinePlayer player) {
        ClickCaptchaService.Challenge challenge = captcha.issue(player.getUniqueId());
        player.sendMessage(renderer.render("captcha.prompt", Map.of("answer", challenge.answer())));
        Component options = Component.empty();
        for (ClickCaptchaService.Option option : challenge.options()) {
            options = options.append(
                renderer.render("captcha.option", Map.of("value", option.label()))
                    .clickEvent(ClickEvent.runCommand(UI_COMMAND + " captcha " + option.token()))
                    .hoverEvent(HoverEvent.showText(renderer.render("captcha.hover")))
            ).append(Component.space());
        }
        player.sendMessage(options);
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

    private ProcessingFeedback startProcessing(OnlinePlayer player) {
        if (!processingTitle.enabled()) {
            return null;
        }
        List<String> frames = ProcessingTitleAnimation.generateFrames(
            messages.text("title.processing"),
            processingTitle.animation()
        );
        if (frames.isEmpty()) {
            return null;
        }
        ProcessingTitleSettings.Timings timings = processingTitle.timings();
        TitleHandle title = platform.getDisplay().title(
            player.getUniqueId(),
            PROCESSING_TITLE_ID,
            new TitleOptions(
                frames.get(0),
                messages.text("subtitle.processing"),
                timings.fadeIn(),
                timings.stay(),
                timings.fadeOut(),
                Duration.ZERO,
                Duration.ZERO
            )
        );
        if (frames.size() == 1) {
            return new ProcessingFeedback(title, null);
        }
        AtomicInteger frame = new AtomicInteger(0);
        TaskHandle animation = schedule(
            player,
            timings.frameInterval(),
            timings.frameInterval(),
            () -> {
                int next = frame.updateAndGet(current -> (current + 1) % frames.size());
                title.title(frames.get(next));
            }
        );
        return new ProcessingFeedback(title, animation);
    }

    private void completeProcessing(OnlinePlayer player, Submission submission, boolean success, String detail) {
        ProcessingFeedback feedback = submission.feedback;
        if (feedback == null) {
            return;
        }
        feedback.release();
        ProcessingTitleSettings.Timings timings = processingTitle.timings();
        String titleKey = success
            ? ("register".equals(submission.command) ? "title.register.success" : "title.login.success")
            : "title.error";
        String subtitleKey = success
            ? ("register".equals(submission.command) ? "subtitle.register.success" : "subtitle.login.success")
            : "subtitle.error";
        String subtitle = success
            ? messages.text(subtitleKey)
            : messages.text(subtitleKey, Map.of("error", visibleText(detail)));
        platform.getDisplay().title(
            player.getUniqueId(),
            PROCESSING_TITLE_ID,
            new TitleOptions(
                messages.text(titleKey),
                subtitle,
                timings.resultFadeIn(),
                timings.resultDisplay(),
                timings.resultFadeOut(),
                Duration.ZERO,
                timings.resultFadeIn().plus(timings.resultDisplay()).plus(timings.resultFadeOut())
            )
        );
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
        private final TaskHandle animation;
        private final long startedAtNanos;

        private ProcessingFeedback(TitleHandle title, TaskHandle animation) {
            this.title = title;
            this.animation = animation;
            this.startedAtNanos = System.nanoTime();
        }

        private Duration remaining(Duration minimum) {
            long elapsedNanos = Math.max(0L, System.nanoTime() - startedAtNanos);
            Duration elapsed = Duration.ofNanos(elapsedNanos);
            Duration left = minimum.minus(elapsed);
            return left.isNegative() ? Duration.ZERO : left;
        }

        private void release() {
            if (animation != null) {
                animation.cancel();
            }
            title.release();
        }

        private void close() {
            if (animation != null) {
                animation.cancel();
            }
            title.close();
        }
    }
}
