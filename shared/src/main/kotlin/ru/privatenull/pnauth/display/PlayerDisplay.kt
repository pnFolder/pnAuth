package ru.privatenull.pnauth.display

import java.time.Duration
import java.util.Optional
import java.util.UUID

/** Creates, updates and removes display elements by a caller-chosen stable identifier. */
interface PlayerDisplay {
    fun actionBar(playerId: UUID, displayId: String, options: ActionBarOptions): ActionBarHandle
    fun title(playerId: UUID, displayId: String, options: TitleOptions): TitleHandle
    fun bossBar(playerId: UUID, displayId: String, options: BossBarOptions): BossBarHandle
    fun findActionBar(playerId: UUID, displayId: String): Optional<ActionBarHandle>
    fun findTitle(playerId: UUID, displayId: String): Optional<TitleHandle>
    fun findBossBar(playerId: UUID, displayId: String): Optional<BossBarHandle>
    fun removeActionBar(playerId: UUID, displayId: String): Boolean
    fun removeTitle(playerId: UUID, displayId: String): Boolean
    fun removeBossBar(playerId: UUID, displayId: String): Boolean
    fun clear(playerId: UUID)

    fun showActionBar(playerId: UUID, options: ActionBarOptions): ActionBarHandle = actionBar(playerId, UUID.randomUUID().toString(), options)
    fun showTitle(playerId: UUID, options: TitleOptions): TitleHandle = title(playerId, UUID.randomUUID().toString(), options)
    fun showBossBar(playerId: UUID, options: BossBarOptions): BossBarHandle = bossBar(playerId, UUID.randomUUID().toString(), options)
}
