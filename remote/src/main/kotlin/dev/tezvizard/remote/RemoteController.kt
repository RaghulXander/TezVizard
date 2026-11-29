package dev.tezvizard.remote

import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.ConnectException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLHandshakeException

internal class RemoteController(
    private val preferences: SharedPreferences,
    private val scope: CoroutineScope,
) {
    var savedAddress by mutableStateOf(preferences.getString("paired_tv_address", null))
        private set
    var savedName by mutableStateOf(preferences.getString("paired_tv_name", null))
        private set
    var busy by mutableStateOf(false)
        private set
    var waitingForCode by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    var shortcutsReady by mutableStateOf(false)
        private set
    var volume by mutableStateOf<TvVolume?>(null)
        private set
    var voiceReady by mutableStateOf(false)
        private set
    var voiceActive by mutableStateOf(false)
        private set
    var voiceLabel by mutableStateOf("Google Assistant")
        private set
    var status by mutableStateOf<String?>(null)
        private set
    private var transport: TvRemote? = null
    private var pairing: Pairing? = null
    private var pairAddress: InetAddress? = null
    private var pairName: String? = null
    private var task: Job? = null
    private var commands: Channel<(Controls) -> Unit>? = null
    private var activeControls: Controls? = null
    private var voiceJob: Job? = null

    fun beginPair(address: String, name: String? = null) {
        val host = checkAddress(address) ?: return
        disconnect()
        val active = TvRemote()
        transport = active
        pairName = name
        busy = true
        status = "Waiting for the TV to show a code…"
        task = scope.launch {
            try {
                val session = withContext(Dispatchers.IO) { active.pair(host) }
                if (transport !== active) return@launch
                pairing = session
                pairAddress = host
                waitingForCode = true
                busy = false
                status = "Enter the six characters shown on your TV."
            } catch (error: Exception) {
                fail(active, error)
            }
        }
    }

    fun confirm(code: String) {
        val session = pairing ?: return
        val active = transport ?: return
        val host = pairAddress ?: return
        if (busy) return
        busy = true
        task = scope.launch {
            try {
                val fingerprint = withContext(Dispatchers.IO) { session.verify(code) }
                if (transport !== active) return@launch
                preferences.edit().putString("paired_tv_address", host.hostAddress)
                    .putString("paired_tv_name", pairName)
                    .putString("paired_tv_fingerprint", fingerprint).apply()
                savedAddress = host.hostAddress
                savedName = pairName
                startControls(host, fingerprint, savedName)
            } catch (error: BadPairingCode) {
                if (transport === active) {
                    busy = false
                    status = error.message
                }
            } catch (error: Exception) {
                fail(active, error)
            }
        }
    }

    fun connectSaved(address: String, discoveredName: String? = null) {
        val host = checkAddress(address) ?: return
        val fingerprint = preferences.getString("paired_tv_fingerprint", null)
        if (fingerprint == null || (host.hostAddress != savedAddress &&
                (discoveredName == null || discoveredName != savedName))) {
            status = "Pair this TV first."
            return
        }
        startControls(host, fingerprint, discoveredName ?: savedName)
    }

    private fun startControls(host: InetAddress, fingerprint: String, name: String?) {
        disconnect()
        val active = TvRemote()
        val queue = Channel<(Controls) -> Unit>(16)
        commands = queue
        transport = active
        busy = true
        status = "Connecting to the paired TV…"
        task = scope.launch {
            try {
                val session = withContext(Dispatchers.IO) { active.open(host, fingerprint) }
                coroutineScope {
                    launch(Dispatchers.IO) {
                        for (command in queue) command(session)
                    }
                    withContext(Dispatchers.IO) {
                        session.receive(onVolume = { level ->
                            scope.launch { if (transport === active) volume = level }
                        }) {
                            scope.launch {
                                if (transport === active) {
                                    busy = false
                                    ready = true
                                    shortcutsReady = session.supportsShortcuts
                                    voiceReady = session.supportsVoice
                                    activeControls = session
                                    savedAddress = host.hostAddress
                                    savedName = name
                                    preferences.edit().putString("paired_tv_address", savedAddress)
                                        .putString("paired_tv_name", savedName)
                                        .putString("last_remote_transport", "wifi").apply()
                                    status = "Connected"
                                }
                            }
                        }
                    }
                }
            } catch (error: Exception) {
                fail(active, error)
            }
        }
    }

    fun send(code: Int) {
        if (ready) commands?.trySend { it.key(code) }
    }

    fun shortcut(name: String) {
        if (shortcutsReady) commands?.trySend { it.shortcut(name) }
    }

    fun toggleVoice() {
        if (voiceActive) {
            voiceJob?.cancel()
            return
        }
        val connection = activeControls ?: return
        if (!voiceReady) return
        voiceActive = true
        voiceLabel = "Starting Assistant…"
        voiceJob = scope.launch {
            try {
                val message = withContext(Dispatchers.IO) {
                    speakToTv(connection) {
                        withContext(Dispatchers.Main) { voiceLabel = "Listening · tap to stop" }
                    }
                }
                voiceLabel = message ?: "Google Assistant"
            } catch (error: CancellationException) {
                voiceLabel = "Google Assistant"
                throw error
            } catch (_: Exception) {
                voiceLabel = "Voice unavailable · retry"
            } finally {
                voiceActive = false
            }
        }
    }

    fun disconnect() {
        voiceJob?.cancel()
        activeControls = null
        transport?.close()
        transport = null
        pairing = null
        pairAddress = null
        pairName = null
        commands?.cancel()
        commands = null
        task?.cancel()
        task = null
        busy = false
        waitingForCode = false
        ready = false
        shortcutsReady = false
        volume = null
        voiceReady = false
        status = null
    }

    fun forget() {
        disconnect()
        preferences.edit().remove("paired_tv_address").remove("paired_tv_fingerprint").remove("paired_tv_name").apply()
        savedAddress = null
        savedName = null
    }

    private fun checkAddress(value: String): InetAddress? = localTvAddress(value).also {
        if (it == null) status = "Enter the TV’s local IPv4 address from its network settings."
    }

    private fun fail(active: TvRemote, error: Exception) {
        if (error is CancellationException) throw error
        if (transport !== active) return
        val enteringCode = waitingForCode
        val wasConnected = ready
        Log.w("TezVizardRemote", "Remote session ended", error)
        disconnect()
        status = when (error) {
            is BadPairingCode, is ProtocolException -> error.message
            is SSLHandshakeException -> "Couldn’t verify the TV. Check the address and pair again."
            is ConnectException -> "The TV refused the connection. Check its IP address and Android TV Remote Service."
            is SocketTimeoutException -> if (enteringCode) {
                "The code expired. Pair again to get a fresh code."
            } else {
                "The TV stopped responding. Check that it’s awake and on the same Wi-Fi."
            }
            else -> if (wasConnected) "The TV disconnected. Tap Connect to try again."
                else "Couldn’t complete the connection. Check the TV address and try again."
        }
    }
}
