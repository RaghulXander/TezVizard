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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvMemoryDialog(
    accent: Color,
    lowMemoryMode: Boolean,
    memoryPressure: Boolean,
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
    var sampleRequest by remember { mutableIntStateOf(0) }
    var memory by remember { mutableStateOf<ActivityManager.MemoryInfo?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sampleRequest, lowMemoryMode) {
        memory = withContext(Dispatchers.IO) {
            ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }
        }
    }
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
                HomeAction("Refresh", accent) { sampleRequest++ }
                HomeAction("Done", accent, close)
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MemorySection("Available RAM") {
                    val reading = memory
                    if (reading != null && reading.totalMem > 0) {
                        Text("${reading.availMem / 1_048_576} MB of ${reading.totalMem / 1_048_576} MB",
                            color = palette.ink, fontFamily = font, fontSize = 20.sp)
                        val available = (reading.availMem.toDouble() / reading.totalMem).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)).background(palette.track)) {
                            Box(Modifier.fillMaxWidth(available).height(6.dp).background(palette.progress))
                        }
                    } else {
                        Text(if (reading == null) "Reading available RAM…" else "Memory reading unavailable",
                            color = palette.secondary, fontFamily = font)
                    }
                    if (reading?.lowMemory == true) Text("Android reports low available memory.",
                        color = palette.secondary, fontFamily = font)
                }
                MemorySection("Launcher performance") {
                    Text("Low-memory mode uses small app icons and pauses wallpaper and video artwork.",
                        color = palette.secondary, fontFamily = font)
                    if (memoryPressure) {
                        Text("Automatic low-memory mode is active. TezVizard has paused artwork.",
                            color = palette.ink, fontFamily = font)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeAction(if (lowMemoryMode) "Keep low-memory: On" else "Keep low-memory: Off", accent) {
                            toggleLowMemoryMode()
                        }
                        HomeAction("Clear thumbnails", accent) {
                            clearTvThumbnailCache()
                            result = "Thumbnail cache cleared."
                            sampleRequest++
                        }
                    }
                    result?.let { Text(it, color = palette.ink, fontFamily = font) }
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
