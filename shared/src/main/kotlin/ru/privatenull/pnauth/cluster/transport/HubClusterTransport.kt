package ru.privatenull.pnauth.cluster.transport

import org.pnfolder.pnlibrary.api.logging.PnLogger
import ru.privatenull.pnauth.cluster.ClusterEvent
import ru.privatenull.pnauth.hub.client.HubApiClient
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.Consumer

class HubClusterTransport(
    private val client: HubApiClient,
    private val nodeId: String,
    providedExecutor: ExecutorService? = null,
    private val logger: PnLogger? = null,
) : ClusterTransport {
    private val listeners = CopyOnWriteArrayList<Consumer<ClusterEvent>>()
    private val running = AtomicBoolean(true)
    private val healthy = AtomicBoolean(false)
    private val executor = providedExecutor ?: Executors.newSingleThreadExecutor { task ->
        Thread(task, "pnauth-cluster-hub-$nodeId").apply { isDaemon = true }
    }

    @Volatile private var sequence: Long = 0

    init {
        executor.execute(::pollLoop)
    }

    override fun publish(event: ClusterEvent) {
        require(event.sourceNode == nodeId) { "Cluster event source does not match this node" }
        client.publishEvent(event).join()
        healthy.set(true)
    }

    override fun subscribe(listener: Consumer<ClusterEvent>): AutoCloseable {
        listeners += listener
        return AutoCloseable { listeners -= listener }
    }

    private fun pollLoop() {
        while (running.get()) {
            try {
                val batch = client.pollEvents(sequence).join()
                sequence = batch.lastSequence
                batch.events.asSequence().map { it.event() }.filter { it.sourceNode != nodeId }.forEach { event ->
                    listeners.forEach { listener -> runCatching { listener.accept(event) }.onFailure { logger?.error("Cluster event listener failed", it) } }
                }
                healthy.set(true)
            } catch (failure: Exception) {
                healthy.set(false)
                if (running.get()) logger?.warning("Cluster polling failed", failure)
                if (running.get()) Thread.sleep(1000)
            }
        }
    }

    override fun healthy(): Boolean = healthy.get()
    override fun close() {
        running.set(false)
        executor.shutdownNow()
        listeners.clear()
    }
}
