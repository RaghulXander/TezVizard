package dev.tezvizard.remote

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

internal val ShortcutTileShape = RoundedCornerShape(8.dp)

internal val toolOptions = linkedMapOf(
    "settings" to "TV settings", "wifi" to "TV Wi-Fi", "power" to "Power",
    "stock" to "Stock Home", "home" to "TezVizard Home",
    "display" to "Display", "sound" to "Sound", "applications" to "App settings",
    "accessibility" to "Accessibility",
)

internal fun toolGlyph(id: String): RemoteGlyph = when (id) {
    "wifi" -> RemoteGlyph.Wifi
    "power" -> RemoteGlyph.Power
    "stock" -> RemoteGlyph.StockHome
    "home" -> RemoteGlyph.Home
    "display" -> RemoteGlyph.StockHome
    "sound" -> RemoteGlyph.Mute
    "applications" -> RemoteGlyph.AppGrid
    "accessibility" -> RemoteGlyph.Accessibility
    else -> RemoteGlyph.Settings
}

internal data class ShortcutLayout(val tools: List<String>, val apps: List<String>) {
    fun save(preferences: SharedPreferences) {
        preferences.edit().putString("tool_shortcut_order", tools.joinToString(","))
            .putString("app_shortcut_order", apps.joinToString(",")).apply()
    }

    companion object {
        val default = ShortcutLayout(toolOptions.keys.take(4), tvShortcuts.take(5).map { it.id })

        fun read(preferences: SharedPreferences): ShortcutLayout {
            val tools = preferences.getString("tool_shortcut_order", null)
                ?.split(',')?.distinct()?.filter { it in toolOptions } ?: default.tools
            val apps = preferences.getString("app_shortcut_order", null)
                ?.split(',')?.distinct()?.filter { id -> tvShortcuts.any { it.id == id } } ?: default.apps
            return ShortcutLayout(tools, apps)
        }
    }
}

@Composable
internal fun ShortcutEditor(layout: ShortcutLayout, save: (ShortcutLayout) -> Unit, close: () -> Unit) {
    var draftTools by rememberSaveable { mutableStateOf(layout.tools.joinToString(",")) }
    var draftApps by rememberSaveable { mutableStateOf(layout.apps.joinToString(",")) }
    var editingApps by rememberSaveable { mutableStateOf(false) }
    val tools = draftTools.split(',').filter(String::isNotEmpty)
    val apps = draftApps.split(',').filter(String::isNotEmpty)
    val selected = if (editingApps) apps else tools
    val catalog = if (editingApps) tvShortcuts.associate { it.id to it.label } else toolOptions
    val change: (List<String>) -> Unit = {
        if (editingApps) draftApps = it.joinToString(",") else draftTools = it.joinToString(",")
    }
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            colors.primaryContainer, colors.background, colors.background,
        ))).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val tileHeight = (maxHeight * .135f).coerceIn(92.dp, 116.dp)
            val light = colors.background.luminance() > .5f
            val cancelInk = if (light) Color(0xFF9B303B) else Color(0xFFFFB8BF)
            val doneInk = if (light) Color(0xFF145D45) else Color(0xFF9BE3BE)
            val doneSurface = if (light) Color(0xFFD6EFE3) else Color(0xFF1E4036)
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    androidx.compose.material3.Text("Edit remote", Modifier.weight(1f),
                        color = colors.onBackground, fontFamily = dev.tezvizard.personalization.LocalPersonalizationFont.current,
                        fontSize = 21.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = close, contentPadding = PaddingValues(horizontal = 9.dp)) {
                        PhoneText("Cancel", color = cancelInk, size = 15, bold = true)
                    }
                    TextButton(
                        onClick = { save(ShortcutLayout(tools, apps)); close() },
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(doneSurface),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) { PhoneText("Done", color = doneInk, size = 15, bold = true) }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surface),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(false to "Controls", true to "Apps").forEach { (value, label) ->
                        TextButton(onClick = { editingApps = value },
                            modifier = Modifier.weight(1f).padding(4.dp).clip(RoundedCornerShape(15.dp))
                                .background(if (editingApps == value) colors.secondaryContainer else colors.surface)) {
                            PhoneText(label, color = if (editingApps == value) colors.onSecondaryContainer else colors.onSurface,
                                bold = editingApps == value)
                        }
                    }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        PhoneText("On your remote", Modifier.weight(1f), color = colors.onBackground, size = 19, bold = true)
                        PhoneText("${selected.size} / 5", color = colors.onSurfaceVariant, size = 13)
                    }
                    if (selected.isEmpty()) {
                        PhoneText("Add a tile from below.", color = colors.onSurfaceVariant, size = 13)
                    } else {
                        PhoneText(
                            if (editingApps) "Hold and drag to move. Tap − to remove."
                            else "Swipe to browse. Hold and drag to move.",
                            color = colors.onSurfaceVariant, size = 13,
                        )
                        ShortcutGrid(selected, catalog, true, true, tileHeight, !editingApps, change) { id -> change(selected - id) }
                    }
                    val available = catalog.keys.filterNot { it in selected }
                    if (available.isNotEmpty()) {
                        PhoneText("Available tiles", color = colors.onBackground, size = 19, bold = true)
                        ShortcutGrid(available, catalog, false, selected.size < 5, tileHeight, !editingApps, {}) { id ->
                            if (selected.size < 5) change(selected + id)
                        }
                    }
                    PhoneText("The directional pad stays on the remote.", color = colors.onSurfaceVariant, size = 13)
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

