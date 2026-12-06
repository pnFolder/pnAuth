package ru.privatenull.pnauth.command;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;
import ru.privatenull.pnauth.api.AuthApi;
import ru.privatenull.pnauth.api.AuthUser;
import ru.privatenull.pnauth.config.Config;
import ru.privatenull.pnauth.event.UserQuitEvent;
import ru.privatenull.pnauth.display.PlayerDisplay;
import ru.privatenull.pnauth.display.handle.BossBarHandle;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import ru.privatenull.pnauth.display.model.Easing;
import ru.privatenull.pnauth.platform.AuthEnvironment;
import ru.privatenull.pnauth.config.PnAuthYamlConfig;
import ru.privatenull.pnauth.config.files.LoginMethodsFile;
import ru.privatenull.pnauth.flow.OfferHold;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.verification.bot.GameLink;

/**
 * Необязательный шаг регистрации (login/2fa.yml → totp.offer): после пароля игрок остаётся на экране регистрации
 * и выбирает защиту — привязку мессенджера или код из приложения — либо пропускает. Решил, пропустил или вышло
 * время, и ему показывается итоговая карточка, а прокси переводит его на сервер.
 */
public final class SecurityOffer {
    /** Как ждать: нужно, чтобы тест не спал по-настоящему. */
    public interface Later {
        void later(Duration delay, Runnable task);
    }

    /** {@code token} один на весь показ: опрос от прошлого захода игрока с тем же UUID сам прекращается. */
    private record Pending(String player, String password, long until, long total, boolean started, Object token) {
    }

    /** Раз в секунду: полоса показывает секунды; привязку проверяем через раз. */
    private static final Duration POLL = Duration.ofSeconds(1);
    private static final String BAR_ID = "pnauth:offer";

    private final AuthApi api;
    private final AuthMessages messages;
    private final LinkCommand links;
    private final PnAuthYamlConfig files;
    private final Later later;
    private final LongSupplier clock;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();
    private volatile BiConsumer<UUID, String> sender = (id, text) -> { };

    SecurityOffer(AuthApi api, AuthMessages messages, LinkCommand links, PnAuthYamlConfig files, Later later, LongSupplier clock) {
        this.api = api;
        this.messages = messages;
        this.links = links;
        this.files = files;
        this.later = later;
        this.clock = clock;
        if (api.events() != null) {
            api.events().subscribe(UserQuitEvent.class, event -> quit(event.uniqueId()));
        }
    }

