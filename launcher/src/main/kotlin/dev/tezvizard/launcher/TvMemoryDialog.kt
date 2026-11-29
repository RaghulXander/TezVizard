package dev.tezvizard.launcher

import android.app.ActivityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import androidx.compose.ui.window.Dialog

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvMemoryDialog(accent: Color, close: () -> Unit) {
    val manager = LocalContext.current.getSystemService(ActivityManager::class.java)
    val palette = LocalTvPalette.current
    var memory by remember { mutableStateOf(ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }) }
    var cleared by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().background(palette.panel, RoundedCornerShape(22.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("TV memory", color = palette.ink)
            Text("${memory.availMem / 1_048_576} MB available · ${memory.totalMem / 1_048_576} MB total", color = palette.ink)
            Text(if (cleared) "TezVizard thumbnail cache cleared."
                else "Android manages other apps’ memory.", color = palette.secondary)
            HomeAction("Clear TezVizard thumbnails", accent) {
                clearTvThumbnailCache()
                cleared = true
                memory = ActivityManager.MemoryInfo().also { manager?.getMemoryInfo(it) }
            }
            HomeAction("Done", accent, close)
        }
    }
}
