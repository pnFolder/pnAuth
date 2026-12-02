package ru.privatenull.pnauth.cluster.transport.redis

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.pnfolder.pnlibrary.api.logging.PnLogger
import ru.privatenull.pnauth.cluster.ClusterEvent
import ru.privatenull.pnauth.cluster.transport.ClusterTransport
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.EOFException
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.Consumer
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/** Redis Streams transport с отдельной позицией чтения каждого узла и без credential-данных. */
class RedisClusterTransport(
    redisUri: String,
    private val stream: String,
    private val nodeId: String,
    providedExecutor: ExecutorService? = null,
    private val logger: PnLogger? = null,
) : ClusterTransport {
    private val endpoint = RedisEndpoint.parse(redisUri)
    private val json = ObjectMapper()
    private val listeners = CopyOnWriteArrayList<Consumer<ClusterEvent>>()
    private val running = AtomicBoolean(true)
    private val healthy = AtomicBoolean(false)
    private val executor = providedExecutor ?: Executors.newSingleThreadExecutor { task ->
        Thread(task, "pnauth-cluster-redis-$nodeId").apply { isDaemon = true }
    }

    @Volatile private var lastId = "${System.currentTimeMillis()}-0"

    init {
        executor.execute(::readLoop)
    }

    override fun publish(event: ClusterEvent) {
        require(event.sourceNode == nodeId) { "Cluster event source does not match this node" }
        rejectSensitive(event.attributes)
        RedisRespConnection(endpoint).use { connection ->
            connection.command(
                "XADD", stream, "MAXLEN", "~", "100000", "*",
                "event_id", event.id.toString(), "event_type", event.type.name,
                "source_node", event.sourceNode, "player_id", event.playerId?.toString().orEmpty(),
                "ticket_id", event.ticketId.orEmpty(), "occurred_at", event.occurredAt.toEpochMilli().toString(),
                "attributes", json.writeValueAsString(event.attributes),
            ).throwIfError()
            healthy.set(true)
        }
    }

    override fun subscribe(listener: Consumer<ClusterEvent>): AutoCloseable {
        listeners += listener
        return AutoCloseable { listeners -= listener }
    }

    private fun readLoop() {
        while (running.get()) {
            try {
                RedisRespConnection(endpoint).use { connection ->
                    while (running.get()) {
                        val response = connection.command("XREAD", "BLOCK", "5000", "COUNT", "100", "STREAMS", stream, lastId)
                        response.throwIfError()
                        parseRead(response)?.forEach { (redisId, event) ->
                            lastId = redisId
                            if (event.sourceNode !=
                                nodeId
                            ) {
                                listeners.forEach { listener ->
                                    runCatching { listener.accept(event) }.onFailure { logger?.error("Cluster event listener failed", it) }
                                }
                            }
                        }
                        healthy.set(true)
                    }
                }
            } catch (failure: Exception) {
                healthy.set(false)
                if (running.get()) logger?.warning("Cluster polling failed", failure)
                if (running.get()) Thread.sleep(1000)
            }
        }
    }

    private fun parseRead(response: RespValue): List<Pair<String, ClusterEvent>>? {
        val streams = (response as? RespValue.Array)?.values ?: return null
        val result = ArrayList<Pair<String, ClusterEvent>>()
        for (streamEntry in streams) {
            val streamParts = (streamEntry as? RespValue.Array)?.values ?: continue
            val entries = (streamParts.getOrNull(1) as? RespValue.Array)?.values ?: continue
            for (entry in entries) {
                val parts = (entry as? RespValue.Array)?.values ?: continue
                val redisId = parts.getOrNull(0)?.text() ?: continue
                val fields = (parts.getOrNull(1) as? RespValue.Array)?.values ?: continue
                val map = LinkedHashMap<String, String>()
                var index = 0
                while (index + 1 < fields.size) {
                    map[fields[index].text()] = fields[index + 1].text()
                    index += 2
                }
                val attributes = json.readValue(map["attributes"] ?: "{}", object : TypeReference<Map<String, String>>() {})
                rejectSensitive(attributes)
                result += redisId to ClusterEvent(
                    UUID.fromString(map.getValue("event_id")),
                    ClusterEvent.Type.valueOf(map.getValue("event_type")),
                    map.getValue("source_node"),
                    map["player_id"]?.takeIf(String::isNotBlank)?.let(UUID::fromString),
                    map["ticket_id"]?.takeIf(String::isNotBlank),
                    Instant.ofEpochMilli(map.getValue("occurred_at").toLong()),
                    attributes,
                )
            }
        }
        return result
    }

    private fun rejectSensitive(attributes: Map<String, String>) {
        require(attributes.keys.none { key -> SENSITIVE.any { key.contains(it, true) } }) {
            "Sensitive attributes are forbidden in Redis cluster events"
        }
    }

    override fun healthy(): Boolean = healthy.get()

    override fun close() {
        running.set(false)
        executor.shutdownNow()
        listeners.clear()
    }

    private companion object {
        val SENSITIVE = listOf("password", "secret", "token", "recovery", "credential", "hash")
    }
}
