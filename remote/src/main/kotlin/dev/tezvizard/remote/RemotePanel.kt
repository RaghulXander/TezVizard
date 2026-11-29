package dev.tezvizard.remote

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

private data class RemoteKey(val symbol: String, val label: String, val code: Int)

private val up = RemoteKey("↑", "Up", KeyEvent.KEYCODE_DPAD_UP)
private val left = RemoteKey("←", "Left", KeyEvent.KEYCODE_DPAD_LEFT)
private val right = RemoteKey("→", "Right", KeyEvent.KEYCODE_DPAD_RIGHT)
private val down = RemoteKey("↓", "Down", KeyEvent.KEYCODE_DPAD_DOWN)
private val center = RemoteKey("OK", "Select", KeyEvent.KEYCODE_DPAD_CENTER)
private val shortcutRows = listOf(
    listOf(
        RemoteKey("Back", "Back", KeyEvent.KEYCODE_BACK),
        RemoteKey("Home", "Home", KeyEvent.KEYCODE_HOME),
        RemoteKey("⏯", "Play or pause", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
    ),
    listOf(
        RemoteKey("Vol −", "Volume down", KeyEvent.KEYCODE_VOLUME_DOWN),
        RemoteKey("Mute", "Mute", KeyEvent.KEYCODE_VOLUME_MUTE),
        RemoteKey("Vol +", "Volume up", KeyEvent.KEYCODE_VOLUME_UP),
    ),
)

@Composable
internal fun RemotePanel(ready: Boolean, send: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth >= 600.dp && maxHeight < 580.dp
        val padSize = if (wide) minOf(maxWidth * .45f, maxHeight - 28.dp, 340.dp).coerceAtLeast(184.dp)
        else minOf(maxWidth - 32.dp, maxHeight * .62f, 440.dp).coerceAtLeast(184.dp)
        val contentWidth = minOf(maxWidth, if (wide) 780.dp else 500.dp)
        val scroll = Modifier.width(contentWidth).verticalScroll(rememberScrollState()).padding(16.dp)
        if (wide) {
            Row(scroll, horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                DirectionPad(padSize, ready, send)
                Shortcuts(Modifier.weight(1f), ready, send)
            }
        } else {
            Column(scroll, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)) {
                DirectionPad(padSize, ready, send)
                Shortcuts(Modifier.fillMaxWidth(), ready, send)
            }
        }
    }
}

@Composable
private fun DirectionPad(size: Dp, ready: Boolean, send: (Int) -> Unit) {
    val keySize = size * .29f
    Box(
        Modifier.size(size).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
    ) {
        RemoteButton(up, ready, send, Modifier.align(Alignment.TopCenter).padding(top = size * .045f).size(keySize))
        RemoteButton(left, ready, send, Modifier.align(Alignment.CenterStart).padding(start = size * .045f).size(keySize))
        RemoteButton(center, ready, send, Modifier.align(Alignment.Center).size(keySize))
        RemoteButton(right, ready, send, Modifier.align(Alignment.CenterEnd).padding(end = size * .045f).size(keySize))
        RemoteButton(down, ready, send, Modifier.align(Alignment.BottomCenter).padding(bottom = size * .045f).size(keySize))
    }
}

@Composable
private fun Shortcuts(modifier: Modifier, ready: Boolean, send: (Int) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (keys in shortcutRows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                keys.forEach { key ->
                    RemoteButton(key, ready, send, Modifier.weight(1f).heightIn(min = 56.dp))
                }
            }
        }
    }
}

@Composable
private fun RemoteButton(key: RemoteKey, enabled: Boolean, send: (Int) -> Unit, modifier: Modifier) {
    val directional = key in listOf(up, down, left, right, center)
    val shape = if (directional) CircleShape else RoundedCornerShape(18.dp)
    val buttonModifier = modifier.semantics { contentDescription = key.label }
    val onClick = { send(key.code) }
    val size = if (directional && key != center) 25 else 15

    if (key == center) {
        Button(onClick, buttonModifier, enabled, shape, contentPadding = PaddingValues(4.dp)) {
            PhoneText(key.symbol, size = size, bold = true)
        }
    } else {
        FilledTonalButton(onClick, buttonModifier, enabled, shape, contentPadding = PaddingValues(4.dp)) {
            PhoneText(key.symbol, size = size, bold = directional)
        }
    }
}

