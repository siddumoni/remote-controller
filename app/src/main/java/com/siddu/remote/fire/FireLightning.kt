package com.siddu.remote.fire

import android.annotation.SuppressLint
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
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

/**
 * HTTPS client for the Fire TV API. The TV uses a self-signed certificate, so certificates are not
 * checked for these connections; the connection only ever goes to the Fire TV address the user chose.
 */
class HttpLightningApi : LightningApi {

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private val factory: SSLSocketFactory by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) }.socketFactory
    }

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

    private fun post(host: String, token: String?, request: LightningRequest): LightningResult {
        return try {
            val connection = URL("https://$host:${FireLightning.PORT}${request.path}").openConnection() as HttpsURLConnection
            try {
                connection.sslSocketFactory = factory
                connection.hostnameVerifier = javax.net.ssl.HostnameVerifier { _, _ -> true }
                connection.connectTimeout = 2_500
                connection.readTimeout = 4_000
                connection.requestMethod = "POST"
                connection.setRequestProperty("X-Api-Key", FireLightning.API_KEY)
                if (token != null) connection.setRequestProperty("X-Client-Token", token)
                connection.setRequestProperty("User-Agent", "okhttp/4.10.0")
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.doOutput = true
                val bytes = (request.body ?: "").toByteArray()
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                when (code) {
                    in 200..299 -> LightningResult.Ok(text)
                    401, 403 -> LightningResult.Unauthorized
                    else -> LightningResult.Failed(code, text.take(200))
                }
            } finally {
                // Keeps the TLS connection for the next press when the response was fully read.
                connection.disconnect()
            }
        } catch (e: IOException) {
            LightningResult.Unreachable(e.message ?: e.javaClass.simpleName)
        } catch (e: SecurityException) {
            LightningResult.Unreachable("blocked by the system")
        }
    }
}

/** Test double: records requests and returns scripted results. */
class MockLightningApi(
    @Volatile var respond: (LightningCommand) -> LightningResult = { LightningResult.Ok() },
    @Volatile var verifyResult: LightningResult = LightningResult.Ok("""{"description":"tok123"}"""),
) : LightningApi {
    val commands = java.util.concurrent.CopyOnWriteArrayList<LightningCommand>()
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
        return respond(command)
    }
}
