package ru.privatenull.pnauth.display

import java.time.Duration
import java.util.Optional
import java.util.UUID

class ActionBarOptions(text: String?, refreshInterval: Duration?, lifetime: Duration?) {
    private val valueText = text ?: ""
    private val valueRefreshInterval = valid(refreshInterval)
    private val valueLifetime = valid(lifetime)
    fun text(): String = valueText
    fun refreshInterval(): Duration = valueRefreshInterval
    fun lifetime(): Duration = valueLifetime
    companion object {
        @JvmStatic fun once(text: String?): ActionBarOptions = ActionBarOptions(text, Duration.ZERO, Duration.ZERO)
    }
}

class TitleOptions(title: String?, subtitle: String?, fadeIn: Duration?, stay: Duration?, fadeOut: Duration?, repeatInterval: Duration?, lifetime: Duration?) {
    private val valueTitle = title ?: ""
    private val valueSubtitle = subtitle ?: ""
    private val valueFadeIn = valid(fadeIn)
    private val valueStay = valid(stay)
    private val valueFadeOut = valid(fadeOut)
    private val valueRepeatInterval = valid(repeatInterval)
    private val valueLifetime = valid(lifetime)
    fun title(): String = valueTitle
    fun subtitle(): String = valueSubtitle
    fun fadeIn(): Duration = valueFadeIn
    fun stay(): Duration = valueStay
    fun fadeOut(): Duration = valueFadeOut
    fun repeatInterval(): Duration = valueRepeatInterval
    fun lifetime(): Duration = valueLifetime
}

class BossBarOptions(
    text: String?,
    progress: Float,
    color: BossBarColor?,
    overlay: BossBarOverlay?,
    darkenScreen: Boolean,
    playBossMusic: Boolean,
    createWorldFog: Boolean,
    lifetime: Duration?,
) {
    private val valueText = text ?: ""
    private val valueProgress = progress.coerceIn(0F, 1F)
    private val valueColor = color ?: BossBarColor.PURPLE
    private val valueOverlay = overlay ?: BossBarOverlay.PROGRESS
    private val valueDarkenScreen = darkenScreen
    private val valuePlayBossMusic = playBossMusic
    private val valueCreateWorldFog = createWorldFog
    private val valueLifetime = valid(lifetime)
    fun text(): String = valueText
    fun progress(): Float = valueProgress
    fun color(): BossBarColor = valueColor
    fun overlay(): BossBarOverlay = valueOverlay
    fun darkenScreen(): Boolean = valueDarkenScreen
    fun playBossMusic(): Boolean = valuePlayBossMusic
    fun createWorldFog(): Boolean = valueCreateWorldFog
    fun lifetime(): Duration = valueLifetime
}

/** Отрицательная или пустая длительность считается нулевой. */
private fun valid(value: Duration?): Duration = if (value == null || value.isNegative) Duration.ZERO else value
