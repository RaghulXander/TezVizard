package dev.tezvizard.remote

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tezvizard.personalization.LocalPersonalizationFont
import dev.tezvizard.personalization.TezVizardMark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PhoneHome(
    personalize: () -> Unit,
    appearance: String,
    setAppearance: (String) -> Unit,
    devices: Set<String>,
    discoveryError: Boolean,
    resolving: String?,
    resolutionError: String?,
    selectTv: (String) -> Unit,
    openConnectionSetup: () -> Unit,
    cancelResolution: () -> Unit,
    remote: RemoteController,
    bluetooth: BluetoothRemote?,
    photos: List<Uri>,
    photoMessage: String?,
    addPhotos: () -> Unit,
    removePhoto: (Uri) -> Unit,
    loadPreview: (Uri) -> ImageBitmap?,
    openGuide: () -> Unit,
) {
    var wallpapers by rememberSaveable { mutableStateOf(false) }
    var setup by rememberSaveable { mutableStateOf(false) }
    var connection by rememberSaveable { mutableStateOf(false) }
    var themes by rememberSaveable { mutableStateOf(false) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val ready = remote.ready || bluetooth?.ready == true
    val showConnection = { openConnectionSetup(); connection = true }
    BackHandler(enabled = wallpapers && !drawer.isOpen) {
        if (setup) setup = false else wallpapers = false
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            ModalDrawerSheet {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TezVizardMark(Modifier.size(40.dp))
                    PhoneText("TezVizard", size = 24, bold = true)
                }
                NavigationDrawerItem(label = { PhoneText("Remote") }, selected = !wallpapers,
                    onClick = { wallpapers = false; scope.launch { drawer.close() } })
                NavigationDrawerItem(label = { PhoneText("Wallpapers") }, selected = wallpapers,
                    onClick = { wallpapers = true; scope.launch { drawer.close() } })
                NavigationDrawerItem(label = { PhoneText("Connect to TV") }, selected = false,
                    onClick = { scope.launch { drawer.close(); showConnection() } })
                NavigationDrawerItem(label = { PhoneText("Appearance") }, selected = false,
                    onClick = { scope.launch { drawer.close(); themes = true } })
                NavigationDrawerItem(label = { PhoneText("Personalize") }, selected = false,
                    onClick = { scope.launch { drawer.close(); personalize() } })
            }
        },
    ) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = { scope.launch { drawer.open() } },
                    modifier = Modifier.semantics { contentDescription = "Open menu" }) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) {
                            Box(Modifier.size(21.dp, 2.dp).background(MaterialTheme.colorScheme.onBackground))
                        }
                    }
                }
                TezVizardMark(Modifier.size(32.dp))
                PhoneText(if (wallpapers) "Wallpapers" else "Remote", Modifier.weight(1f), size = 21, bold = true)
                TextButton(onClick = showConnection) {
                    PhoneText(when {
                        ready -> "Connected"
                        remote.busy -> "Connecting…"
                        else -> "Connect TV"
                    }, color = MaterialTheme.colorScheme.primary, bold = true)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (!wallpapers) {
                RemotePanel(ready) { code ->
                    if (bluetooth?.ready == true) bluetooth.send(code) else remote.send(code)
                }
            } else key(setup) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (setup) {
                        PhoneText("TV wallpaper setup", size = 27, bold = true)
                        PhoneCard {
                            PhoneText("1. Open Wallpaper on TezVizard Home on the TV.")
                            PhoneText("2. Enter your configured wallpaper service address.")
                            PhoneText("3. Scan the TV’s QR code with your phone camera and choose a photo in Google Photos.")
                            PhoneText("This phone gallery is a preview. Google Photos selection for the TV happens after scanning the QR code.")
                            Button(onClick = openGuide, modifier = Modifier.fillMaxWidth()) {
                                PhoneText("Open setup guide", color = MaterialTheme.colorScheme.onPrimary)
                            }
                            TextButton(onClick = { setup = false }) { PhoneText("Back to gallery", color = MaterialTheme.colorScheme.primary) }
                        }
                    } else {
                        PhoneText("Wallpaper gallery", size = 27, bold = true)
                        PhoneText("${photos.size} of $MAX_PHOTOS photos · preview on this phone")
                        Button(onClick = addPhotos, enabled = photos.size < MAX_PHOTOS, modifier = Modifier.fillMaxWidth()) {
                            PhoneText("Add photos", color = LocalContentColor.current)
                        }
                        photos.chunked(2).forEachIndexed { row, items ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items.forEachIndexed { index, photo ->
                                    key(photo) {
                                        PreviewTile(
                                            uri = photo, index = row * 2 + index + 1, loadPreview = loadPreview,
                                            remove = { removePhoto(photo) }, modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                if (items.size == 1) Box(Modifier.weight(1f))
                            }
                        }
                        HorizontalDivider()
                        OutlinedButton(onClick = { setup = true }, modifier = Modifier.fillMaxWidth()) {
                            PhoneText("Set up wallpaper on TV", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    photoMessage?.let { PhoneText(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    if (connection) {
        ConnectionDialog(remote, bluetooth, devices, discoveryError, resolving, resolutionError, selectTv) {
            connection = false
            cancelResolution()
            if (remote.waitingForCode || remote.busy) remote.disconnect()
            if (bluetooth?.ready != true) bluetooth?.close()
        }
    }
    if (themes) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { themes = false },
            title = { PhoneText("Appearance", size = 24, bold = true) },
            text = {
                Column {
                    for ((value, label) in listOf("system" to "Use system setting", "light" to "Light", "dark" to "Dark")) {
                        androidx.compose.material3.TextButton(onClick = { setAppearance(value); themes = false },
                            modifier = Modifier.fillMaxWidth()) {
                            PhoneText(label, bold = appearance == value)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themes = false }) { PhoneText("Close") } },
        )
    }
}

@Composable
internal fun PhoneCard(
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun PreviewTile(
    uri: Uri,
    index: Int,
    loadPreview: (Uri) -> ImageBitmap?,
    remove: () -> Unit,
    modifier: Modifier,
) {
    val preview by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) { loadPreview(uri) }
    }
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val image = preview
            if (image != null) {
                Image(image, "Wallpaper photo $index", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                PhoneText("Photo $index")
            }
        }
        TextButton(onClick = remove) { PhoneText("Remove photo $index", color = MaterialTheme.colorScheme.primary) }
    }
}

@Composable
internal fun PhoneText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    size: Int = 16,
    bold: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        fontFamily = LocalPersonalizationFont.current,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    )
}
