package dev.tezvizard.launcher

import android.app.ActivityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvMemoryDialog(
    accent: Color,
    lowMemoryMode: Boolean,
    toggleLowMemoryMode: () -> Unit,
    recents: List<TvApp>,
    clearRecents: () -> Unit,
    appDetails: (TvApp) -> Unit,
    openSystemApps: () -> Unit,
    close: () -> Unit,
) {
    val manager = LocalContext.current.getSystemService(ActivityManager::class.java)
    val palette = LocalTvPalette.current
    val font = LocalPersonalizationFont.current
    fun readMemory() = ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }
    var memory by remember { mutableStateOf(readMemory()) }
    var result by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(20.dp).widthIn(max = 680.dp).fillMaxWidth()
                .clip(RoundedCornerShape(24.dp)).background(palette.panel).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Memory & performance", Modifier.weight(1f), color = palette.ink, fontFamily = font,
                    fontWeight = FontWeight.Bold, fontSize = 24.sp)
                HomeAction("Refresh", accent) { memory = readMemory() }
                HomeAction("Done", accent, close)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MemorySection("Available RAM") {
                    if (memory.totalMem > 0) {
                        Text("${memory.availMem / 1_048_576} MB of ${memory.totalMem / 1_048_576} MB",
                            color = palette.ink, fontFamily = font, fontSize = 20.sp)
                        val available = (memory.availMem.toDouble() / memory.totalMem).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)).background(palette.track)) {
                            Box(Modifier.fillMaxWidth(available).height(6.dp).background(palette.progress))
                        }
                    } else {
                        Text("Memory reading unavailable", color = palette.secondary, fontFamily = font)
                    }
                    if (memory.lowMemory) Text("Android reports low available memory.", color = palette.secondary, fontFamily = font)
                }
                MemorySection("Launcher performance") {
                    Text("Low-memory mode uses small app icons and pauses wallpaper and video artwork.",
                        color = palette.secondary, fontFamily = font)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeAction(if (lowMemoryMode) "Low-memory: On" else "Low-memory: Off", accent) {
                            toggleLowMemoryMode()
                            memory = readMemory()
                        }
                        HomeAction("Clear thumbnails", accent) {
                            clearTvThumbnailCache()
                            result = "Thumbnail cache cleared."
                            memory = readMemory()
                        }
                    }
                }
                MemorySection("Launcher recents") {
                    Text("Clear the Recent apps list on TezVizard Home.", color = palette.secondary, fontFamily = font)
                    HomeAction("Clear recent apps", accent, enabled = recents.isNotEmpty()) {
                        clearRecents()
                        result = "TezVizard recent apps cleared."
                    }
                }
                MemorySection("Android app settings") {
                    Text("Open an app’s settings to force stop it if needed.", color = palette.secondary, fontFamily = font)
                    HomeAction("Open Android Apps", accent, openSystemApps)
                    recents.forEach { app ->
                        HomeAction(app.label, accent) { appDetails(app) }
                    }
                }
                result?.let { Text(it, color = palette.ink, fontFamily = font) }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MemorySection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalTvPalette.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(palette.card).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = palette.ink, fontFamily = LocalPersonalizationFont.current,
            fontWeight = FontWeight.Bold, fontSize = 17.sp)
        content()
    }
}
