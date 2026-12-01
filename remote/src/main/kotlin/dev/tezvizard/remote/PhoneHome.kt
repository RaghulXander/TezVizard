package dev.tezvizard.remote

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tezvizard.personalization.LocalPersonalizationFont
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun PhoneHome(
    personalize: () -> Unit,
    appearance: String,
    lightMode: Boolean,
    shortcutLayout: ShortcutLayout,
    saveShortcuts: (ShortcutLayout) -> Unit,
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
    var editShortcuts by rememberSaveable { mutableStateOf(false) }
    var themes by rememberSaveable { mutableStateOf(false) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) remote.toggleVoice() else remote.send(KeyEvent.KEYCODE_VOICE_ASSIST)
    }
    val voice = {
        when {
            !remote.voiceReady -> remote.send(KeyEvent.KEYCODE_VOICE_ASSIST)
            remote.voiceActive || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED -> remote.toggleVoice()
            else -> microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val ready = remote.ready || bluetooth?.ready == true
    val showConnection = { openConnectionSetup(); connection = true }
    val view = LocalView.current
    DisposableEffect(view, ready, wallpapers) {
        val previous = view.keepScreenOn
        if (ready && !wallpapers) view.keepScreenOn = true
        onDispose { view.keepScreenOn = previous }
    }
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
                    Image(painterResource(R.drawable.tezvizard_remote_icon), null, Modifier.size(40.dp))
                    PhoneText("TezVizard", size = 24, bold = true)
                }
                NavigationDrawerItem(label = { PhoneText("Remote") },
                    icon = { RemoteIcon(RemoteGlyph.RemoteControl, LocalContentColor.current, Modifier.size(22.dp)) }, selected = !wallpapers,
                    onClick = { wallpapers = false; scope.launch { drawer.close() } })
                NavigationDrawerItem(label = { PhoneText("Wallpapers") },
                    icon = { RemoteIcon(RemoteGlyph.Wallpaper, LocalContentColor.current, Modifier.size(22.dp)) }, selected = wallpapers,
                    onClick = { wallpapers = true; scope.launch { drawer.close() } })
                NavigationDrawerItem(label = { PhoneText("Connect to TV") },
                    icon = { RemoteIcon(RemoteGlyph.Connect, LocalContentColor.current, Modifier.size(22.dp)) }, selected = false,
                    onClick = { scope.launch { drawer.close(); showConnection() } })
                NavigationDrawerItem(label = { PhoneText("Customize remote") },
                    icon = { RemoteIcon(RemoteGlyph.AppGrid, LocalContentColor.current, Modifier.size(22.dp)) }, selected = false,
                    onClick = { scope.launch { drawer.close(); editShortcuts = true } })
                NavigationDrawerItem(label = { PhoneText("Appearance") },
                    icon = { RemoteIcon(RemoteGlyph.Appearance, LocalContentColor.current, Modifier.size(22.dp)) }, selected = false,
                    onClick = { scope.launch { drawer.close(); themes = true } })
                NavigationDrawerItem(label = { PhoneText("Personalize") },
                    icon = { RemoteIcon(RemoteGlyph.Profile, LocalContentColor.current, Modifier.size(22.dp)) }, selected = false,
                    onClick = { scope.launch { drawer.close(); personalize() } })
            }
        },
    ) {
        val colors = MaterialTheme.colorScheme
        val background = remember(lightMode, colors.background) {
            if (lightMode) {
                Brush.verticalGradient(listOf(Color(0xFFF5F1E8), colors.background, Color(0xFFE7F2EF)))
            } else {
                Brush.verticalGradient(listOf(Color(0xFF172B30), colors.background, colors.background))
            }
        }
        Column(Modifier.fillMaxSize().background(background).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = { scope.launch { drawer.open() } },
                    modifier = Modifier.semantics { contentDescription = "Open menu" }) {
                    RemoteIcon(RemoteGlyph.Menu, MaterialTheme.colorScheme.onBackground)
                }
                Image(painterResource(R.drawable.tezvizard_remote_icon), null, Modifier.size(32.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (wallpapers) "Wallpapers" else if (remote.ready) remote.savedName ?: "TV remote"
                        else "TV remote",
                        fontSize = 21.sp, fontFamily = LocalPersonalizationFont.current,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (!wallpapers && ready) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(6.dp).background(Color(0xFF45AE79), CircleShape))
                            PhoneText(if (remote.ready) "Wi-Fi connected" else "Bluetooth connected",
                                size = 12, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (!wallpapers) {
                    TextButton(onClick = { editShortcuts = true }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        PhoneText("Edit", color = MaterialTheme.colorScheme.primary, size = 14, bold = true)
                    }
                }
                TextButton(onClick = showConnection,
                    modifier = Modifier.semantics { contentDescription = "TV connection" }) {
                    RemoteIcon(RemoteGlyph.Connect, MaterialTheme.colorScheme.primary, Modifier.size(18.dp))
                    Spacer(Modifier.size(5.dp))
                    PhoneText(when {
                        ready -> "TV"
                        remote.busy -> "Connecting"
                        else -> "Connect"
                    }, color = MaterialTheme.colorScheme.primary, size = 14, bold = true)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (!wallpapers) {
                RemotePanel(
                    ready, wifi = remote.ready, shortcutsReady = remote.shortcutsReady,
                    voiceLabel = remote.voiceLabel, voice = voice, shortcut = remote::shortcut,
                    volume = remote.volume,
                    layout = shortcutLayout,
                ) { code ->
                    when {
                        bluetooth?.ready == true -> bluetooth.send(code)
                        code == KeyEvent.KEYCODE_HOME && remote.shortcutsReady -> remote.shortcut("home")
                        else -> remote.send(code)
                    }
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
    if (editShortcuts) ShortcutEditor(shortcutLayout, saveShortcuts) { editShortcuts = false }
    if (themes) {
        PhonePanel("Appearance", "Done", { themes = false }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PhoneText("Follow system theme", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                Switch(
                    checked = appearance == "system",
                    onCheckedChange = { enabled ->
                        setAppearance(if (enabled) "system" else if (lightMode) "light" else "dark")
                    },
                    modifier = Modifier.semantics { contentDescription = "Follow system theme" },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PhoneText("Dark mode", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                Switch(
                    checked = !lightMode,
                    enabled = appearance != "system",
                    onCheckedChange = { setAppearance(if (it) "dark" else "light") },
                    modifier = Modifier.semantics { contentDescription = "Dark mode" },
                )
            }
        }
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
    var preview by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri, loadPreview) {
        preview = withContext(Dispatchers.IO) { loadPreview(uri) }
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
