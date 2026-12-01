package dev.tezvizard.launcher

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
private val posterDispatcher = Dispatchers.IO.limitedParallelism(2)

private val posterGeneration = AtomicInteger()
private val posters = object : LruCache<Pair<Int, String>, ImageBitmap>(2 * 1024 * 1024) {
    override fun sizeOf(key: Pair<Int, String>, value: ImageBitmap): Int = value.width * value.height * 4
}

internal fun clearTvThumbnailCache() {
    posterGeneration.incrementAndGet()
    posters.evictAll()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun WatchVideoRow(
    app: String, videos: List<WatchNextVideo>, accent: Color, onlineArt: Boolean, lowMemoryMode: Boolean,
    resume: (WatchNextVideo) -> Unit,
    clear: () -> Unit,
) {
    val font = LocalPersonalizationFont.current
    val palette = LocalTvPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Continue on $app", Modifier.weight(1f), color = palette.ink, fontFamily = font,
                fontWeight = FontWeight.Bold, fontSize = 23.sp)
            HomeAction("Clear from Continue", accent, clear)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cardWidth = ((maxWidth - 76.dp) / 5).coerceAtLeast(136.dp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)) {
                items(videos, key = WatchNextVideo::id) { video ->
                    Button(onClick = { resume(video) }, modifier = Modifier.width(cardWidth),
                        contentPadding = PaddingValues(8.dp),
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(12.dp)),
                        colors = ButtonDefaults.colors(containerColor = palette.card, contentColor = palette.ink,
                            focusedContainerColor = accent, focusedContentColor = Color(0xFF102631))) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (!lowMemoryMode) VideoArtwork(video, onlineArt, app)
                            Box(Modifier.height(42.dp)) {
                                Text(video.title, fontFamily = font, fontSize = 15.sp, lineHeight = 19.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            val progress = if (video.duration > 0) {
                                (video.position.toDouble() / video.duration).toFloat().coerceIn(0f, 1f)
                            } else 0f
                            if (video.duration > 0) {
                                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                                    .background(palette.track)) {
                                    Box(Modifier.fillMaxWidth(progress).height(4.dp).background(palette.progress))
                                }
                            } else {
                                Spacer(Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun VideoArtwork(video: WatchNextVideo, online: Boolean, app: String) {
    val context = LocalContext.current
    var art by remember(video.poster, video.packageName, online) { mutableStateOf<Pair<ImageBitmap, Boolean>?>(null) }
    LaunchedEffect(video.poster, video.packageName, online) {
        art = withContext(posterDispatcher) {
            video.poster?.let { readPoster(context, it, online) }?.let { it to true }
                ?: runCatching { context.packageManager.getApplicationIcon(video.packageName).render(64, 64) to false }.getOrNull()
        }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(9.dp))
        .background(Brush.verticalGradient(listOf(Color(0xFF2B5361), Color(0xFF152B35)))),
        contentAlignment = Alignment.Center) {
        val artwork = art
        if (artwork != null) {
            Image(artwork.first, null,
                if (artwork.second) Modifier.fillMaxSize() else Modifier.size(40.dp),
                contentScale = if (artwork.second) ContentScale.Crop else ContentScale.Fit)
        } else {
            Text(app.take(14), color = Color.White, fontSize = 13.sp, maxLines = 1)
        }
    }
}

private fun readPoster(context: Context, source: String, online: Boolean): ImageBitmap? {
    val uri = Uri.parse(source)
    if (uri.scheme != "content" && !(online && uri.scheme == "https")) return null
    val generation = posterGeneration.get()
    val cacheKey = generation to source
    posters.get(cacheKey)?.let { return it }
    return runCatching {
        val data = if (uri.scheme == "content") {
            context.contentResolver.openInputStream(uri)?.use { it.readThumbnail() }
        } else {
            val connection = URL(source).openConnection() as HttpsURLConnection
            try {
                connection.connectTimeout = 3000
                connection.readTimeout = 3000
                connection.instanceFollowRedirects = false
                if (connection.responseCode == 200) connection.inputStream.use { it.readThumbnail() } else null
            } finally {
                connection.disconnect()
            }
        } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 384) sample *= 2
        BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()?.also { if (posterGeneration.get() == generation) posters.put(cacheKey, it) }
    }.getOrNull()
}

private fun InputStream.readThumbnail(): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val bytes = read(buffer)
        if (bytes < 0) return output.toByteArray()
        if (output.size() + bytes > 2 * 1024 * 1024) return null
        output.write(buffer, 0, bytes)
    }
}
