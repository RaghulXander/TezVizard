package dev.tezvizard.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont
import java.time.LocalDateTime
import kotlinx.coroutines.delay

private val welcomeLines = listOf(
    "Make room for a little joy today.",
    "Take a moment to enjoy the good things.",
    "Good stories make for good company.",
    "Slow down and enjoy what’s in front of you.",
    "Here’s to finding something worth watching.",
    "A little downtime can do you good.",
    "Make this moment yours.",
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvWelcome(name: String, season: TvSeason) {
    var localTime by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            localTime = LocalDateTime.now()
            delay(60_000L - System.currentTimeMillis() % 60_000L)
        }
    }
    val greeting = when (localTime.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
    val font = LocalPersonalizationFont.current
    val palette = LocalTvPalette.current
    val gradient = remember(palette, season) {
        val lead = if (season == TvSeason.OFF) palette.selected else lerp(palette.selected, season.tint, .15f)
        Brush.horizontalGradient(listOf(lead, palette.action, palette.panel))
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(gradient)
            .padding(horizontal = 28.dp, vertical = 21.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(
            if (name.isBlank()) greeting else "$greeting, $name",
            color = palette.ink, fontFamily = font, fontWeight = FontWeight.Bold,
            fontSize = 34.sp, lineHeight = 40.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            season.greeting.ifEmpty { welcomeLines[(localTime.dayOfYear - 1) % welcomeLines.size] },
            color = palette.secondary, fontFamily = font, fontSize = 16.sp, lineHeight = 21.sp, maxLines = 2,
        )
    }
}
