package ru.privatenull.pnauth.display;

import ru.privatenull.pnauth.display.handle.DisplayHandle;
import ru.privatenull.pnauth.display.handle.ActionBarHandle;
import ru.privatenull.pnauth.display.handle.TitleHandle;
import ru.privatenull.pnauth.display.handle.BossBarHandle;
import ru.privatenull.pnauth.display.model.ActionBarOptions;
import ru.privatenull.pnauth.display.model.TitleOptions;
import ru.privatenull.pnauth.display.model.BossBarOptions;
import ru.privatenull.pnauth.display.model.BossBarColor;
import ru.privatenull.pnauth.display.model.BossBarOverlay;
import ru.privatenull.pnauth.display.model.Easing;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.pnfolder.pnlibrary.api.audience.Audiences;
import org.pnfolder.pnlibrary.api.audience.OnlinePlayer;
import org.pnfolder.pnlibrary.api.tasks.TaskHandle;
import org.pnfolder.pnlibrary.api.tasks.TaskScope;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution;
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec;
import ru.privatenull.pnauth.message.render.MessageComponents;
import ru.privatenull.pnauth.message.MessageFormat;
import ru.privatenull.pnauth.platform.PlayerResourceKey;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

public class AuthDisplay implements PlayerDisplay, AutoCloseable {
    private final Audiences audiences;
    private final TaskScope tasks;
    private final boolean entityTasks;
    private final MessageFormat format;
    private final Function<UUID, Object> taskTarget;

    private final ConcurrentHashMap<PlayerResourceKey, Action> actions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<PlayerResourceKey, Titles> titles = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<PlayerResourceKey, Boss> bosses = new ConcurrentHashMap<>();

    public AuthDisplay(
        Audiences audiences,
        TaskScope tasks,
        boolean entityTasks,
        MessageFormat format
    ) {
        this(audiences, tasks, entityTasks, format, id -> null);
    }

    public AuthDisplay(
        Audiences audiences,
        TaskScope tasks,
        boolean entityTasks,
        MessageFormat format,
        Function<UUID, Object> taskTarget
    ) {
        this.audiences = Objects.requireNonNull(audiences, "audiences");
        this.tasks = Objects.requireNonNull(tasks, "tasks");
        this.entityTasks = entityTasks;
        this.format = Objects.requireNonNull(format, "format");
        this.taskTarget = taskTarget != null ? taskTarget : id -> null;
    }

    @Override
    public ActionBarHandle actionBar(UUID playerId, String displayId, ActionBarOptions options) {
        PlayerResourceKey key = new PlayerResourceKey(playerId, displayId);
        Action handle = actions.computeIfAbsent(key, ignored -> new Action(key, options));
        handle.applyOptions(options);
        return handle;
    }

    @Override
    public TitleHandle title(UUID playerId, String displayId, TitleOptions options) {
        PlayerResourceKey key = new PlayerResourceKey(playerId, displayId);
        Titles handle = titles.computeIfAbsent(key, ignored -> new Titles(key, options));
        handle.applyOptions(options);
        return handle;
    }

    @Override
    public BossBarHandle bossBar(UUID playerId, String displayId, BossBarOptions options) {
        PlayerResourceKey key = new PlayerResourceKey(playerId, displayId);
        Boss handle = bosses.computeIfAbsent(key, ignored -> new Boss(key, options));
        handle.applyOptions(options);
        return handle;
    }

    @Override
    public Optional<ActionBarHandle> findActionBar(UUID playerId, String displayId) {
        return Optional.ofNullable(actions.get(new PlayerResourceKey(playerId, displayId)));
    }

    @Override
    public Optional<TitleHandle> findTitle(UUID playerId, String displayId) {
        return Optional.ofNullable(titles.get(new PlayerResourceKey(playerId, displayId)));
    }

    @Override
    public Optional<BossBarHandle> findBossBar(UUID playerId, String displayId) {
        return Optional.ofNullable(bosses.get(new PlayerResourceKey(playerId, displayId)));
    }

    @Override
    public boolean removeActionBar(UUID playerId, String displayId) {
        Action removed = actions.remove(new PlayerResourceKey(playerId, displayId));
        if (removed != null) {
            removed.close();
            return true;
        }
        return false;
    }

    @Override
    public boolean removeTitle(UUID playerId, String displayId) {
        Titles removed = titles.remove(new PlayerResourceKey(playerId, displayId));
        if (removed != null) {
            removed.close();
            return true;
        }
        return false;
    }

