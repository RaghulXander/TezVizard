package dev.tezvizard.launcher

import android.content.SharedPreferences
import android.net.Uri
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.tezvizard.personalization.LocalPersonalizationFont
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Date
import kotlin.math.roundToInt

internal class TvWeather(private val preferences: SharedPreferences, private val scope: CoroutineScope) {
    var city by mutableStateOf(preferences.getString("weather_city", "").orEmpty())
        private set
    var summary by mutableStateOf<String?>(null)
        private set
    private var job: Job? = null
    private var updatedAt: Long? = null
    private val refreshInterval = 30 * 60 * 1000L

    fun updateCity(value: String) {
        city = value.trim().take(80)
        updatedAt = null
        summary = null
        preferences.edit().putString("weather_city", city).apply()
        refresh()
    }

    fun refresh() {
        pause()
        val name = city
        if (name.isBlank()) return
        job = scope.launch {
            updatedAt?.let { last ->
                val remaining = refreshInterval - (SystemClock.elapsedRealtime() - last)
                if (remaining > 0) delay(remaining)
            }
            var coordinates: JSONObject? = null
            while (isActive) {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val place = coordinates ?: json(
                            "https://geocoding-api.open-meteo.com/v1/search?count=1&name=${Uri.encode(name)}",
                        ).optJSONArray("results")?.optJSONObject(0) ?: return@runCatching null
                        coordinates = place
                        val forecast = json("https://api.open-meteo.com/v1/forecast?latitude=${place.getDouble("latitude")}" +
                            "&longitude=${place.getDouble("longitude")}&current=temperature_2m")
                        "${place.getString("name")} · ${forecast.getJSONObject("current").getDouble("temperature_2m").roundToInt()}°C"
                    }.getOrNull()
                }
                summary = result ?: "Weather unavailable"
                if (result != null) updatedAt = SystemClock.elapsedRealtime()
                delay(refreshInterval)
            }
        }
    }

    fun pause() {
        job?.cancel()
        job = null
    }

    private fun json(address: String): JSONObject {
        val connection = URL(address).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvHeaderClock(weather: String?, accent: Color, openWeather: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalTvPalette.current
    val format = DateFormat.getTimeFormat(context)
    var time by remember { mutableStateOf(format.format(Date())) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            time = DateFormat.getTimeFormat(context).format(Date(now))
            delay(60_000 - now % 60_000)
        }
    }
    Row(
        Modifier.background(palette.panel, RoundedCornerShape(25.dp)).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Text(time, color = palette.ink, fontFamily = LocalPersonalizationFont.current,
            fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
        HomeAction(weather?.take(30) ?: "Set weather", accent, openWeather)
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun WeatherDialog(city: String, accent: Color, save: (String) -> Unit, dismiss: () -> Unit) {
    val palette = LocalTvPalette.current
    var draft by rememberSaveable(city) { mutableStateOf(city) }
    var focused by remember { mutableStateOf(false) }
    val font = LocalPersonalizationFont.current
    Dialog(onDismissRequest = dismiss) {
        Column(
            Modifier.widthIn(max = 465.dp).fillMaxWidth()
                .background(palette.panel, RoundedCornerShape(24.dp))
                .border(1.dp, palette.track, RoundedCornerShape(24.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Weather", color = palette.ink, fontFamily = font, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("Enter a city to display its current temperature.", color = palette.secondary, fontFamily = font)
            BasicTextField(
                value = draft,
                onValueChange = { draft = it.take(80) },
                singleLine = true,
                textStyle = TextStyle(color = palette.ink, fontFamily = font, fontSize = 18.sp),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
                decorationBox = { field ->
                    val shape = RoundedCornerShape(14.dp)
                    Box(Modifier.fillMaxWidth().background(palette.action, shape)
                        .border(2.dp, if (focused) accent else palette.track, shape).padding(12.dp)) {
                        if (draft.isEmpty()) Text("City, e.g. Chennai", color = palette.secondary, fontFamily = font)
                        field()
                    }
                },
            )
            Text("Weather data from Open-Meteo", color = palette.secondary, fontFamily = font, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeAction("Save", accent) { save(draft.trim()) }
                if (city.isNotBlank()) HomeAction("Turn off", accent) { save("") }
                HomeAction("Cancel", accent, dismiss)
            }
        }
    }
}
