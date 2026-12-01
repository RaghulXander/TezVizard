package dev.tezvizard.remote

import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.content.pm.PackageManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class RemoteGlyph(val icon: Int) {
    Menu(R.drawable.ic_remote_menu),
    RemoteControl(R.drawable.ic_nav_remote),
    Wallpaper(R.drawable.ic_nav_wallpaper),
    Appearance(R.drawable.ic_nav_appearance),
    Profile(R.drawable.ic_nav_profile),
    Connect(R.drawable.ic_remote_connect),
    Settings(R.drawable.ic_remote_settings),
    AppGrid(R.drawable.ic_remote_app_grid),
    Accessibility(R.drawable.ic_remote_accessibility),
    Wifi(R.drawable.ic_remote_wifi),
    StockHome(dev.tezvizard.personalization.R.drawable.ic_stock_home),
    Mic(R.drawable.ic_remote_mic),
    Exit(R.drawable.ic_remote_exit),
    Play(R.drawable.ic_remote_play),
    Folder(R.drawable.ic_remote_folder),
    SeekBack(R.drawable.ic_remote_seek_back),
    SeekForward(R.drawable.ic_remote_seek_forward),
    Power(R.drawable.ic_remote_power),
    Back(R.drawable.ic_remote_back),
    Home(R.drawable.ic_remote_home),
    Up(R.drawable.ic_remote_up),
    Down(R.drawable.ic_remote_down),
    Left(R.drawable.ic_remote_left),
    Right(R.drawable.ic_remote_right),
    Plus(R.drawable.ic_remote_plus),
    Minus(R.drawable.ic_remote_minus),
    Mute(R.drawable.ic_remote_mute),
    PlayPause(R.drawable.ic_remote_play_pause),
}

@Composable
internal fun RemoteIcon(glyph: RemoteGlyph, color: Color, modifier: Modifier = Modifier.size(27.dp)) {
    Icon(painterResource(glyph.icon), contentDescription = null, modifier = modifier, tint = color)
}

@Composable
internal fun RemotePanel(
    ready: Boolean,
    wifi: Boolean,
    shortcutsReady: Boolean,
    voiceLabel: String,
    voice: () -> Unit,
    shortcut: (String) -> Unit,
    volume: TvVolume?,
    layout: ShortcutLayout,
    send: (Int) -> Unit,
) {
    val view = LocalView.current
    val dispatch: (Int) -> Unit = { code ->
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        send(code)
    }
    val jump: (String) -> Unit = { screen ->
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        shortcut(screen)
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val wide = maxWidth >= 560.dp && maxHeight < 540.dp
        val pad = minOf((maxWidth - 48.dp).coerceAtLeast(0.dp), if (wide) 236.dp else 248.dp)
        val groupSpace = ((maxHeight - 530.dp) / 8).coerceIn(16.dp, 30.dp)
        val body = Modifier.widthIn(max = if (wide) 760.dp else 460.dp).fillMaxWidth()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 20.dp)
        if (wide) {
            Row(body, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PowerAndAssistant(ready && wifi, voiceLabel, voice, dispatch, shortcutsReady, jump, layout.tools)
                    DirectionPad(pad, ready, dispatch)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NavigationKeys(ready, dispatch)
                    VolumeKeys(ready, volume, dispatch)
                    AppShortcuts(shortcutsReady, layout.apps, shortcut)
                    MediaControls(ready, dispatch)
                }
            }
        } else {
            Column(body, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(groupSpace)) {
                PowerAndAssistant(ready && wifi, voiceLabel, voice, dispatch, shortcutsReady, jump, layout.tools)
                DirectionPad(pad, ready, dispatch)
                NavigationKeys(ready, dispatch)
                VolumeKeys(ready, volume, dispatch)
                AppShortcuts(shortcutsReady, layout.apps, shortcut)
                MediaControls(ready, dispatch)
            }
        }
    }
}

@Composable
private fun PowerAndAssistant(
    enabled: Boolean, voiceLabel: String, voice: () -> Unit, send: (Int) -> Unit,
    shortcutsReady: Boolean, jump: (String) -> Unit, tools: List<String>,
) {
    val colors = MaterialTheme.colorScheme
    if (tools.isNotEmpty()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            for (id in tools) {
                when (id) {
                    "power" -> Key(RemoteGlyph.Power, "Power", KeyEvent.KEYCODE_POWER, enabled, send, tint = colors.error, shape = ShortcutTileShape)
                    else -> SystemShortcut(toolGlyph(id), toolOptions.getValue(id), shortcutsReady) { jump(id) }
                }
            }
        }
    }
    Row(
        Modifier.height(48.dp).clip(RoundedCornerShape(26.dp)).background(colors.primaryContainer)
            .clickable(enabled = enabled, role = Role.Button, onClick = voice)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        val color = colors.onPrimaryContainer.copy(alpha = if (enabled) 1f else .48f)
        RemoteIcon(RemoteGlyph.Mic, color, Modifier.size(22.dp))
        PhoneText(voiceLabel, color = color, size = 14, bold = true)
    }
}