    @Override
    public boolean removeBossBar(UUID playerId, String displayId) {
        Boss removed = bosses.remove(new PlayerResourceKey(playerId, displayId));
        if (removed != null) {
            removed.close();
            return true;
        }
        return false;
    }

    @Override
    public void clear(UUID playerId) {
        for (PlayerResourceKey key : List.copyOf(actions.keySet())) {
            if (key.playerId().equals(playerId)) {
                removeActionBar(key.playerId(), key.resourceId());
            }
        }
        for (PlayerResourceKey key : List.copyOf(titles.keySet())) {
            if (key.playerId().equals(playerId)) {
                removeTitle(key.playerId(), key.resourceId());
            }
        }
        for (PlayerResourceKey key : List.copyOf(bosses.keySet())) {
            if (key.playerId().equals(playerId)) {
                removeBossBar(key.playerId(), key.resourceId());
            }
        }
    }

    @Override
    public void close() {
        for (Action action : List.copyOf(actions.values())) {
            action.close();
        }
        for (Titles title : List.copyOf(titles.values())) {
            title.close();
        }
        for (Boss boss : List.copyOf(bosses.values())) {
            boss.close();
        }
    }

    private abstract class Base implements DisplayHandle {
        protected final PlayerResourceKey key;
        protected final UUID playerId;
        protected volatile boolean isCompletedActive = true;
        protected volatile boolean isCompletedPaused = false;
        protected volatile TaskHandle expiry;

        protected Base(PlayerResourceKey key, Duration lifetime) {
            this.key = key;
            this.playerId = key.playerId();
            lifetime(lifetime != null ? lifetime : Duration.ZERO);
        }

        @Override
        public UUID playerId() {
            return playerId;
        }

        @Override
        public String displayId() {
            return key.resourceId();
        }

        @Override
        public boolean active() {
            return isCompletedActive;
        }

        @Override
        public boolean paused() {
            return isCompletedPaused;
        }

        @Override
        public void pause() {
            isCompletedPaused = true;
        }

        @Override
        public void resume() {
            if (isCompletedActive) {
                isCompletedPaused = false;
            }
        }

        @Override
        public synchronized void lifetime(Duration lifetime) {
            cancel(expiry);
            Duration d = valid(lifetime);
            if (!d.isZero()) {
                expiry = schedule(this::close, d.toMillis(), TimeUnit.MILLISECONDS);
            }
        }

        protected OnlinePlayer player() {
            return audiences.player(playerId);
        }

        protected TaskHandle schedule(Runnable action, long delay, TimeUnit unit) {
            return scheduleTask(action, Duration.ofNanos(unit.toNanos(delay)), null);
        }

        protected TaskHandle scheduleAtFixedRate(Runnable action, long delay, long period, TimeUnit unit) {
            return scheduleTask(action, Duration.ofNanos(unit.toNanos(delay)), Duration.ofNanos(unit.toNanos(period)));
        }

        private TaskHandle scheduleTask(Runnable action, Duration delay, Duration interval) {
            Object target = taskTarget.apply(playerId);
            TaskExecution execution = (entityTasks && target != null) ? TaskExecution.entity(target) : TaskExecution.global();
            return tasks.schedule(
                TaskSpec.builder()
                    .execution(execution)
                    .delay(delay)
                    .interval(interval)
                    .action(ctx -> action.run())
                    .build()
            );
        }

        protected void cancel(TaskHandle task) {
            if (task != null) {
                task.cancel();
            }
        }
    }

    private final class Action extends Base implements ActionBarHandle {
        private volatile String valueText;
        private volatile Duration interval;
        private volatile TaskHandle refresh;

        private Action(PlayerResourceKey key, ActionBarOptions o) {
            super(key, o.lifetime());
            this.valueText = o.text();
            this.interval = valid(o.refreshInterval());
            sendNow();
            reschedule();
        }

        private void applyOptions(ActionBarOptions o) {
            text(o.text());
            refreshInterval(o.refreshInterval());
            lifetime(o.lifetime());
        }

        @Override
        public void text(String text) {
            valueText = text;
            sendNow();
        }

        @Override
        public synchronized void refreshInterval(Duration interval) {
            this.interval = valid(interval);
            reschedule();
        }

        private synchronized void reschedule() {
            cancel(refresh);
            if (isCompletedActive && !interval.isZero()) {
                refresh = scheduleAtFixedRate(
                    this::sendNow,
                    interval.toMillis(),
                    interval.toMillis(),
                    TimeUnit.MILLISECONDS
                );
            }
        }

