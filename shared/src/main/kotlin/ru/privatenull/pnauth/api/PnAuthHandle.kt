package ru.privatenull.pnauth.api

import org.pnfolder.pnlibrary.api.network.NetworkProxy
import ru.privatenull.pnauth.platform.AuthEnvironment

/**
 * High-level pnAuth access point intended for platform bootstraps.
 *
 * The core API (`AuthApi`) and the generic extension kernel (`ExtensionKernel`) are always available.
 * AuthEnvironment-specific facades may be unavailable depending on where pnAuth is running (proxy vs server).
 */
interface PnAuthHandle : AutoCloseable {
    fun api(): AuthApi

    fun kernel(): ExtensionKernel

    fun platform(): AuthEnvironment?

    fun proxy(): NetworkProxy?
}
