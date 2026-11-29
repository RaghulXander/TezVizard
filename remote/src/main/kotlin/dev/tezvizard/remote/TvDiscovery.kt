package dev.tezvizard.remote

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import android.os.Build
import java.net.Inet4Address

internal class TvDiscovery(
    private val manager: NsdManager,
    private val onChange: (Set<String>, Boolean) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var listener: NsdManager.DiscoveryListener? = null
    private val services = mutableMapOf<String, NsdServiceInfo>()

    @Suppress("DEPRECATION")
    fun resolve(name: String, complete: (String?) -> Unit) {
        val service = services[name] ?: return complete(null)
        val scan = listener
        val callback = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                main.post { if (listener === scan) complete(null) }
            }

            override fun onServiceResolved(info: NsdServiceInfo) {
                val hosts = if (Build.VERSION.SDK_INT >= 34) info.hostAddresses else listOfNotNull(info.host)
                val address = hosts.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
                    .firstOrNull { localTvAddress(it) != null }
                main.post { if (listener === scan) complete(address) }
            }
        }
        try {
            manager.resolveService(service, callback)
        } catch (_: IllegalArgumentException) {
            complete(null)
        } catch (_: SecurityException) {
            complete(null)
        }
    }

    fun start() {
        if (listener != null) return
        val scan = object : NsdManager.DiscoveryListener {
            private fun update(change: () -> Unit) {
                main.post {
                    if (listener === this) change()
                }
            }

            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) = update {
                services[serviceInfo.serviceName] = serviceInfo
                onChange(services.keys.toSet(), false)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = update {
                services.remove(serviceInfo.serviceName)
                onChange(services.keys.toSet(), false)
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
        services.clear()
        try {
            manager.stopServiceDiscovery(scan)
        } catch (_: IllegalArgumentException) {
            // A failed start can leave no registered discovery to stop.
        }
    }
}
