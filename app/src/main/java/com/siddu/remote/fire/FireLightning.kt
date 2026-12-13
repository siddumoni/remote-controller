package com.siddu.remote.fire

import android.annotation.SuppressLint
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** One HTTPS POST to the Fire TV. [body] null means an empty body. */
data class LightningRequest(val path: String, val body: String? = null)

/** A button press or app launch as the official Fire TV remote app sends it (one or more requests, in order). */
data class LightningCommand(val requests: List<LightningRequest>)

sealed interface LightningResult {
    data class Ok(val body: String = "") : LightningResult
    data object Unauthorized : LightningResult
    data class Unreachable(val detail: String) : LightningResult
    data class Failed(val code: Int, val body: String) : LightningResult
}

/** The Fire TV's own remote-control API (HTTPS port 8080, PIN pairing), no ADB needed. */
interface LightningApi {
    /** Best effort: asks a sleeping Fire TV to start its remote service. */
    fun wake(host: String)
    fun pinDisplay(host: String, friendlyName: String): LightningResult
    fun pinVerify(host: String, pin: String): LightningResult
    fun send(host: String, token: String, command: LightningCommand): LightningResult

    /** Opens (or keeps open) the secure connection so the next press is instant. False when the TV didn't answer. */
    fun warm(host: String, token: String): Boolean = true

    /** Waits until the Fire TV's remote service accepts connections (it needs a moment after a wake-up). */
    fun awaitReady(host: String, timeoutMs: Long): Boolean = true

    /** Drops pooled connections, e.g. after the phone changed networks. */
    fun reset() = Unit

    object None : LightningApi {
        override fun wake(host: String) = Unit
        override fun pinDisplay(host: String, friendlyName: String): LightningResult = LightningResult.Unreachable("unsupported")
        override fun pinVerify(host: String, pin: String): LightningResult = LightningResult.Unreachable("unsupported")
        override fun send(host: String, token: String, command: LightningCommand): LightningResult =
            LightningResult.Unreachable("unsupported")
    }
}

object FireLightning {
    const val PORT = 8080
    const val WAKE_PORT = 8009
    const val API_KEY = "0987654321"

    private fun key(action: String) = LightningCommand(listOf(LightningRequest("/v1/FireTV?action=$action")))

    private fun scan(direction: String): LightningCommand {
        fun body(type: String) = """{"direction":"$direction","keyAction":{"keyActionType":"$type"}}"""
        return LightningCommand(
            listOf(
                LightningRequest("/v1/media?action=scan", body("keyDown")),
                LightningRequest("/v1/media?action=scan", body("keyUp")),
            ),
        )
    }

    /** What the official app sends for [button], or null when it has no such call (those use ADB). */
    fun commandFor(button: FireButton): LightningCommand? = when (button) {
        FireButton.UP -> key("dpad_up")
        FireButton.DOWN -> key("dpad_down")
        FireButton.LEFT -> key("dpad_left")
        FireButton.RIGHT -> key("dpad_right")
        FireButton.OK -> key("select")
        FireButton.BACK -> key("back")
        FireButton.HOME -> key("home")
        FireButton.MENU -> key("menu")
        // The official app's power key puts the stick to sleep, so the TV drops to an empty source.
        FireButton.POWER, FireButton.SLEEP -> key("sleep")
        FireButton.PLAY_PAUSE -> LightningCommand(listOf(LightningRequest("/v1/media?action=play")))
        FireButton.REWIND -> scan("back")
        FireButton.FAST_FORWARD -> scan("forward")
        else -> null
    }

    fun launchCommand(packageName: String): LightningCommand =
        LightningCommand(listOf(LightningRequest("/v1/FireTV/app/$packageName")))

    private val TOKEN = Regex("\"description\"\\s*:\\s*\"([^\"]+)\"")

    /** Pulls the client token out of the pin/verify response. */
    fun parseToken(body: String): String? = TOKEN.find(body)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    fun pinBody(pin: String) = """{"pin":"$pin"}"""

    fun friendlyNameBody(name: String): String {
        val safe = name.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }.take(40).ifBlank { "Siddu Remote" }
        return """{"friendlyName":"$safe"}"""
    }

    fun isValidPin(pin: String): Boolean = pin.length == 4 && pin.all { it in '0'..'9' }
}

/** Sockets with Nagle's algorithm off: a key press is one small request and must leave immediately. */
private class NoDelaySocketFactory(private val delegate: javax.net.SocketFactory) : javax.net.SocketFactory() {
    private fun Socket.tuned(): Socket = apply { tcpNoDelay = true }
    override fun createSocket(): Socket = delegate.createSocket().tuned()
    override fun createSocket(host: String, port: Int): Socket = delegate.createSocket(host, port).tuned()
    override fun createSocket(host: String, port: Int, localAddress: java.net.InetAddress, localPort: Int): Socket =
        delegate.createSocket(host, port, localAddress, localPort).tuned()
    override fun createSocket(host: java.net.InetAddress, port: Int): Socket = delegate.createSocket(host, port).tuned()
    override fun createSocket(address: java.net.InetAddress, port: Int, localAddress: java.net.InetAddress, localPort: Int): Socket =
        delegate.createSocket(address, port, localAddress, localPort).tuned()
}

