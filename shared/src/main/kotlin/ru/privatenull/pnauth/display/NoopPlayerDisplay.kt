package ru.privatenull.pnauth.display

import java.time.Duration
import java.util.Optional
import java.util.UUID

/** A safe no-op implementation for platforms that cannot render player UI. */
class NoopPlayerDisplay : PlayerDisplay {
    override fun actionBar(playerId: UUID, displayId: String, options: ActionBarOptions): ActionBarHandle = Action(playerId, displayId)
    override fun title(playerId: UUID, displayId: String, options: TitleOptions): TitleHandle = Titles(playerId, displayId)
    override fun bossBar(playerId: UUID, displayId: String, options: BossBarOptions): BossBarHandle = Boss(playerId, displayId)
    override fun findActionBar(playerId: UUID, displayId: String): Optional<ActionBarHandle> = Optional.empty()
    override fun findTitle(playerId: UUID, displayId: String): Optional<TitleHandle> = Optional.empty()
    override fun findBossBar(playerId: UUID, displayId: String): Optional<BossBarHandle> = Optional.empty()
    override fun removeActionBar(playerId: UUID, displayId: String) = false
    override fun removeTitle(playerId: UUID, displayId: String) = false
    override fun removeBossBar(playerId: UUID, displayId: String) = false
    override fun clear(playerId: UUID) = Unit

    private abstract class Base(private val id: UUID, private val name: String) : DisplayHandle {
        private var isActive = true
        private var isPaused = false
        override fun playerId() = id
        override fun displayId() = name
        override fun active() = isActive
        override fun paused() = isPaused
        override fun pause() {
            isPaused = true
        }
        override fun resume() {
            isPaused = false
        }
        override fun lifetime(lifetime: Duration) = Unit
        override fun close() {
            isActive = false
        }
    }
    private class Action(id: UUID, name: String) :
        Base(id, name),
        ActionBarHandle {
        override fun text(text: String) = Unit
        override fun refreshInterval(interval: Duration) = Unit
        override fun sendNow() = Unit
    }
    private class Titles(id: UUID, name: String) :
        Base(id, name),
        TitleHandle {
        override fun title(title: String) = Unit
        override fun subtitle(subtitle: String) = Unit
        override fun timings(fadeIn: Duration, stay: Duration, fadeOut: Duration) = Unit
        override fun repeatInterval(interval: Duration) = Unit
        override fun showNow() = Unit
        override fun clear() = Unit
        override fun release() = Unit
    }
    private class Boss(id: UUID, name: String) :
        Base(id, name),
        BossBarHandle {
        override fun text(text: String) = Unit
        override fun progress(progress: Float) = Unit
        override fun color(color: BossBarColor) = Unit
        override fun overlay(overlay: BossBarOverlay) = Unit
        override fun properties(darkenScreen: Boolean, playBossMusic: Boolean, createWorldFog: Boolean) = Unit
        override fun animateProgress(target: Float, duration: Duration, easing: Easing) = Unit
    }
}
