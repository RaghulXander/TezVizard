package dev.tezvizard.launcher

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.IOException

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun WallpaperScreen(
    initialAddress: String,
    hasWallpaper: Boolean,
    onAddress: (String) -> Unit,
    save: suspend (ByteArray) -> Unit,
    remove: () -> Unit,
    close: () -> Unit,
) {
    var address by rememberSaveable { mutableStateOf(initialAddress) }
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    var addressFocused by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    BackHandler(onBack = close)
    Column(
        modifier = Modifier.fillMaxSize()
            .background(Color(0xFF101820))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Wallpaper", color = Color.White, fontSize = 30.sp)
        if (qr != null) {
            Text("Scan with your phone to choose a Google Photos image.", color = Color.White)
            qr?.let {
                Image(it, "QR code to authorize Google Photos", modifier = Modifier.size(200.dp))
            }
        } else {
            Text("TezVizard wallpaper service address", color = Color.White)
            Text("Enter the HTTPS address of your deployed service.", color = Color.LightGray)
            BasicTextField(
                value = address,
                onValueChange = { if (it.length <= 200) address = it },
                enabled = !busy,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
                    .semantics { contentDescription = "TezVizard wallpaper service address" }
                    .onFocusChanged { addressFocused = it.isFocused }
                    .border(if (addressFocused) 2.dp else 1.dp, Color.LightGray)
                    .padding(12.dp),
            )
            Button(
                enabled = !busy && address.isNotBlank(),
                onClick = {
                    busy = true
                    status = "Starting Google Photos…"
                    scope.launch {
                        var client: WallpaperClient? = null
                        var session: WallpaperClient.Session? = null
                        try {
                            val active = WallpaperClient(address)
                            client = active
                            onAddress(address.trim().trimEnd('/'))
                            val started = withContext(Dispatchers.IO) { active.start() }
                            session = started
                            qr = withContext(Dispatchers.Default) { qrCode(started.authorizationUrl) }
                            status = "Waiting for a photo…"
                            withTimeout(started.expiresInSeconds * 1000) {
                                while (true) {
                                    val result = withContext(Dispatchers.IO) { active.status(started) }
                                    when (result.phase) {
                                        "ready" -> {
                                            save(withContext(Dispatchers.IO) { active.photo(started) })
                                            status = "Wallpaper saved."
                                            break
                                        }
                                        "authorize", "connecting", "selecting" -> delay(result.pollAfterMs)
                                        "no-photo" -> throw IOException("Choose one photo instead of a video.")
                                        "cancelled" -> throw IOException("Google Photos authorization was cancelled.")
                                        else -> throw IOException("Couldn’t finish. Start a new Google Photos session.")
                                    }
                                }
                            }
                        } catch (_: TimeoutCancellationException) {
                            status = "The session expired. Scan a new QR code."
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            status = if (error is IOException || error is IllegalArgumentException) {
                                error.message ?: "Couldn’t load Google Photos."
                            } else {
                                "Couldn’t load Google Photos. Check the service address."
                            }
                        } finally {
                            qr = null
                            busy = false
                            if (client != null && session != null) {
                                withContext(NonCancellable + Dispatchers.IO) {
                                    runCatching { client.close(session) }
                                }
                            }
                        }
                    }
                },
            ) { Text("Choose from Google Photos") }
        }
        status?.let { Text(it, color = Color.White) }
        if (hasWallpaper && !busy) {
            Button(onClick = remove) { Text("Remove wallpaper") }
        }
        Button(onClick = close) { Text(if (busy) "Cancel" else "Back to Home") }
    }
}

private fun qrCode(value: String): ImageBitmap {
    val size = 384
    val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { index ->
        if (matrix[index % size, index / size]) android.graphics.Color.BLACK
        else android.graphics.Color.WHITE
    }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}
