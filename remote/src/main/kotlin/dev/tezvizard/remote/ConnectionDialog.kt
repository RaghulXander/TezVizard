package dev.tezvizard.remote

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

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
