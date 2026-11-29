package dev.tezvizard.remote

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.view.KeyEvent
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat

internal interface BluetoothRemote {
    val devices: List<BluetoothDevice>
    val ready: Boolean
    val status: String?
    fun refresh()
    fun label(device: BluetoothDevice): String
    fun reconnectSaved()
    fun prepare(device: BluetoothDevice? = null)
    fun send(code: Int)
    fun close()

    companion object {
        fun create(context: Context, preferences: SharedPreferences): BluetoothRemote? =
            if (Build.VERSION.SDK_INT >= 28) HidBluetoothRemote(context, preferences) else null
    }
}

@RequiresApi(28)
@SuppressLint("MissingPermission") // Entry points are gated by the Nearby devices permission.
private class HidBluetoothRemote(private val context: Context, private val preferences: SharedPreferences) : BluetoothRemote {
    private val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
    private var hid: BluetoothHidDevice? = null
    private var listener: BluetoothProfile.ServiceListener? = null
    private var registered = false
    private var target: BluetoothDevice? = null
    override var devices by mutableStateOf(emptyList<BluetoothDevice>())
        private set
    override var ready by mutableStateOf(false)
        private set
    override var status by mutableStateOf<String?>(null)
        private set

    override fun refresh() {
        devices = try {
            adapter?.bondedDevices.orEmpty().sortedBy { label(it) }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    override fun label(device: BluetoothDevice): String =
        runCatching { device.name }.getOrNull() ?: device.address

    override fun reconnectSaved() {
        val address = preferences.getString("bluetooth_tv_address", null) ?: return
        refresh()
        devices.firstOrNull { it.address == address }?.let { prepare(it) }
    }

    override fun prepare(device: BluetoothDevice?) {
        if (device != null && (target != device || !ready)) {
            target?.let { runCatching { hid?.disconnect(it) } }
            ready = false
        }
        target = device ?: target
        if (registered) {
            target?.let(::connect)
            return
        }
        if (listener != null) return
        if (adapter?.isEnabled != true) {
            status = "Turn on Bluetooth to continue."
            return
        }
        status = "Starting Bluetooth remote…"
        val service = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val remote = proxy as BluetoothHidDevice
                if (listener !== this) {
                    adapter.closeProfileProxy(profile, remote)
                    return
                }
                hid = remote
                val sdp = BluetoothHidDeviceAppSdpSettings(
                    "TezVizard Remote", "TV remote controls", "TezVizard",
                    BluetoothHidDevice.SUBCLASS1_KEYBOARD, REPORT_DESCRIPTOR,
                )
                val accepted = runCatching {
                    remote.registerApp(sdp, null, null, ContextCompat.getMainExecutor(context),
                        object : BluetoothHidDevice.Callback() {
                            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, isRegistered: Boolean) {
                                if (hid !== remote) return
                                registered = isRegistered
                                if (isRegistered) {
                                    status = "Choose a paired TV."
                                    target?.let(::connect)
                                } else {
                                    close()
                                    status = "Bluetooth remote is unavailable. Try again with TezVizard open."
                                }
                            }

                            override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
                                if (hid !== remote) return
                                if (device != target) {
                                    if (state == BluetoothProfile.STATE_CONNECTED) runCatching { remote.disconnect(device) }
                                    return
                                }
                                ready = state == BluetoothProfile.STATE_CONNECTED
                                if (ready) {
                                    preferences.edit().putString("bluetooth_tv_address", device.address)
                                        .putString("last_remote_transport", "bluetooth").apply()
                                }
                                status = when (state) {
                                    BluetoothProfile.STATE_CONNECTED -> "Connected to ${label(device)}"
                                    BluetoothProfile.STATE_CONNECTING -> "Connecting to ${label(device)}…"
                                    BluetoothProfile.STATE_DISCONNECTED -> "Bluetooth disconnected. Select the TV to reconnect."
                                    else -> status
                                }
                            }

                            override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
                                if (hid !== remote || device != target) return
                                val size = when (id.toInt()) {
                                    1 -> 8
                                    2 -> 2
                                    else -> 0
                                }
                                runCatching {
                                    if (type == BluetoothHidDevice.REPORT_TYPE_INPUT && size > 0) {
                                        val length = if (bufferSize > 0) minOf(size, bufferSize) else size
                                        remote.replyReport(device, type, id, ByteArray(length))
                                    } else {
                                        remote.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                                    }
                                }
                            }
                        })
                }.getOrDefault(false)
                if (!accepted) {
                    close()
                    status = "This phone couldn’t start a Bluetooth HID remote."
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                if (listener !== this) return
                close()
                status = "Bluetooth remote disconnected."
            }
        }
        listener = service
        if (runCatching { adapter?.getProfileProxy(context, service, BluetoothProfile.HID_DEVICE) }.getOrNull() != true) {
            close()
            status = "This phone doesn’t expose the Bluetooth HID Device profile."
        }
    }

    private fun connect(device: BluetoothDevice) {
        if (ready) return
        status = "Connecting to ${label(device)}…"
        if (runCatching { hid?.connect(device) }.getOrNull() != true) {
            status = "Couldn’t connect. Check that the TV accepts Bluetooth keyboards."
        }
    }

    override fun send(code: Int) {
        val remote = hid ?: return
        val device = target ?: return
        if (!ready) return
        val keyboard = when (code) {
            KeyEvent.KEYCODE_DPAD_RIGHT -> 0x4f
            KeyEvent.KEYCODE_DPAD_LEFT -> 0x50
            KeyEvent.KEYCODE_DPAD_DOWN -> 0x51
            KeyEvent.KEYCODE_DPAD_UP -> 0x52
            KeyEvent.KEYCODE_DPAD_CENTER -> 0x28
            KeyEvent.KEYCODE_ESCAPE -> 0x29
            else -> 0
        }
        val consumer = when (code) {
            KeyEvent.KEYCODE_BACK -> 0x224
            KeyEvent.KEYCODE_HOME -> 0x223
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> 0xcd
            KeyEvent.KEYCODE_MEDIA_NEXT -> 0xb5
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> 0xb6
            KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD -> 0xb4
            KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD -> 0xb3
            KeyEvent.KEYCODE_CHANNEL_UP -> 0x9c
            KeyEvent.KEYCODE_CHANNEL_DOWN -> 0x9d
            KeyEvent.KEYCODE_VOLUME_MUTE -> 0xe2
            KeyEvent.KEYCODE_VOLUME_UP -> 0xe9
            KeyEvent.KEYCODE_VOLUME_DOWN -> 0xea
            else -> 0
        }
        val id = if (keyboard != 0) 1 else 2
        val report = when {
            keyboard != 0 -> ByteArray(8).apply { this[2] = keyboard.toByte() }
            consumer != 0 -> byteArrayOf(consumer.toByte(), (consumer shr 8).toByte())
            else -> return
        }
        val sent = runCatching {
            remote.sendReport(device, id, report) &&
                remote.sendReport(device, id, ByteArray(report.size))
        }.getOrDefault(false)
        if (!sent) status = "The TV didn’t accept a Bluetooth key."
    }

    override fun close() {
        val remote = hid
        hid = null
        listener = null
        registered = false
        target = null
        ready = false
        status = null
        if (remote != null) {
            runCatching { remote.unregisterApp() }
            runCatching { adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, remote) }
        }
    }

    private companion object {
        // Standard eight-byte keyboard report and a two-byte Consumer Page usage report.
        val REPORT_DESCRIPTOR = intArrayOf(
            0x05, 0x01, 0x09, 0x06, 0xa1, 0x01, 0x85, 0x01,
            0x05, 0x07, 0x19, 0xe0, 0x29, 0xe7, 0x15, 0, 0x25, 1,
            0x75, 1, 0x95, 8, 0x81, 2, 0x75, 8, 0x95, 1, 0x81, 1,
            0x19, 0, 0x29, 0x65, 0x15, 0, 0x25, 0x65, 0x95, 6, 0x81, 0, 0xc0,
            0x05, 0x0c, 0x09, 1, 0xa1, 1, 0x85, 2, 0x19, 0, 0x2a, 0xff, 0x03,
            0x15, 0, 0x26, 0xff, 0x03, 0x75, 16, 0x95, 1, 0x81, 0, 0xc0,
        ).map(Int::toByte).toByteArray()
    }
}