private fun reorderTiles(ids: List<String>, tile: String, to: Int): List<String> {
    val from = ids.indexOf(tile)
    if (from < 0 || to !in ids.indices || from == to) return ids
    return ids.toMutableList().apply { add(to, removeAt(from)) }
}

@Composable
private fun ShortcutGrid(
    ids: List<String>, catalog: Map<String, String>, active: Boolean, enabled: Boolean,
    tileHeight: Dp, horizontal: Boolean, reorder: (List<String>) -> Unit, tap: (String) -> Unit,
) {
    var moving by remember { mutableStateOf<String?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    val currentIds by rememberUpdatedState(ids)
    val currentReorder by rememberUpdatedState(reorder)
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val visibleColumns = if (maxWidth < 350.dp) 3 else 4
        val columns = if (horizontal) ids.size.coerceAtLeast(1) else visibleColumns
        val gap = 10.dp
        val size = (maxWidth - gap * (visibleColumns - 1)) / visibleColumns
        val scroll = rememberScrollState()
        val strideX = with(density) { (size + gap).toPx() }
        val strideY = with(density) { (tileHeight + gap).toPx() }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            ids.chunked(columns).forEachIndexed { row, tiles ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    modifier = if (horizontal) Modifier.fillMaxWidth().horizontalScroll(scroll)
                    else Modifier.zIndex(if (moving in tiles) 1f else 0f),
                ) {
                    for ((column, id) in tiles.withIndex()) {
                        key(id) {
                            val index = row * columns + column
                            val label = catalog.getValue(id)
                            val isMoving = moving == id
                            val dragModifier = if (active) Modifier.pointerInput(id, strideX, strideY, columns) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { moving = id; drag = Offset.Zero },
                                    onDragCancel = { moving = null; drag = Offset.Zero },
                                    onDragEnd = {
                                        val position = currentIds.indexOf(id)
                                        if (position >= 0) {
                                            val nextColumn = (position % columns + (drag.x / strideX).roundToInt()).coerceIn(0, columns - 1)
                                            val nextRow = if (horizontal) 0 else
                                                (position / columns + (drag.y / strideY).roundToInt()).coerceAtLeast(0)
                                            val target = (nextRow * columns + nextColumn).coerceAtMost(currentIds.lastIndex)
                                            currentReorder(reorderTiles(currentIds, id, target))
                                        }
                                        moving = null
                                        drag = Offset.Zero
                                    },
                                ) { change, amount -> change.consume(); drag += amount }
                            } else Modifier
                            Box(
                                Modifier.width(size).height(tileHeight).zIndex(if (isMoving) 1f else 0f)
                                    .graphicsLayer {
                                        translationX = if (isMoving) drag.x else 0f
                                        translationY = if (isMoving && !horizontal) drag.y else 0f
                                        scaleX = if (isMoving) 1.06f else 1f
                                        scaleY = scaleX
                                    }
                                    .clip(ShortcutTileShape).background(if (active) colors.surface else colors.surfaceVariant)
                                    .then(dragModifier)
                                    .clickable(enabled = enabled, role = Role.Button, onClickLabel = if (active) "Remove $label" else "Add $label") { tap(id) }
                                    .semantics {
                                        if (active) customActions = buildList {
                                            if (index > 0) add(CustomAccessibilityAction("Move earlier") {
                                                reorder(reorderTiles(ids, id, index - 1)); true
                                            })
                                            if (index < ids.lastIndex) add(CustomAccessibilityAction("Move later") {
                                                reorder(reorderTiles(ids, id, index + 1)); true
                                            })
                                        }
                                    },
                            ) {
                                Column(Modifier.align(Alignment.Center).padding(top = 16.dp, start = 4.dp, end = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ShortcutSymbol(id, colors.primary)
                                    androidx.compose.material3.Text(label, color = colors.onSurface, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                                }
                                Box(
                                    Modifier.align(Alignment.TopStart).size(48.dp)
                                        .clickable(enabled = enabled, role = Role.Button) { tap(id) }
                                        .semantics { contentDescription = if (active) "Remove $label" else "Add $label" },
                                    contentAlignment = Alignment.TopStart,
                                ) {
                                    Box(Modifier.padding(6.dp).size(24.dp)
                                        .background(if (active) colors.errorContainer else colors.primaryContainer, ShortcutTileShape),
                                        contentAlignment = Alignment.Center) {
                                        PhoneText(if (active) "−" else "+",
                                            color = if (active) colors.onErrorContainer else colors.onPrimaryContainer,
                                            size = 16, bold = true)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutSymbol(id: String, tint: Color) {
    val glyph = if (id in toolOptions) toolGlyph(id) else null
    if (glyph != null) {
        RemoteIcon(glyph, tint, Modifier.size(27.dp))
    } else {
        val app = tvShortcuts.firstOrNull { it.id == id } ?: return
        AppShortcutMark(app, true, Modifier.size(28.dp))
    }
}
