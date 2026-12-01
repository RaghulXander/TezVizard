package dev.tezvizard.launcher

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import dev.tezvizard.personalization.TezVizardBrandFont
import kotlinx.coroutines.delay

@Composable
@OptIn(ExperimentalTvMaterial3Api::class)
internal fun LauncherLoading(season: TvSeason) {
    val flight = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        flight.animateTo(1f, tween(durationMillis = 860, easing = LinearOutSlowInEasing))
    }
    var activeDot by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(230)
            activeDot = (activeDot + 1) % 3
        }
    }
    val dot = if (season == TvSeason.OFF) Color(0xFF87F3D8) else season.tint
    val glow = if (season == TvSeason.OFF) Color(0xFF42334E) else lerp(Color(0xFF161320), season.tint, .27f)
    Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(glow, Color(0xFF161320))))) {
        Image(painterResource(R.drawable.tezvizard_splash_mark), null, Modifier.align(Alignment.Center).size(128.dp))
        Image(
            painterResource(R.drawable.tezvizard_rocket), null,
            Modifier.align(Alignment.Center).size(40.dp).graphicsLayer {
                val fraction = flight.value
                translationX = (14 + 100 * fraction).dp.toPx()
                translationY = (-12 - 92 * fraction).dp.toPx()
                scaleX = .60f + fraction * .40f
                scaleY = scaleX
                alpha = minOf(fraction * 12f, (1f - fraction) * 5f, 1f)
            },
        )
        if (season != TvSeason.OFF) {
            Text(season.greeting, Modifier.align(Alignment.Center).offset(y = 88.dp),
                color = dot, fontSize = 25.sp, fontFamily = TezVizardBrandFont)
        }
        Canvas(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).size(54.dp, 12.dp)
                .semantics { contentDescription = "Loading TV apps" },
        ) {
            repeat(3) { index ->
                drawCircle(
                    color = dot.copy(alpha = if (index == activeDot) 1f else 0.4f),
                    radius = 4.dp.toPx(),
                    center = Offset((7 + 20 * index).dp.toPx(), size.height / 2f),
                )
            }
        }
    }
}
