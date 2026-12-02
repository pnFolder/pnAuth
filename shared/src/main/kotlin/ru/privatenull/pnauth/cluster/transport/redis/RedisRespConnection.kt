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

internal class RedisRespConnection(private val endpoint: RedisEndpoint) : AutoCloseable {
    private val socket: Socket = createSocket(endpoint)
    private val input = BufferedInputStream(socket.getInputStream())
    private val output = BufferedOutputStream(socket.getOutputStream())

    init {
        socket.soTimeout = 15_000
        if (endpoint.password != null) {
            val auth = if (endpoint.username == null) {
                command("AUTH", endpoint.password)
            } else {
                command("AUTH", endpoint.username, endpoint.password)
            }
            auth.throwIfError()
        }
        if (endpoint.database != 0) command("SELECT", endpoint.database.toString()).throwIfError()
    }

    fun command(vararg arguments: String): RespValue {
        output.write("*${arguments.size}\r\n".toByteArray(StandardCharsets.US_ASCII))
        arguments.forEach { argument ->
            val bytes = argument.toByteArray(StandardCharsets.UTF_8)
            output.write("\$${bytes.size}\r\n".toByteArray(StandardCharsets.US_ASCII))
            output.write(bytes)
            output.write(CRLF)
        }
        output.flush()
        return readValue()
    }

    private fun readValue(): RespValue = when (val prefix = input.read()) {
        '+'.code -> RespValue.Text(readLine())

        '-'.code -> RespValue.Error(readLine())

        ':'.code -> RespValue.Integer(readLine().toLong())

        '$'.code -> {
            val length = readLine().toInt()
            if (length < 0) RespValue.Null else RespValue.Text(String(readExact(length), StandardCharsets.UTF_8).also { readCrLf() })
        }

        '*'.code -> {
            val size = readLine().toInt()
            if (size < 0) RespValue.Null else RespValue.Array(List(size) { readValue() })
        }

        -1 -> throw EOFException("Redis closed the connection")

        else -> throw IllegalStateException("Unknown Redis RESP prefix: $prefix")
    }

    private fun readLine(): String {
        val bytes = ArrayList<Byte>()
        while (true) {
            val value = input.read()
            if (value < 0) throw EOFException("Redis closed the connection")
            if (value == '\r'.code) {
                if (input.read() != '\n'.code) throw IllegalStateException("Invalid Redis line ending")
                return bytes.toByteArray().toString(StandardCharsets.UTF_8)
            }
            bytes += value.toByte()
        }
    }

    private fun readExact(length: Int): ByteArray {
        val result = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(result, offset, length - offset)
            if (read < 0) throw EOFException("Redis closed the connection")
            offset += read
        }
        return result
    }

    private fun readCrLf() {
        if (input.read() != '\r'.code || input.read() != '\n'.code) throw IllegalStateException("Invalid Redis bulk ending")
    }

    override fun close() = socket.close()

    companion object {
        private val CRLF = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte())

        private fun createSocket(endpoint: RedisEndpoint): Socket {
            if (!endpoint.tls) return Socket(endpoint.host, endpoint.port)
            val socket = SSLSocketFactory.getDefault().createSocket(endpoint.host, endpoint.port) as SSLSocket
            socket.sslParameters = SSLParameters().apply { endpointIdentificationAlgorithm = "HTTPS" }
            socket.startHandshake()
            return socket
        }
    }
}