@Composable
internal fun ConnectionDialog(
    remote: RemoteController,
    bluetooth: BluetoothRemote?,
    devices: Set<String>,
    discoveryError: Boolean,
    resolving: String?,
    resolutionError: String?,
    selectTv: (String) -> Unit,
    dismiss: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(if (bluetooth?.ready == true) 1 else 0) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf(remote.savedAddress.orEmpty()) }
    var code by rememberSaveable { mutableStateOf("") }
    var connectInProgress by rememberSaveable { mutableStateOf(false) }
    val ready = remote.ready || bluetooth?.ready == true
    LaunchedEffect(ready, connectInProgress) {
        if (ready && connectInProgress) dismiss()
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { PhoneText("Connect to TV", size = 24, bold = true) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!ready && !remote.busy && !remote.waitingForCode && resolving == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = mode == 0, onClick = { bluetooth?.close(); mode = 0 },
                            label = { PhoneText("Wi-Fi") })
                        FilterChip(selected = mode == 1, onClick = { remote.disconnect(); mode = 1 },
                            label = { PhoneText("Bluetooth") })
                    }
                }
                when {
                    ready -> {
                        PhoneText(if (bluetooth?.ready == true) bluetooth.status.orEmpty()
                            else remote.savedName ?: "Connected over Wi-Fi")
                        OutlinedButton(onClick = { connectInProgress = false; remote.disconnect(); bluetooth?.close() }) {
                            PhoneText("Disconnect")
                        }
                    }
                    mode == 1 -> BluetoothSetup(bluetooth) { connectInProgress = true }
                    remote.waitingForCode -> {
                        OutlinedTextField(
                            code,
                            { code = it.filter { char -> char in "0123456789abcdefABCDEF" }.uppercase().take(6) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { PhoneText("Code shown on TV") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            singleLine = true,
                            enabled = !remote.busy,
                        )
                        Button(onClick = { connectInProgress = true; remote.confirm(code) },
                            enabled = code.length == 6 && !remote.busy) { PhoneText("Confirm code") }
                    }
                    !remote.busy && resolving == null -> {
                        if (remote.savedAddress != null) {
                            OutlinedButton(onClick = {
                                connectInProgress = true
                                val name = remote.savedName
                                if (name != null && name in devices) selectTv(name)
                                else remote.savedAddress?.let { remote.connectSaved(it) }
                            }, modifier = Modifier.fillMaxWidth()) {
                                PhoneText(remote.savedName?.let { "Reconnect to $it" } ?: "Reconnect to saved TV")
                            }
                        }
                        if (devices.isEmpty()) {
                            PhoneText(if (discoveryError) "Wi-Fi discovery is unavailable."
                                else "Looking for TVs nearby. Keep your TV awake and on the same Wi-Fi.")
                        }
                        devices.sorted().filterNot { it == remote.savedName }.forEach { name ->
                            OutlinedButton(onClick = { code = ""; connectInProgress = true; selectTv(name) },
                                modifier = Modifier.fillMaxWidth()) { PhoneText(name) }
                        }
                        resolutionError?.let { PhoneText(it, color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { manual = !manual }) {
                            PhoneText(if (manual) "Hide manual setup" else "Enter IP address manually")
                        }
                        if (manual) {
                            OutlinedTextField(address, { address = it.take(15) },
                                modifier = Modifier.fillMaxWidth(), singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                label = { PhoneText("TV IP address") })
                            Button(onClick = { code = ""; connectInProgress = true; remote.beginPair(address) },
                                enabled = address.isNotBlank()) { PhoneText("Pair TV") }
                        }
                        if (remote.savedAddress != null) {
                            TextButton(onClick = { remote.forget(); address = "" }) { PhoneText("Forget saved TV") }
                        }
                    }
                }
                resolving?.let { PhoneText("Finding $it…") }
                remote.status?.takeIf { mode == 0 && !ready }?.let { PhoneText(it) }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { PhoneText(if (ready) "Done" else "Close") } },
    )
}

@Composable
private fun BluetoothSetup(bluetooth: BluetoothRemote?, connecting: () -> Unit) {
    if (Build.VERSION.SDK_INT < 28 || bluetooth == null) {
        PhoneText("Bluetooth remote requires Android 9 or later and phone HID support.")
        return
    }
    val context = LocalContext.current
    fun granted(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    var canConnect by remember { mutableStateOf(Build.VERSION.SDK_INT < 31 || granted(Manifest.permission.BLUETOOTH_CONNECT)) }
    var requestDiscoverable by rememberSaveable { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    val discoverable = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        bluetooth.refresh()
        permissionMessage = if (result.resultCode > 0) {
            bluetooth.prepare()
            "On the TV, open Remotes & Accessories, choose Add accessory, then select this phone."
        } else null
    }
    fun showDiscoverable() {
        bluetooth.prepare()
        try {
            discoverable.launch(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120))
        } catch (_: android.content.ActivityNotFoundException) {
            permissionMessage = "This phone has no Bluetooth discoverability screen."
        } catch (_: SecurityException) {
            permissionMessage = "Allow Nearby devices to make the phone visible."
        }
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (Build.VERSION.SDK_INT >= 31) {
            canConnect = granted(Manifest.permission.BLUETOOTH_CONNECT)
            bluetooth.refresh()
            if (requestDiscoverable && canConnect && granted(Manifest.permission.BLUETOOTH_ADVERTISE)) showDiscoverable()
            else if (!canConnect || requestDiscoverable) permissionMessage = "Allow Nearby devices to connect or make your phone visible."
            requestDiscoverable = false
        }
    }

    LaunchedEffect(canConnect) { if (canConnect) bluetooth.refresh() }
    PhoneText("Pair this phone in the TV’s Remotes & Accessories menu, then select the TV here.")
    OutlinedButton(onClick = {
        if (Build.VERSION.SDK_INT >= 31 && (!canConnect || !granted(Manifest.permission.BLUETOOTH_ADVERTISE))) {
            requestDiscoverable = true
            permissions.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE))
        } else showDiscoverable()
    }) { PhoneText("Make phone discoverable") }
    if (canConnect) {
        bluetooth.devices.forEach { device ->
            OutlinedButton(onClick = { connecting(); bluetooth.prepare(device) }, modifier = Modifier.fillMaxWidth()) {
                PhoneText(bluetooth.label(device))
            }
        }
        TextButton(onClick = bluetooth::refresh) { PhoneText("Refresh paired devices") }
    } else if (Build.VERSION.SDK_INT >= 31) {
        TextButton(onClick = {
            requestDiscoverable = false
            permissions.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
        }) { PhoneText("Show paired devices") }
    }
    bluetooth.status?.let { PhoneText(it) }
    permissionMessage?.let { PhoneText(it) }
}