@Composable
private fun SystemShortcut(glyph: RemoteGlyph, label: String, enabled: Boolean, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(48.dp).clip(ShortcutTileShape).background(colors.surfaceVariant)
            .border(1.dp, colors.outlineVariant, ShortcutTileShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = click)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        RemoteIcon(glyph, colors.onSurface.copy(alpha = if (enabled) 1f else .45f))
    }
}

@Composable
private fun NavigationKeys(ready: Boolean, send: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Key(RemoteGlyph.Back, "Back", KeyEvent.KEYCODE_BACK, ready, send, Modifier.weight(1f).height(54.dp), caption = true)
        Key(RemoteGlyph.Home, "Home", KeyEvent.KEYCODE_HOME, ready, send, Modifier.weight(1f).height(54.dp), caption = true)
        Key(RemoteGlyph.Exit, "Exit", KeyEvent.KEYCODE_ESCAPE, ready, send, Modifier.weight(1f).height(54.dp), caption = true)
    }
}

@Composable
private fun DirectionPad(diameter: Dp, ready: Boolean, send: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val inset = diameter * .032f
    val edge = diameter * .039f
    val target = diameter * .30f
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .93f else 1f, tween(110), label = "Select feedback")
    Box(
        Modifier.size(diameter).clip(CircleShape).background(colors.surface)
            .border(1.dp, colors.outlineVariant, CircleShape).padding(inset),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().clip(CircleShape)
            .background(Brush.radialGradient(listOf(colors.surfaceVariant, colors.surface)))
            .border(1.dp, colors.outlineVariant, CircleShape))
        Key(RemoteGlyph.Up, "Up", KeyEvent.KEYCODE_DPAD_UP, ready, send,
            Modifier.align(Alignment.TopCenter).padding(top = edge).size(target), bare = true)
        Key(RemoteGlyph.Down, "Down", KeyEvent.KEYCODE_DPAD_DOWN, ready, send,
            Modifier.align(Alignment.BottomCenter).padding(bottom = edge).size(target), bare = true)
        Key(RemoteGlyph.Left, "Left", KeyEvent.KEYCODE_DPAD_LEFT, ready, send,
            Modifier.align(Alignment.CenterStart).padding(start = edge).size(target), bare = true)
        Key(RemoteGlyph.Right, "Right", KeyEvent.KEYCODE_DPAD_RIGHT, ready, send,
            Modifier.align(Alignment.CenterEnd).padding(end = edge).size(target), bare = true)
        val accent = if (ready) colors.tertiaryContainer else colors.surfaceVariant
        Box(
            Modifier.size(diameter * .32f)
                .border(2.dp, colors.outlineVariant, CircleShape).padding(4.dp)
                .clip(CircleShape)
                .clickable(enabled = ready, role = Role.Button, interactionSource = press, indication = null) {
                    send(KeyEvent.KEYCODE_DPAD_CENTER)
                }
                .semantics { contentDescription = "Select" },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
                .background(accent, CircleShape), contentAlignment = Alignment.Center) {
                PhoneText("OK", color = if (ready) colors.onTertiaryContainer else colors.onSurfaceVariant.copy(alpha = .55f),
                    size = 22, bold = true)
            }
        }
    }
}

@Composable
private fun VolumeKeys(ready: Boolean, volume: TvVolume?, send: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val controlHeight = 64.dp
    var mutePresses by remember { mutableIntStateOf(0) }
    var muteRequested by remember { mutableStateOf(false) }
    LaunchedEffect(mutePresses, ready, volume) {
        muteRequested = ready && volume == null && mutePresses > 0
        if (muteRequested) {
            delay(1600)
            muteRequested = false
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.weight(2f).height(controlHeight).clip(shape).background(colors.surfaceVariant)
            .border(1.dp, colors.outlineVariant, shape),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Key(RemoteGlyph.Minus, "Volume down", KeyEvent.KEYCODE_VOLUME_DOWN, ready, send,
                Modifier.width(48.dp).height(controlHeight), bare = true)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val label = when {
                    muteRequested -> "Mute requested"
                    volume == null -> "Volume"
                    volume.muted -> "Muted · ${volume.level}/${volume.maximum}"
                    else -> "${volume.level} / ${volume.maximum}"
                }
                PhoneText(label, size = 12, bold = true, color = colors.onSurfaceVariant)
                if (volume != null) {
                    LinearProgressIndicator(
                        progress = { volume.level.toFloat() / volume.maximum },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = colors.primary,
                        trackColor = colors.outlineVariant,
                    )
                }
            }
            Key(RemoteGlyph.Plus, "Volume up", KeyEvent.KEYCODE_VOLUME_UP, ready, send,
                Modifier.width(48.dp).height(controlHeight), bare = true)
        }
        Key(
            RemoteGlyph.Mute, if (volume?.muted == true) "Unmute" else "Mute", KeyEvent.KEYCODE_VOLUME_MUTE,
            ready, { code -> mutePresses++; send(code) },
            Modifier.weight(1f).height(controlHeight).semantics {
                stateDescription = when (volume?.muted) {
                    true -> "Muted"
                    false -> "Sound on"
                    null -> "Mute state unknown"
                }
            },
            tint = if (volume?.muted == true) colors.onErrorContainer else colors.onSurface,
            active = volume?.muted == true,
            caption = volume?.muted == true,
            shape = shape,
        )
    }
}

