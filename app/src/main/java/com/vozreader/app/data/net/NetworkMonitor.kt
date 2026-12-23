package com.vozreader.app.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Theo dõi mạng đang dùng có tính phí theo dung lượng không (4G/5G, điểm phát Wi-Fi từ điện thoại). */
class NetworkMonitor(context: Context) {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    private val _metered = MutableStateFlow(cm?.isActiveNetworkMetered ?: false)
    val metered: StateFlow<Boolean> = _metered.asStateFlow()

    init {
        runCatching {
            cm?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ||
                        (Build.VERSION.SDK_INT >= 30 &&
                            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED))
                    _metered.value = !unmetered
                }

                override fun onLost(network: Network) {
                    _metered.value = cm.isActiveNetworkMetered
                }
            })
        }
    }
}