    static Later realTime() {
        return (delay, task) -> CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS).execute(task);
    }

    /** Как отправить игроку готовое сообщение позже, когда команда уже ответила. */
    public void sender(BiConsumer<UUID, String> value) {
        this.sender = value;
    }

    private LoginMethodsFile.Offer settings() {
        return files.methods.TOTP.OFFER;
    }

    /** Что сейчас можно предложить: id способа и его название. Только включённое на сервере. */
    Map<String, String> methods() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String id : settings().METHODS) {
            if ("totp".equals(id)) {
                if (files.methods.TOTP.ENABLED) {
                    result.put(id, id);
                }
            } else if (links.bots().get(id) != null) {
                result.put(id, links.bots().get(id).displayName());
            }
        }
        return result;
    }

    boolean wanted() {
        return "register".equals(settings().MODE) && !methods().isEmpty();
    }

    /** Перед регистрацией: если шаг нужен, переход на сервер откладывается. */
    boolean hold(UUID playerId) {
        if (!wanted()) {
            return false;
        }
        OfferHold.begin(playerId);
        return true;
    }

    /** Регистрация не удалась: игрока больше не держим. */
    void cancel(UUID playerId) {
        pending.remove(playerId);
        OfferHold.cancel(playerId);
    }

    /** После успешной регистрации: карточка с предложением. {@code null} — показать нечего, игрок идёт дальше. */
    String begin(UUID playerId, String player, String password) {
        long until = clock.getAsLong() + settings().WAIT.toMillis();
        String card = messages.steps().offer(playerId, player, methods(), left(settings().WAIT.toMillis()));
        if (card == null) {
            OfferHold.end(playerId);
            return null;
        }
        // Старая полоса от прошлого захода привязана к прежнему подключению и новому игроку не показалась бы.
        removeBar(playerId);
        Object token = new Object();
        pending.put(playerId, new Pending(player, password, until, settings().WAIT.toMillis(), false, token));
        bar(playerId, pending.get(playerId));
        later.later(POLL, () -> poll(playerId, token));
        return card;
    }

    /**
     * Игрок начал подключать защиту (нажал Telegram или /2fa): ему дают больше времени, и не переводим, пока
     * он не подключит или не откажется. Кнопка «пропустить» приходит ещё раз: карточка уже уехала вверх.
     */
    void started(UUID playerId) {
        Pending now = pending.get(playerId);
        if (now == null || now.started()) {
            return;
        }
        long until = clock.getAsLong() + settings().LINK_WAIT.toMillis();
        Pending linking = new Pending(now.player(), now.password(), until, settings().LINK_WAIT.toMillis(), true, now.token());
        if (pending.replace(playerId, now, linking)) {
            bar(playerId, linking);
            later.later(Duration.ofMillis(1500), () -> remind(playerId));
        }
    }

    private void remind(UUID playerId) {
        Pending now = pending.get(playerId);
        if (now != null) {
            String skip = messages.text(Config.TEXTS.LOGIN.STEPS.OFFER.SKIP, Map.of());
            sender.accept(playerId, "\n" + messages.text(Config.TEXTS.LOGIN.STEPS.OFFER.WAITING,
                Map.of("time", left(now.until() - clock.getAsLong()))).replace("{skip}", skip));
        }
    }

    /** Игрок вышел, не дождавшись конца: ничего не держим и полосу убираем. */
    void quit(UUID playerId) {
        pending.remove(playerId);
        OfferHold.cancel(playerId);
        removeBar(playerId);
    }

    private void removeBar(UUID playerId) {
        PlayerDisplay display = display();
        if (display != null) {
            display.removeBossBar(playerId, BAR_ID);
        }
    }

    /** Игрок нажал «пропустить». */
    public void skip(UUID playerId) {
        finish(playerId);
    }

    public boolean waiting(UUID playerId) {
        return pending.containsKey(playerId);
    }

    /** Полоса над хотбаром: сколько ещё ждём; между опросами плавно убывает. */
    private void bar(UUID playerId, Pending now) {
        PlayerDisplay display = display();
        if (display == null || !settings().BOSSBAR) {
            return;
        }
        long rest = Math.max(0, now.until() - clock.getAsLong());
        String text = messages.text(now.started() ? Config.TEXTS.LOGIN.STEPS.OFFER.BAR_LINKING : Config.TEXTS.LOGIN.STEPS.OFFER.BAR,
            Map.of("time", left(rest)));
        float progress = now.total() <= 0 ? 0F : (float) rest / now.total();
        BossBarColor color = settings().barColor(now.started());
        BossBarHandle handle = display.findBossBar(playerId, BAR_ID).orElse(null);
        if (handle == null) {
            display.bossBar(playerId, BAR_ID, new BossBarOptions(text, progress, color, settings().barOverlay(),
                false, false, false, Duration.ZERO));
            return;
        }
        handle.text(text);
        handle.color(color);
        float target = Math.max(0F, progress - (float) POLL.toMillis() / Math.max(1, now.total()));
        handle.animateProgress(target, POLL, Easing.LINEAR);
    }

    private PlayerDisplay display() {
        AuthEnvironment environment = api.platform();
        return environment != null ? environment.getDisplay() : null;
    }

    private String left(long millis) {
        return messages.formats().duration(Math.max(1, Math.round(millis / 1000.0)));
    }

    private void poll(UUID playerId, Object token) {
        Pending now = pending.get(playerId);
        if (now == null || now.token() != token) {
            return;
        }
        if (clock.getAsLong() >= now.until()) {
            finish(playerId);
            return;
        }
        bar(playerId, now);
        if (clock.getAsLong() / 1000 % 2 != 0) {
            later.later(POLL, () -> poll(playerId, token));
            return;
        }
        secured(playerId).whenComplete((yes, error) -> {
            if (Boolean.TRUE.equals(yes)) {
                finish(playerId);
            } else {
                later.later(POLL, () -> poll(playerId, token));
            }
        });
    }

    /** Подключена ли теперь хоть какая-то защита: код из приложения или привязанный мессенджер. */
    private CompletionStage<Boolean> secured(UUID playerId) {
        if (api.user(playerId).map(AuthUser::totpEnabled).orElse(false)) {
            return CompletableFuture.completedFuture(true);
        }
        if (api.verification() == null) {
            return CompletableFuture.completedFuture(false);
        }
        return api.verification().bindings(playerId).thenApply(found -> !found.isEmpty()).exceptionally(error -> false);
    }

    private void finish(UUID playerId) {
        Pending done = pending.remove(playerId);
        if (done == null) {
            return;
        }
        removeBar(playerId);
        String card = messages.steps().done(done.password(), done.player(), playerId);
        if (card != null) {
            sender.accept(playerId, card);
        }
        OfferHold.end(playerId);
    }
}