internal data class AppShortcut(val id: String, val label: String, val packageName: String?, val glyph: RemoteGlyph)
internal val tvShortcuts = listOf(
    AppShortcut("youtube", "YouTube", "com.google.android.youtube", RemoteGlyph.Play),
    AppShortcut("prime", "Prime", "com.amazon.avod.thirdpartyclient", RemoteGlyph.Play),
    AppShortcut("hotstar", "Hotstar", "in.startv.hotstar", RemoteGlyph.Play),
    AppShortcut("netflix", "Netflix", "com.netflix.mediaclient", RemoteGlyph.Play),
    AppShortcut("files", "Files", null, RemoteGlyph.Folder),
    AppShortcut("zee5", "ZEE5", "com.graymatrix.did", RemoteGlyph.Play),
    AppShortcut("sony", "Sony LIV", "com.sonyliv", RemoteGlyph.Play),
    AppShortcut("spotify", "Spotify", "com.spotify.music", RemoteGlyph.Play),
    AppShortcut("vlc", "VLC", "org.videolan.vlc", RemoteGlyph.Play),
    AppShortcut("playstore", "Play Store", "com.android.vending", RemoteGlyph.AppGrid),
)
private val tvShortcutsById = tvShortcuts.associateBy(AppShortcut::id)

@Composable
private fun AppShortcuts(ready: Boolean, ids: List<String>, open: (String) -> Unit) {
    if (ids.isEmpty()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (app in ids.mapNotNull(tvShortcutsById::get)) {
            Column(
                Modifier.weight(1f).clip(ShortcutTileShape).clickable(enabled = ready, role = Role.Button) { open(app.id) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppShortcutMark(app, ready, Modifier.size(44.dp))
                PhoneText(app.label, color = MaterialTheme.colorScheme.onBackground, size = 12)
            }
        }
    }
}

@Composable
internal fun AppShortcutMark(app: AppShortcut, enabled: Boolean, modifier: Modifier) {
    val packageManager = LocalContext.current.packageManager
    val icon by produceState<ImageBitmap?>(null, app.packageName, packageManager) {
        value = app.packageName?.let { name ->
            withContext(Dispatchers.IO) {
                try {
                    packageManager.getApplicationIcon(name).toBitmap(96, 96).asImageBitmap()
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    Box(modifier.clip(ShortcutTileShape).background(colors.surfaceVariant)
        .border(1.dp, colors.outlineVariant, ShortcutTileShape).padding(4.dp),
        contentAlignment = Alignment.Center) {
        val original = icon
        if (original != null) {
            Image(original, null, Modifier.fillMaxSize(), alpha = if (enabled) 1f else .55f)
        } else {
            RemoteIcon(app.glyph, colors.onSurfaceVariant.copy(alpha = if (enabled) 1f else .55f), Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MediaControls(ready: Boolean, send: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.surface)
        .border(1.dp, colors.outlineVariant, RoundedCornerShape(28.dp)).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Key(RemoteGlyph.SeekBack, "Seek backward", KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD, ready, send, Modifier.weight(1f).height(62.dp), bare = true)
        Key(RemoteGlyph.PlayPause, "Play or pause", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, ready, send, Modifier.weight(1f).height(62.dp))
        Key(RemoteGlyph.SeekForward, "Seek forward", KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD, ready, send, Modifier.weight(1f).height(62.dp), bare = true)
    }
}

@Composable
private fun Key(
    glyph: RemoteGlyph, label: String, code: Int, enabled: Boolean, send: (Int) -> Unit,
    modifier: Modifier = Modifier.size(48.dp), bare: Boolean = false, tint: Color = MaterialTheme.colorScheme.onSurface,
    caption: Boolean = false,
    active: Boolean = false,
    shape: RoundedCornerShape = RoundedCornerShape(18.dp),
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (enabled) tint else colors.onSurfaceVariant.copy(alpha = .48f)
    Box(
        modifier.clip(shape)
            .then(if (bare) Modifier else Modifier.background(if (active) colors.errorContainer else colors.surfaceVariant)
                .border(1.dp, colors.outlineVariant, shape))
            .clickable(enabled = enabled, role = Role.Button) { send(code) }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (caption) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RemoteIcon(glyph, ink, Modifier.size(24.dp))
                PhoneText(label, color = ink, size = 11)
            }
        } else {
            val size = when (glyph) {
                RemoteGlyph.Up, RemoteGlyph.Down, RemoteGlyph.Left, RemoteGlyph.Right -> 38.dp
                else -> if (bare) 30.dp else 27.dp
            }
            RemoteIcon(glyph, ink, Modifier.size(size))
        }
    }
}
