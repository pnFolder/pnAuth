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

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** A safe no-op implementation for platforms that cannot render player UI. */
public class NoopPlayerDisplay implements PlayerDisplay {
    @Override
    public ActionBarHandle actionBar(UUID playerId, String displayId, ActionBarOptions options) {
        return new Action(playerId, displayId);
    }

    @Override
    public TitleHandle title(UUID playerId, String displayId, TitleOptions options) {
        return new Titles(playerId, displayId);
    }

    @Override
    public BossBarHandle bossBar(UUID playerId, String displayId, BossBarOptions options) {
        return new Boss(playerId, displayId);
    }

    @Override
    public Optional<ActionBarHandle> findActionBar(UUID playerId, String displayId) {
        return Optional.empty();
    }

    @Override
    public Optional<TitleHandle> findTitle(UUID playerId, String displayId) {
        return Optional.empty();
    }

    @Override
    public Optional<BossBarHandle> findBossBar(UUID playerId, String displayId) {
        return Optional.empty();
    }

    @Override
    public boolean removeActionBar(UUID playerId, String displayId) {
        return false;
    }

    @Override
    public boolean removeTitle(UUID playerId, String displayId) {
        return false;
    }

    @Override
    public boolean removeBossBar(UUID playerId, String displayId) {
        return false;
    }

    @Override
    public void clear(UUID playerId) {
    }

    private abstract static class Base implements DisplayHandle {
        private final UUID id;
        private final String name;
        private boolean isActive = true;
        private boolean isPaused = false;

        protected Base(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public UUID playerId() {
            return id;
        }

        @Override
        public String displayId() {
            return name;
        }

        @Override
        public boolean active() {
            return isActive;
        }

        @Override
        public boolean paused() {
            return isPaused;
        }

        @Override
        public void pause() {
            isPaused = true;
        }

        @Override
        public void resume() {
            isPaused = false;
        }

        @Override
        public void lifetime(Duration lifetime) {
        }

        @Override
        public void close() {
            isActive = false;
        }
    }

    private static final class Action extends Base implements ActionBarHandle {
        private Action(UUID id, String name) {
            super(id, name);
        }

        @Override
        public void text(String text) {
        }

        @Override
        public void refreshInterval(Duration interval) {
        }

        @Override
        public void sendNow() {
        }
    }

    private static final class Titles extends Base implements TitleHandle {
        private Titles(UUID id, String name) {
            super(id, name);
        }

        @Override
        public void title(String title) {
        }

        @Override
        public void subtitle(String subtitle) {
        }

        @Override
        public void timings(Duration fadeIn, Duration stay, Duration fadeOut) {
        }

        @Override
        public void repeatInterval(Duration interval) {
        }

        @Override
        public void showNow() {
        }

        @Override
        public void clear() {
        }

        @Override
        public void release() {
        }
    }

    private static final class Boss extends Base implements BossBarHandle {
        private Boss(UUID id, String name) {
            super(id, name);
        }

        @Override
        public void text(String text) {
        }

        @Override
        public void progress(float progress) {
        }

        @Override
        public void color(BossBarColor color) {
        }

        @Override
        public void overlay(BossBarOverlay overlay) {
        }

        @Override
        public void properties(boolean darkenScreen, boolean playBossMusic, boolean createWorldFog) {
        }

        @Override
        public void animateProgress(float target, Duration duration, Easing easing) {
        }
    }
}
