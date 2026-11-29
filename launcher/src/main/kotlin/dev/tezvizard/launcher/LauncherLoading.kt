package dev.tezvizard.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tezvizard.personalization.TezVizardMark
import kotlinx.coroutines.delay

@Composable
internal fun LauncherLoading() {
    var activeDot by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(230)
            activeDot = (activeDot + 1) % 3
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0B141B))) {
        TezVizardMark(Modifier.align(Alignment.Center).size(128.dp))
        Canvas(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).size(54.dp, 12.dp)
                .semantics { contentDescription = "Loading TV apps" },
        ) {
            repeat(3) { index ->
                drawCircle(
                    color = Color(0xFFFFCA80).copy(alpha = if (index == activeDot) 1f else 0.4f),
                    radius = 4.dp.toPx(),
                    center = Offset((7 + 20 * index).dp.toPx(), size.height / 2f),
                )
            }
        }
    }
}