        @Override
        public void sendNow() {
            OnlinePlayer p = player();
            if (isCompletedActive && !isCompletedPaused && p != null) {
                p.sendActionBar(MessageComponents.deserialize(valueText, format));
            }
        }

        @Override
        public synchronized void close() {
            if (!isCompletedActive) {
                return;
            }
            isCompletedActive = false;
            actions.remove(key, this);
            cancel(refresh);
            cancel(expiry);
            OnlinePlayer p = player();
            if (p != null) {
                p.sendActionBar(Component.empty());
            }
        }
    }

    private final class Titles extends Base implements TitleHandle {
        private volatile String valueTitle;
        private volatile String valueSubtitle;
        private volatile Duration fadeIn;
        private volatile Duration stay;
        private volatile Duration fadeOut;
        private volatile Duration repeat;
        private volatile TaskHandle refresh;

        private Titles(PlayerResourceKey key, TitleOptions o) {
            super(key, o.lifetime());
            this.valueTitle = o.title();
            this.valueSubtitle = o.subtitle();
            this.fadeIn = valid(o.fadeIn());
            this.stay = valid(o.stay());
            this.fadeOut = valid(o.fadeOut());
            this.repeat = valid(o.repeatInterval());
            showNow();
            reschedule();
        }

        private void applyOptions(TitleOptions o) {
            valueTitle = o.title();
            valueSubtitle = o.subtitle();
            timings(o.fadeIn(), o.stay(), o.fadeOut());
            repeatInterval(o.repeatInterval());
            lifetime(o.lifetime());
            showNow();
        }

        @Override
        public synchronized void title(String title) {
            valueTitle = title;
            showNow();
        }

        @Override
        public synchronized void subtitle(String subtitle) {
            valueSubtitle = subtitle;
            showNow();
        }

        @Override
        public synchronized void timings(Duration fadeIn, Duration stay, Duration fadeOut) {
            this.fadeIn = valid(fadeIn);
            this.stay = valid(stay);
            this.fadeOut = valid(fadeOut);
        }

        @Override
        public synchronized void repeatInterval(Duration interval) {
            repeat = valid(interval);
            reschedule();
        }

        private synchronized void reschedule() {
            cancel(refresh);
            if (isCompletedActive && !repeat.isZero()) {
                refresh = scheduleAtFixedRate(
                    this::showNow,
                    repeat.toMillis(),
                    repeat.toMillis(),
                    TimeUnit.MILLISECONDS
                );
            }
        }

        @Override
        public synchronized void showNow() {
            OnlinePlayer p = player();
            if (isCompletedActive && !isCompletedPaused && p != null) {
                p.showTitle(
                    Title.title(
                        MessageComponents.deserialize(valueTitle, format),
                        MessageComponents.deserialize(valueSubtitle, format),
                        Title.Times.times(fadeIn, stay, fadeOut)
                    )
                );
            }
        }

        @Override
        public void clear() {
            OnlinePlayer p = player();
            if (p != null) {
                p.clearTitle();
            }
        }

        @Override
        public synchronized void release() {
            if (!isCompletedActive) {
                return;
            }
            isCompletedActive = false;
            titles.remove(key, this);
            cancel(refresh);
            cancel(expiry);
        }

        @Override
        public synchronized void close() {
            if (!isCompletedActive) {
                return;
            }
            release();
            clear();
        }
    }

    private final class Boss extends Base implements BossBarHandle {
        private final BossBar bar;
        private volatile String valueText;
        private volatile float progress;
        private volatile TaskHandle animation;
        private volatile OnlinePlayer subscribedPlayer;

        private Boss(PlayerResourceKey key, BossBarOptions o) {
            super(key, o.lifetime());
            this.bar = BossBar.bossBar(
                MessageComponents.deserialize(o.text(), format),
                clamp(o.progress()),
                colorOf(o.color()),
                overlayOf(o.overlay())
            );
            this.valueText = o.text();
            this.progress = clamp(o.progress());
            properties(o.darkenScreen(), o.playBossMusic(), o.createWorldFog());
            showNow();
        }

        private void applyOptions(BossBarOptions o) {
            text(o.text());
            progress(o.progress());
            color(o.color());
            overlay(o.overlay());
            properties(o.darkenScreen(), o.playBossMusic(), o.createWorldFog());
            lifetime(o.lifetime());
        }