/**
 * HTTPS client for the Fire TV API, built on OkHttp (like the official app) so one TLS connection is
 * kept alive and reused: a press costs a single small round trip instead of a new handshake.
 * The TV uses a self-signed certificate, so certificates are not checked for these connections; the
 * client only ever connects to the Fire TV address the user chose.
 */
@SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
class HttpLightningApi : LightningApi {

    private val client: okhttp3.OkHttpClient by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val ssl = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }
        okhttp3.OkHttpClient.Builder()
            .socketFactory(NoDelaySocketFactory(javax.net.SocketFactory.getDefault()))
            .sslSocketFactory(ssl.socketFactory, trustAll)
            .hostnameVerifier { _, _ -> true }
            .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
            .connectionPool(okhttp3.ConnectionPool(2, 5, java.util.concurrent.TimeUnit.MINUTES))
            .connectTimeout(2_500, java.util.concurrent.TimeUnit.MILLISECONDS)
            .readTimeout(4_000, java.util.concurrent.TimeUnit.MILLISECONDS)
            .writeTimeout(3_000, java.util.concurrent.TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val json = "application/json; charset=utf-8".toMediaType()

    override fun wake(host: String) {
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, FireLightning.WAKE_PORT), 1_500)
                socket.soTimeout = 1_500
                val request = "POST /apps/FireTVRemote HTTP/1.1\r\nHost: $host:${FireLightning.WAKE_PORT}\r\n" +
                    "Content-Length: 0\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().apply { write(request.toByteArray()); flush() }
                socket.getInputStream().read(ByteArray(256))
            }
        } catch (_: IOException) {
            // Best effort only.
        }
    }

    override fun warm(host: String, token: String): Boolean = try {
        val request = okhttp3.Request.Builder()
            .url("https://$host:${FireLightning.PORT}/")
            .header("X-Api-Key", FireLightning.API_KEY)
            .header("X-Client-Token", token)
            .build()
        client.newCall(request).execute().use { true }
    } catch (_: Exception) {
        false
    }

    override fun awaitReady(host: String, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            try {
                Socket().use { it.connect(InetSocketAddress(host, FireLightning.PORT), 500) }
                return true
            } catch (_: IOException) {
                try {
                    Thread.sleep(250)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        return false
    }

    override fun reset() {
        client.connectionPool.evictAll()
    }

    override fun pinDisplay(host: String, friendlyName: String): LightningResult =
        post(host, null, LightningRequest("/v1/FireTV/pin/display", FireLightning.friendlyNameBody(friendlyName)))

    override fun pinVerify(host: String, pin: String): LightningResult =
        post(host, null, LightningRequest("/v1/FireTV/pin/verify", FireLightning.pinBody(pin)))

    override fun send(host: String, token: String, command: LightningCommand): LightningResult {
        var last: LightningResult = LightningResult.Ok()
        for (request in command.requests) {
            last = post(host, token, request)
            if (last !is LightningResult.Ok) return last
        }
        return last
    }

    private fun post(host: String, token: String?, request: LightningRequest): LightningResult = try {
        val builder = okhttp3.Request.Builder()
            .url("https://$host:${FireLightning.PORT}${request.path}")
            .header("X-Api-Key", FireLightning.API_KEY)
            .header("User-Agent", "okhttp/4.10.0")
            .post((request.body ?: "").toRequestBody(json))
        if (token != null) builder.header("X-Client-Token", token)
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            when (response.code) {
                in 200..299 -> LightningResult.Ok(text)
                401, 403 -> LightningResult.Unauthorized
                else -> LightningResult.Failed(response.code, text.take(200))
            }
        }
    } catch (e: IOException) {
        LightningResult.Unreachable(e.message ?: e.javaClass.simpleName)
    } catch (e: IllegalArgumentException) {
        LightningResult.Failed(0, e.message.orEmpty())
    } catch (e: SecurityException) {
        LightningResult.Unreachable("blocked by the system")
    }
}

/** Test double: records requests and returns scripted results. */
class MockLightningApi(
    @Volatile var respond: (LightningCommand) -> LightningResult = { LightningResult.Ok() },
    @Volatile var verifyResult: LightningResult = LightningResult.Ok("""{"description":"tok123"}"""),
) : LightningApi {
    val commands = java.util.concurrent.CopyOnWriteArrayList<LightningCommand>()
    val hosts = java.util.concurrent.CopyOnWriteArrayList<String>()
    @Volatile var reachable: (String) -> Boolean = { true }
    val wakes = java.util.concurrent.atomic.AtomicInteger(0)
    val pinsShown = java.util.concurrent.CopyOnWriteArrayList<String>()

    override fun wake(host: String) {
        wakes.incrementAndGet()
    }

    override fun pinDisplay(host: String, friendlyName: String): LightningResult {
        pinsShown.add(friendlyName)
        return LightningResult.Ok()
    }

    override fun pinVerify(host: String, pin: String): LightningResult = verifyResult

    override fun send(host: String, token: String, command: LightningCommand): LightningResult {
        commands.add(command)
        hosts.add(host)
        if (!reachable(host)) return LightningResult.Unreachable("no route to $host")
        return respond(command)
    }
}
