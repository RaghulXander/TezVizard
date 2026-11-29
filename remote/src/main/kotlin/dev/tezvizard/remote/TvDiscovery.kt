package dev.tezvizard.remote

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper

internal class TvDiscovery(
    private val manager: NsdManager,
    private val onChange: (Set<String>, Boolean) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var listener: NsdManager.DiscoveryListener? = null

    fun start() {
        if (listener != null) return
        val names = mutableSetOf<String>()
        val scan = object : NsdManager.DiscoveryListener {
            private fun update(change: () -> Unit) {
                main.post {
                    if (listener === this) change()
                }
            }

            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) = update {
                names.add(serviceInfo.serviceName)
                onChange(names.toSet(), false)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = update {
                names.remove(serviceInfo.serviceName)
                onChange(names.toSet(), false)
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = update {
                stop()
                onChange(emptySet(), true)
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
        }
        listener = scan
        try {
            manager.discoverServices("_androidtvremote2._tcp.", NsdManager.PROTOCOL_DNS_SD, scan)
        } catch (_: IllegalArgumentException) {
            listener = null
            onChange(emptySet(), true)
        } catch (_: SecurityException) {
            listener = null
            onChange(emptySet(), true)
        }
    }

    fun stop() {
        val scan = listener ?: return
        listener = null
        try {
            manager.stopServiceDiscovery(scan)
        } catch (_: IllegalArgumentException) {
            // A failed start can leave no registered discovery to stop.
        }
    }
}
