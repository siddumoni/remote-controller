package com.siddu.remote.fire

import android.content.Context
import dadb.AdbKeyPair
import dadb.AdbShellStream
import dadb.Dadb
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Fire TV shell over ADB-on-the-network (TCP 5555) using the dadb library. The RSA key pair is created
 * once in the app's private storage; after the user taps "Always allow" on the TV the pairing is permanent.
 * The connection is cached and rebuilt once if it has gone stale.
 */
class AdbFireShell(context: Context) : FireShell {

    private val directory: File = context.applicationContext.filesDir
    private val lock = Any()
    private var dadb: Dadb? = null
    private var connectedTo: FireEndpoint? = null
    private var stream: AdbShellStream? = null

    /**
     * Fast path for key presses: one long-lived shell stays open and each key is written to it without
     * waiting for the result. `input` is slow to start on a Fire Stick (~0.3-1 s), so commands run in the
     * background there and overlap instead of queueing behind each other.
     */
    override fun send(endpoint: FireEndpoint, command: String): ShellOutcome = synchronized(lock) {
        try {
            write(endpoint, command)
        } catch (e: UnreachableException) {
            reset()
            ShellOutcome.Error(FireResult.Unreachable(endpoint.toString(), e.message.orEmpty()))
        } catch (e: IOException) {
            reset()
            try {
                write(endpoint, command)
            } catch (e2: UnreachableException) {
                reset()
                ShellOutcome.Error(FireResult.Unreachable(endpoint.toString(), e2.message.orEmpty()))
            } catch (e2: Exception) {
                reset()
                ShellOutcome.Error(FireResult.Failed(describe(e2)))
            }
        } catch (e: Exception) {
            reset()
            ShellOutcome.Error(FireResult.Failed(describe(e)))
        }
    }

    private fun write(endpoint: FireEndpoint, command: String): ShellOutcome {
        val shell = stream ?: openStream(connection(endpoint))
        shell.write("( $command ) >/dev/null 2>&1 &\n")
        return ShellOutcome.Ok("", 0)
    }

    private fun openStream(connection: Dadb): AdbShellStream {
        val opened = connection.openShell()
        stream = opened
        // The TV's output must be drained or the stream eventually stalls.
        Thread({
            try {
                while (true) opened.read()
            } catch (_: Exception) {
                // Closed or broken.
            }
            synchronized(lock) { if (stream === opened) stream = null }
        }, "fire-adb-drain").apply { isDaemon = true }.start()
        return opened
    }

    override fun run(endpoint: FireEndpoint, command: String): ShellOutcome = synchronized(lock) {
        try {
            attempt(endpoint, command)
        } catch (e: UnreachableException) {
            reset()
            ShellOutcome.Error(FireResult.Unreachable(endpoint.toString(), e.message.orEmpty()))
        } catch (e: IOException) {
            // A cached connection can go stale (TV slept, Wi-Fi changed): reconnect once.
            reset()
            retry(endpoint, command)
        } catch (e: Exception) {
            reset()
            ShellOutcome.Error(FireResult.Failed(describe(e)))
        }
    }

    private fun retry(endpoint: FireEndpoint, command: String): ShellOutcome = try {
        attempt(endpoint, command)
    } catch (e: UnreachableException) {
        reset()
        ShellOutcome.Error(FireResult.Unreachable(endpoint.toString(), e.message.orEmpty()))
    } catch (e: Exception) {
        reset()
        ShellOutcome.Error(FireResult.Failed(describe(e)))
    }

    private fun attempt(endpoint: FireEndpoint, command: String): ShellOutcome {
        val connection = connection(endpoint)
        val response = connection.shell(command)
        return ShellOutcome.Ok(response.output + response.errorOutput, response.exitCode)
    }

    private fun connection(endpoint: FireEndpoint): Dadb {
        val current = dadb
        if (current != null && connectedTo == endpoint) return current
        reset()
        preflight(endpoint)
        val created = Dadb.create(endpoint.host, endpoint.port, keyPair())
        dadb = created
        connectedTo = endpoint
        return created
    }

    /** Fails fast (3 s) with a clear reason instead of hanging when the Fire TV can't be reached. */
    private fun preflight(endpoint: FireEndpoint) {
        try {
            Socket().use { it.connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS) }
        } catch (e: SocketTimeoutException) {
            throw UnreachableException("timed out")
        } catch (e: ConnectException) {
            throw UnreachableException("connection refused (is ADB debugging on?)")
        } catch (e: NoRouteToHostException) {
            throw UnreachableException("no route to host")
        } catch (e: UnknownHostException) {
            throw UnreachableException("unknown host")
        } catch (e: IOException) {
            throw UnreachableException(e.message ?: "network error")
        } catch (e: SecurityException) {
            throw UnreachableException("blocked by the system")
        }
    }

    private fun keyPair(): AdbKeyPair {
        val privateKey = File(directory, "adbkey")
        val publicKey = File(directory, "adbkey.pub")
        if (!privateKey.exists() || !publicKey.exists()) {
            AdbKeyPair.generate(privateKey, publicKey)
        }
        return AdbKeyPair.read(privateKey, publicKey)
    }

    private fun reset() {
        try {
            stream?.close()
        } catch (_: Exception) {
            // Already closed.
        }
        stream = null
        try {
            dadb?.close()
        } catch (_: Exception) {
            // Already closed or broken: nothing to do.
        }
        dadb = null
        connectedTo = null
    }

    private fun describe(e: Exception): String = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName

    override fun close() = synchronized(lock) { reset() }

    private class UnreachableException(message: String) : IOException(message)

    private companion object {
        const val CONNECT_TIMEOUT_MS = 3_000
    }
}
