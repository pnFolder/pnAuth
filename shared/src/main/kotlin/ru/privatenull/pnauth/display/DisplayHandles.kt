package ru.privatenull.pnauth.display

import java.time.Duration
import java.util.Optional
import java.util.UUID

/** A mutable, server-owned UI element with a stable identity for one player. */
interface DisplayHandle : AutoCloseable {
    fun playerId(): UUID
    fun displayId(): String
    fun active(): Boolean
    fun paused(): Boolean
    fun pause()
    fun resume()
    fun lifetime(lifetime: Duration)
    override fun close()
}

/** Controls a persistent action bar. */
interface ActionBarHandle : DisplayHandle {
    fun text(text: String)
    fun refreshInterval(interval: Duration)
    fun sendNow()
}

/** Controls a title/subtitle presentation. */
interface TitleHandle : DisplayHandle {
    fun title(title: String)
    fun subtitle(subtitle: String)
    fun timings(fadeIn: Duration, stay: Duration, fadeOut: Duration)
    fun repeatInterval(interval: Duration)
    fun showNow()
    fun clear()

    /** Releases the server-side handle without sending a clear packet. */
    fun release()
}

/** Controls a persistent boss bar. */
interface BossBarHandle : DisplayHandle {
    fun text(text: String)
    fun progress(progress: Float)
    fun color(color: BossBarColor)
    fun overlay(overlay: BossBarOverlay)
    fun properties(darkenScreen: Boolean, playBossMusic: Boolean, createWorldFog: Boolean)
    fun animateProgress(target: Float, duration: Duration, easing: Easing)
}
