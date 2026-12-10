package com.siddu.remote.fire

import java.util.concurrent.CopyOnWriteArrayList

/** Address of the Fire TV's ADB-over-network port. */
data class FireEndpoint(val host: String, val port: Int = DEFAULT_PORT) {
    override fun toString(): String = if (port == DEFAULT_PORT) host else "$host:$port"

    companion object {
        const val DEFAULT_PORT = 5555
        private val HOST = Regex("^[A-Za-z0-9]([A-Za-z0-9.-]{0,251}[A-Za-z0-9])?$")

        /** Accepts "192.168.1.20", "192.168.1.20:5555" or a hostname. Returns null for anything else. */
        fun parse(text: String?): FireEndpoint? {
            val trimmed = text?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val colon = trimmed.lastIndexOf(':')
            val host = if (colon >= 0) trimmed.substring(0, colon) else trimmed
            var port = DEFAULT_PORT
            if (colon >= 0) {
                val parsedPort = trimmed.substring(colon + 1).toIntOrNull()
                if (parsedPort == null) return null
                port = parsedPort
            }
            if (port !in 1..65535) return null
            if (!HOST.matches(host)) return null
            if (host.all { it.isDigit() || it == '.' }) {
                val octets = host.split('.')
                val ok = octets.size == 4 && octets.all { it.isNotEmpty() && it.length <= 3 && (it.toIntOrNull() ?: 256) <= 255 }
                if (!ok) return null
            }
            return FireEndpoint(host, port)
        }
    }
}

sealed interface FireResult {
    data class Done(val message: String) : FireResult
    data object NotConfigured : FireResult
    data class Unreachable(val endpoint: String, val detail: String) : FireResult
    data class Failed(val message: String) : FireResult

    /** A repeat key was skipped because earlier presses were still queued. */
    data object Dropped : FireResult
}

fun FireResult.userMessage(): String = when (this) {
    is FireResult.Done -> message
    FireResult.NotConfigured -> "Set your Fire TV address in Fire TV setup first"
    is FireResult.Unreachable ->
        "Can't reach the Fire TV at $endpoint. Same Wi-Fi? ADB debugging on? Local network permission allowed?"
    is FireResult.Failed -> message
    FireResult.Dropped -> ""
}

sealed interface ShellOutcome {
    data class Ok(val output: String, val exitCode: Int) : ShellOutcome
    data class Error(val result: FireResult) : ShellOutcome
}

/** Runs one shell command on the Fire TV. Blocking: never call from the main thread. */
interface FireShell {
    fun run(endpoint: FireEndpoint, command: String): ShellOutcome

    /** Fire-and-forget over a persistent shell: returns as soon as the command is handed to the TV. */
    fun send(endpoint: FireEndpoint, command: String): ShellOutcome = run(endpoint, command)

    fun close()
}

sealed interface AppListResult {
    data class Apps(val packages: List<String>) : AppListResult
    data class Error(val message: String) : AppListResult
}

/** Test double: records commands and returns scripted output. */
class MockFireShell(
    @Volatile var respond: (String) -> ShellOutcome = { ShellOutcome.Ok("", 0) },
) : FireShell {
    private val recorded = CopyOnWriteArrayList<String>()
    val commands: List<String> get() = recorded

    override fun run(endpoint: FireEndpoint, command: String): ShellOutcome {
        recorded.add(command)
        return respond(command)
    }

    override fun close() = Unit
}
