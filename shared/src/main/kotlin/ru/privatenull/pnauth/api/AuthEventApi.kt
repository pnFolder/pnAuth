package ru.privatenull.pnauth.api

import org.pnfolder.pnlibrary.api.events.bus.EventScope

interface AuthEventApi {
    fun events(): EventScope
}
