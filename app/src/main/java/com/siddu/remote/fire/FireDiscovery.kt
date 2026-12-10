package com.siddu.remote.fire

import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Finds Fire TVs on the Wi-Fi: they answer on port 8009 (remote service wake-up) even when asleep. */
object FireDiscovery {

    /** The 254 other addresses of the /24 around [ip] ("192.168.1.20" -> 192.168.1.1..254 without .20). */
    fun hostsAround(ip: String): List<String> {
        val parts = ip.split('.')
        if (parts.size != 4 || parts.any { (it.toIntOrNull() ?: -1) !in 0..255 }) return emptyList()
        val prefix = parts.take(3).joinToString(".")
        return (1..254).map { "$prefix.$it" }.filter { it != ip }
    }

    fun localAddress(): String? = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
    } catch (_: Exception) {
        null
    }

    /** Blocking (about 3 s). Returns the hosts that accepted a connection on the Fire TV wake-up port. */
    fun scan(): List<String> {
        val local = localAddress() ?: return emptyList()
        val pool = Executors.newFixedThreadPool(48)
        try {
            val futures = hostsAround(local).map { host ->
                pool.submit<String?> {
                    try {
                        Socket().use { it.connect(InetSocketAddress(host, FireLightning.WAKE_PORT), 600) }
                        host
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            return futures.mapNotNull { f ->
                try {
                    f.get(6, TimeUnit.SECONDS)
                } catch (_: Exception) {
                    null
                }
            }.sortedBy { it.substringAfterLast('.').toIntOrNull() ?: 0 }
        } finally {
            pool.shutdownNow()
        }
    }
}
