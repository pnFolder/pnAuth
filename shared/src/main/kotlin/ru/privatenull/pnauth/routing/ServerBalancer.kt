package ru.privatenull.pnauth.routing

import org.pnfolder.pnlibrary.api.network.NetworkProxy
import java.util.Optional

/** Strategy for selecting the target server among multiple candidates. */
interface ServerBalancer {
    fun selectServer(targets: List<String>, proxy: NetworkProxy?): Optional<String>
}
