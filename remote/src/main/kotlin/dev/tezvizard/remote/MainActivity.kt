package dev.tezvizard.remote

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.nsd.NsdManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tezvizard.personalization.LocalPersonalizationFont
import dev.tezvizard.personalization.PersonalizationScreen
import dev.tezvizard.personalization.PersonalizationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("remote", MODE_PRIVATE) }
    private var devices by mutableStateOf(emptySet<String>())
    private var discoveryError by mutableStateOf(false)
    private var preferredTv by mutableStateOf<String?>(null)
    private var photo by mutableStateOf<Uri?>(null)
    private var photoError by mutableStateOf<String?>(null)
    private val discovery by lazy {
        TvDiscovery(getSystemService(NsdManager::class.java)) { names, error ->
            devices = names
            discoveryError = error
        }
    }
    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) savePhoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferredTv = preferences.getString("preferred_tv", null)
        photo = preferences.getString("wallpaper_photo", null)?.let(Uri::parse)
        val store = PersonalizationStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PersonalizationScreen(
                    title = "TezVizard Remote",
                    store = store,
                    homeContent = { name, accent, personalize -> PhoneHome(name, accent, personalize) },
                ) { label, onClick ->
                    Button(onClick = onClick) {
                        Text(label, fontFamily = LocalPersonalizationFont.current)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        discoveryError = false
        discovery.start()
    }

    override fun onStop() {
        discovery.stop()
        devices = emptySet()
        super.onStop()
    }

    private fun savePhoto(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            photoError = "This provider couldn’t keep access to the selected photo."
            return
        }
        val previous = photo
        preferences.edit().putString("wallpaper_photo", uri.toString()).apply()
        photo = uri
        photoError = null
        if (previous != uri) releasePhoto(previous)
    }

    private fun releasePhoto(uri: Uri?) {
        if (uri == null) return
        try {
            contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // The provider may already have revoked or removed the photo.
        }
    }

    @Composable
    private fun PhoneHome(name: String, accent: Color, personalize: () -> Unit) {
        val font = LocalPersonalizationFont.current
        val selected = photo
        val preview by produceState<ImageBitmap?>(null, selected) {
            value = null
            if (selected != null) {
                value = withContext(Dispatchers.IO) { loadPreview(selected) }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize()
                .background(Color(0xFF101820))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (name.isBlank()) "TezVizard Remote" else "Welcome, $name", color = accent, fontSize = 28.sp, fontFamily = font)
            OutlinedButton(onClick = personalize) { Text("Personalization", fontFamily = font) }

            Text("Nearby TVs", fontSize = 22.sp, fontFamily = font)
            if (discoveryError) {
                Text("TV discovery is unavailable.", fontFamily = font)
            } else if (devices.isEmpty()) {
                Text("Looking for Android TVs on this Wi-Fi…", fontFamily = font)
            }
            preferredTv?.let { tv ->
                Text(
                    if (tv in devices) "Saved TV: $tv · detected" else "Saved TV: $tv · not detected",
                    fontFamily = font,
                )
            }
            devices.sorted().filterNot { it == preferredTv }.forEach { tv ->
                OutlinedButton(onClick = {
                    preferences.edit().putString("preferred_tv", tv).apply()
                    preferredTv = tv
                }) {
                    Text("Remember $tv", fontFamily = font)
                }
            }
            if (preferredTv != null) {
                OutlinedButton(onClick = {
                    preferences.edit().remove("preferred_tv").apply()
                    preferredTv = null
                }) { Text("Forget saved TV", fontFamily = font) }
            }

            Text("Wallpaper preview", fontSize = 22.sp, fontFamily = font)
            preview?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = "Selected wallpaper",
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    contentScale = ContentScale.Crop,
                )
            }
            if (selected != null && preview == null) {
                Text("Photo selected. If it’s unavailable, choose another photo.", fontFamily = font)
            }
            Button(onClick = {
                try {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } catch (_: ActivityNotFoundException) {
                    photoError = "This phone doesn’t have a photo picker."
                }
            }) {
                Text(if (selected == null) "Choose photo" else "Replace photo", fontFamily = font)
            }
            if (selected != null) {
                OutlinedButton(onClick = {
                    preferences.edit().remove("wallpaper_photo").apply()
                    photo = null
                    photoError = null
                    releasePhoto(selected)
                }) { Text("Remove photo", fontFamily = font) }
            }
            photoError?.let { Text(it, color = MaterialTheme.colorScheme.error, fontFamily = font) }
            Text("Preview on this phone. TV wallpaper delivery is coming later.", fontFamily = font)
        }
    }

    private fun loadPreview(uri: Uri): ImageBitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 1280) sampleSize *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)?.asImageBitmap()
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
