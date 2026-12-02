package ru.privatenull.pnauth.hub.client

import ru.privatenull.pnauth.cluster.ClusterEvent
import java.time.Instant
import java.util.UUID

class HubEventBatch {
    var events: List<HubEventWire> = emptyList()
    var lastSequence: Long = 0
}
