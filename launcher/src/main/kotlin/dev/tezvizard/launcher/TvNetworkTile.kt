package dev.tezvizard.launcher

import android.net.TrafficStats
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont
import java.text.NumberFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class TrafficSample(val down: Long, val up: Long, val time: Long) {
    fun available() = down >= 0 && up >= 0
}

private suspend fun readTraffic() = withContext(Dispatchers.IO) {
    TrafficSample(TrafficStats.getTotalRxBytes(), TrafficStats.getTotalTxBytes(), SystemClock.elapsedRealtime())
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvNetworkTile(active: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalTvPalette.current
    val font = LocalPersonalizationFont.current
    val format = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 } }
    var rates by remember(active) { mutableStateOf<Pair<String, String>?>(null) }
    var unavailable by remember(active) { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var previous = readTraffic()
        while (previous.available()) {
            delay(2_000)
            val current = readTraffic()
            val elapsed = current.time - previous.time
            rates = if (current.available() && elapsed > 0 && current.down >= previous.down && current.up >= previous.up) {
                formatRate(current.down - previous.down, elapsed, format) to
                    formatRate(current.up - previous.up, elapsed, format)
            } else null
            previous = current
        }
        unavailable = true
    }
    Column(
        modifier.background(palette.panel, RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Network activity", color = palette.ink, fontFamily = font, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (unavailable) {
            Text("Unavailable on this TV", color = palette.secondary, fontFamily = font, fontSize = 13.sp)
        } else {
            val current = rates
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Download", color = palette.secondary, fontFamily = font, fontSize = 13.sp)
                Text(current?.first ?: "—", color = palette.ink, fontFamily = font, fontSize = 14.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Upload", color = palette.secondary, fontFamily = font, fontSize = 13.sp)
                Text(current?.second ?: "—", color = palette.ink, fontFamily = font, fontSize = 14.sp)
            }
        }
    }
}

private fun formatRate(bytes: Long, elapsedMs: Long, format: NumberFormat): String {
    val kbps = bytes * 8.0 / elapsedMs
    return when {
        kbps >= 1_000_000 -> "${format.format(kbps / 1_000_000)} Gbps"
        kbps >= 1_000 -> "${format.format(kbps / 1_000)} Mbps"
        else -> "${format.format(kbps)} kbps"
    }
}