        @Override
        public void text(String text) {
            valueText = text;
            bar.name(MessageComponents.deserialize(valueText, format));
        }

        @Override
        public void progress(float progress) {
            this.progress = clamp(progress);
            bar.progress(this.progress);
        }

        @Override
        public void color(BossBarColor color) {
            bar.color(colorOf(color));
        }

        @Override
        public void overlay(BossBarOverlay overlay) {
            bar.overlay(overlayOf(overlay));
        }

        @Override
        public void properties(boolean darkenScreen, boolean playBossMusic, boolean createWorldFog) {
            Set<BossBar.Flag> flags = EnumSet.noneOf(BossBar.Flag.class);
            if (darkenScreen) {
                flags.add(BossBar.Flag.DARKEN_SCREEN);
            }
            if (playBossMusic) {
                flags.add(BossBar.Flag.PLAY_BOSS_MUSIC);
            }
            if (createWorldFog) {
                flags.add(BossBar.Flag.CREATE_WORLD_FOG);
            }
            bar.flags(flags);
        }

        @Override
        public synchronized void animateProgress(float target, Duration duration, Easing easing) {
            cancel(animation);
            float start = progress;
            float end = clamp(target);
            int steps = Math.max(1, (int) (valid(duration).toMillis() / 50L));
            AtomicInteger step = new AtomicInteger();
            Easing curve = easing;
            animation = scheduleAtFixedRate(() -> {
                if (paused()) {
                    return;
                }
                float ratio = Math.min(1F, step.incrementAndGet() / (float) steps);
                progress(start + (end - start) * curve.apply(ratio));
                if (ratio >= 1F) {
                    cancel(animation);
                }
            }, 0L, 50L, TimeUnit.MILLISECONDS);
        }

        @Override
        public void pause() {
            if (!isCompletedActive || isCompletedPaused) {
                return;
            }
            super.pause();
            OnlinePlayer current = subscribedPlayer;
            if (current != null) {
                current.hideBossBar(bar);
            }
        }

        @Override
        public void resume() {
            if (!isCompletedActive || !isCompletedPaused) {
                return;
            }
            super.resume();
            showNow();
        }

        private synchronized void showNow() {
            OnlinePlayer p = player();
            if (isCompletedActive && !isCompletedPaused && p != null) {
                if (!Objects.equals(subscribedPlayer, p)) {
                    if (subscribedPlayer != null) {
                        subscribedPlayer.hideBossBar(bar);
                    }
                    subscribedPlayer = p;
                }
                p.showBossBar(bar);
            }
        }

        @Override
        public synchronized void close() {
            if (!isCompletedActive) {
                return;
            }
            isCompletedActive = false;
            bosses.remove(key, this);
            cancel(animation);
            cancel(expiry);
            OnlinePlayer current = subscribedPlayer;
            if (current != null) {
                current.hideBossBar(bar);
            }
            subscribedPlayer = null;
        }
    }

    private static Duration valid(Duration value) {
        return (value == null || value.isNegative()) ? Duration.ZERO : value;
    }

    private static float clamp(float value) {
        if (value < 0F) {
            return 0F;
        }
        if (value > 1F) {
            return 1F;
        }
        return value;
    }

    private static BossBar.Color colorOf(BossBarColor color) {
        BossBarColor selected = color != null ? color : BossBarColor.PURPLE;
        return switch (selected) {
            case PINK -> BossBar.Color.PINK;
            case BLUE -> BossBar.Color.BLUE;
            case RED -> BossBar.Color.RED;
            case GREEN -> BossBar.Color.GREEN;
            case YELLOW -> BossBar.Color.YELLOW;
            case PURPLE -> BossBar.Color.PURPLE;
            case WHITE -> BossBar.Color.WHITE;
        };
    }

    private static BossBar.Overlay overlayOf(BossBarOverlay overlay) {
        BossBarOverlay selected = overlay != null ? overlay : BossBarOverlay.PROGRESS;
        return switch (selected) {
            case PROGRESS -> BossBar.Overlay.PROGRESS;
            case NOTCHED_6 -> BossBar.Overlay.NOTCHED_6;
            case NOTCHED_10 -> BossBar.Overlay.NOTCHED_10;
            case NOTCHED_12 -> BossBar.Overlay.NOTCHED_12;
            case NOTCHED_20 -> BossBar.Overlay.NOTCHED_20;
        };
    }
}
