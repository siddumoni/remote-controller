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

    /** Every other address on the phone's own subnet, up to a /22 (1022 hosts) so bigger home networks work. */
    fun hostsIn(ip: String, prefixLength: Int): List<String> {
        val parts = ip.split('.').map { it.toIntOrNull() ?: return emptyList() }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return emptyList()
        val prefix = prefixLength.coerceIn(22, 30)
        val me = parts.fold(0L) { acc, p -> (acc shl 8) or p.toLong() }
        val mask = (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
        val network = me and mask
        val broadcast = network or (mask.inv() and 0xFFFFFFFFL)
        return ((network + 1) until broadcast).filter { it != me }.map {
            "${(it shr 24) and 255}.${(it shr 16) and 255}.${(it shr 8) and 255}.${it and 255}"
        }
    }

    private fun localSubnet(): WifiBinder.Subnet? = WifiBinder.currentSubnet() ?: localAddress()?.let { WifiBinder.Subnet(it, 24) }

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

    private val PORTS = intArrayOf(FireLightning.WAKE_PORT, 8080, 5555)

    private fun answers(host: String, timeoutMs: Int): Boolean = PORTS.any { port ->
        try {
            Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Blocking. Returns the hosts that accept a connection on a Fire TV port. A busy Wi-Fi can drop
     * the first probes, so a scan that finds nothing is repeated once with a longer timeout.
     */
    fun scan(): List<String> {
        val subnet = localSubnet() ?: return emptyList()
        val hosts = hostsIn(subnet.address, subnet.prefixLength)
        for (timeout in intArrayOf(800, 1600)) {
            val found = probe(hosts, timeout)
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }

    private fun probe(hosts: List<String>, timeoutMs: Int): List<String> {
        val pool = Executors.newFixedThreadPool(128)
        try {
            val futures = hosts.map { host -> pool.submit<String?> { if (answers(host, timeoutMs)) host else null } }
            return futures.mapNotNull { f ->
                try {
                    f.get(20, TimeUnit.SECONDS)
                } catch (_: Exception) {
                    null
                }
            }.sortedWith(compareBy({ it.substringBeforeLast('.') }, { it.substringAfterLast('.').toIntOrNull() ?: 0 }))
        } finally {
            pool.shutdownNow()
        }
    }
}
