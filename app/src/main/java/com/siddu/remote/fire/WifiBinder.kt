package com.siddu.remote.fire

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import java.net.Inet4Address

/**
 * Keeps this app's sockets on the Wi-Fi network. Without it Android may send LAN traffic over mobile
 * data whenever the Wi-Fi has no internet or was only just joined, so the Fire TV "can't be reached"
 * and the scan finds nothing even though the phone and the TV are on the same Wi-Fi.
 */
object WifiBinder {
    data class Subnet(val address: String, val prefixLength: Int)

    @Volatile private var subnet: Subnet? = null
    private var started = false

    fun currentSubnet(): Subnet? = subnet

    @Synchronized
    fun start(context: Context) {
        if (started) return
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return
        started = true
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        try {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    runCatching { cm.bindProcessToNetwork(network) }
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    subnet = linkProperties.linkAddresses
                        .firstOrNull { it.address is Inet4Address }
                        ?.let { Subnet(it.address.hostAddress.orEmpty(), it.prefixLength) }
                }

                override fun onLost(network: Network) {
                    subnet = null
                    runCatching { cm.bindProcessToNetwork(null) }
                }
            })
        } catch (_: Exception) {
            started = false
        }
    }
}
