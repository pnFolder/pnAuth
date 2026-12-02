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

internal sealed interface RespValue {
    data class Text(val value: String) : RespValue
    data class Error(val value: String) : RespValue
    data class Integer(val value: Long) : RespValue
    data class Array(val values: List<RespValue>) : RespValue
    data object Null : RespValue

    fun text(): String = when (this) {
        is Text -> value
        is Integer -> value.toString()
        else -> throw IllegalStateException("Redis value is not text")
    }

    fun throwIfError() {
        if (this is Error) throw IllegalStateException("Redis error: $value")
    }
}
