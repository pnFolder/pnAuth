package ru.privatenull.pnauth.cluster.transport.redis

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.pnfolder.pnlibrary.api.logging.PnLogger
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.Consumer
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

internal data class RedisEndpoint(val host: String, val port: Int, val tls: Boolean, val username: String?, val password: String?, val database: Int) {
    companion object {
        fun parse(value: String): RedisEndpoint {
            val uri = URI.create(value)
            require(uri.scheme == "redis" || uri.scheme == "rediss") { "Unsupported Redis URI scheme" }
            require(!uri.host.isNullOrBlank()) { "Redis host is required" }
            val userInfo = uri.rawUserInfo?.split(':', limit = 2)
            val username = userInfo?.getOrNull(0)?.takeIf { it.isNotBlank() }?.decode()
            val password = userInfo?.getOrNull(1)?.decode()
            val database = uri.path.removePrefix("/").takeIf { it.isNotBlank() }?.toInt() ?: 0
            require(database >= 0) { "Redis database must not be negative" }
            return RedisEndpoint(uri.host, if (uri.port > 0) uri.port else 6379, uri.scheme == "rediss", username, password, database)
        }

        private fun String.decode() = URLDecoder.decode(this, StandardCharsets.UTF_8)
    }
}
