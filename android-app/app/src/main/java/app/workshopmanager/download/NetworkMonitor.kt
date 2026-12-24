package app.workshopmanager.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetworkState(val connected: Boolean, val wifi: Boolean)

/** Follows the default network. A VPN reports the transports of the network underneath it. */
class NetworkMonitor(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    private val _state = MutableStateFlow(describe(manager.getNetworkCapabilities(manager.activeNetwork)))
    val state = _state.asStateFlow()

    init {
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                _state.value = describe(capabilities)
            }

            override fun onLost(network: Network) {
                _state.value = describe(null)
            }
        })
    }

    private fun describe(capabilities: NetworkCapabilities?): NetworkState {
        if (capabilities == null) return NetworkState(connected = false, wifi = false)
        val wired = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return NetworkState(
            connected = true,
            wifi = wired && !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
        )
    }
}
