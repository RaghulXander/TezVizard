package dev.tezvizard.remote

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.nsd.NsdManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import dev.tezvizard.personalization.LocalPersonalizationFont
import dev.tezvizard.personalization.PersonalizationScreen
import dev.tezvizard.personalization.PersonalizationStore
import java.io.IOException
import org.json.JSONArray
import org.json.JSONException

internal const val MAX_PHOTOS = 8
internal val phoneBackground = Color(0xFFF6F8FC)
internal val phoneInk = Color(0xFF172940)
internal val phonePrimary = Color(0xFF17479F)

class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("remote", MODE_PRIVATE) }
    private val remoteController by lazy { RemoteController(preferences, lifecycleScope) }
    private var devices by mutableStateOf(emptySet<String>())
    private var discoveryError by mutableStateOf(false)
    private var shortcuts by mutableStateOf(ShortcutLayout.default)
    private var appearance by mutableStateOf("system")
    private var resolving by mutableStateOf<String?>(null)
    private var resolutionError by mutableStateOf<String?>(null)
    private var resolutionId = 0
    private var connectionSetupOpen = false
    private val bluetooth by lazy { BluetoothRemote.create(this, preferences) }
    private var photos by mutableStateOf(emptyList<Uri>())
    private var photoMessage by mutableStateOf<String?>(null)
    private val discovery by lazy {
        TvDiscovery(getSystemService(NsdManager::class.java)) { names, error ->
            devices = names
            discoveryError = error
        }
    }
    private val photoPicker = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS),
    ) { selected ->
        if (selected.isNotEmpty()) addPhotos(selected)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shortcuts = ShortcutLayout.read(preferences)
        appearance = preferences.getString("appearance", "system") ?: "system"
        photos = readPhotos()
        val store = PersonalizationStore(this)
        setContent {
            val dark = appearance == "dark" || (appearance == "system" && isSystemInDarkTheme())
            val palette = if (dark) darkColorScheme(
                primary = Color(0xFFADC8FF),
                onPrimary = Color(0xFF092854),
                primaryContainer = Color(0xFF1C3B69),
                onPrimaryContainer = Color(0xFFDCE8FF),
                secondaryContainer = Color(0xFF273B54),
                onSecondaryContainer = Color(0xFFE1ECFF),
                tertiaryContainer = Color(0xFFFFD096),
                onTertiaryContainer = Color(0xFF38210C),
                surface = Color(0xFF161F2C),
                onSurface = Color(0xFFE8F0FF),
                surfaceVariant = Color(0xFF202C3C),
                onSurfaceVariant = Color(0xFFB4C3D8),
                outlineVariant = Color(0xFF354459),
                background = Color(0xFF0D1521),
                onBackground = Color(0xFFE8F0FF),
            ) else lightColorScheme(
                primary = phonePrimary,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDEEAFF),
                onPrimaryContainer = phoneInk,
                secondaryContainer = Color(0xFFDCE9FE),
                onSecondaryContainer = phoneInk,
                tertiaryContainer = Color(0xFFFFDEA9),
                onTertiaryContainer = Color(0xFF482700),
                surface = Color.White,
                onSurface = phoneInk,
                surfaceVariant = Color(0xFFE9EFF8),
                onSurfaceVariant = Color(0xFF455873),
                outlineVariant = Color(0xFFCBD6E4),
                background = phoneBackground,
                onBackground = phoneInk,
            )
            SideEffect {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            MaterialTheme(colorScheme = palette) {
                PersonalizationScreen(
                    title = "TezVizard",
                    store = store,
                    showSetupOnLaunch = false,
                    backgroundColor = palette.background,
                    textColor = palette.onBackground,
                    accentTextColor = palette.primary,
                    brand = { modifier ->
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(R.drawable.tezvizard_remote_icon), null, modifier,
                        )
                    },
                    homeContent = { _, _, personalize ->
                        PhoneHome(
                            personalize = personalize,
                            appearance = appearance,
                            lightMode = !dark,
                            shortcutLayout = shortcuts,
                            saveShortcuts = { shortcuts = it; it.save(preferences) },
                            setAppearance = ::storeAppearance,
                            devices = devices,
                            discoveryError = discoveryError,
                            resolving = resolving,
                            resolutionError = resolutionError,
                            selectTv = ::selectTv,
                            openConnectionSetup = { connectionSetupOpen = true },
                            cancelResolution = { connectionSetupOpen = false; cancelResolution() },
                            remote = remoteController,
                            bluetooth = bluetooth,
                            photos = photos,
                            photoMessage = photoMessage,
                            addPhotos = ::choosePhotos,
                            removePhoto = ::removePhoto,
                            loadPreview = ::loadPreview,
                            openGuide = ::openWallpaperGuide,
                        )
                    },
                ) { label, onClick ->
                    if (label == "Cancel") {
                        TextButton(onClick = onClick) {
                            Text(label, color = palette.error, fontFamily = LocalPersonalizationFont.current)
                        }
                    } else {
                        Button(onClick = onClick) {
                            Text(label, fontFamily = LocalPersonalizationFont.current)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        discoveryError = false
        discovery.start()
        if (connectionSetupOpen) return
        if (preferences.getString("last_remote_transport", null) == "bluetooth" && bluetooth != null &&
            (Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED)
        ) {
            bluetooth?.reconnectSaved()
        } else {
            remoteController.savedAddress?.let { remoteController.connectSaved(it) }
        }
    }

    override fun onStop() {
        cancelResolution()
        remoteController.disconnect()
        bluetooth?.close()
        discovery.stop()
        devices = emptySet()
        super.onStop()
    }

    private fun selectTv(name: String) {
        if (resolving != null) return
        val request = ++resolutionId
        resolving = name
        resolutionError = null
        discovery.resolve(name) { address ->
            if (request != resolutionId) return@resolve
            resolving = null
            when {
                address == null -> resolutionError = "Couldn’t find $name. Keep the TV awake and try again."
                remoteController.savedName == name -> remoteController.connectSaved(address, name)
                remoteController.savedAddress == address -> remoteController.connectSaved(address, name)
                else -> remoteController.beginPair(address, name)
            }
        }
    }

    private fun cancelResolution() {
        resolutionId++
        resolving = null
        resolutionError = null
    }

    private fun storeAppearance(value: String) {
        preferences.edit().putString("appearance", value).apply()
        appearance = value
    }

    private fun choosePhotos() {
        photoMessage = null
        try {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            photoMessage = "This phone has no compatible photo picker."
        }
    }

    private fun readPhotos(): List<Uri> {
        val saved = preferences.getString("wallpaper_photos", null)
            ?: return listOfNotNull(preferences.getString("wallpaper_photo", null)?.toUri())
        return try {
            val items = JSONArray(saved)
            (0 until items.length()).mapNotNull { index ->
                items.optString(index).takeIf(String::isNotBlank)?.toUri()
            }.distinct().take(MAX_PHOTOS)
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun addPhotos(selected: List<Uri>) {
        val updated = photos.toMutableList()
        var limitReached = false
        var rejected = 0
        for (uri in selected.distinct()) {
            if (uri in updated) continue
            if (updated.size == MAX_PHOTOS) {
                limitReached = true
                break
            }
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                updated.add(uri)
            } catch (_: SecurityException) {
                rejected++
            }
        }
        persistPhotos(updated.toList())
        photoMessage = when {
            rejected > 0 -> "Some photos could not be saved. Try choosing them from another provider."
            limitReached -> "The phone gallery holds up to $MAX_PHOTOS photos."
            else -> null
        }
    }

    private fun removePhoto(uri: Uri) {
        persistPhotos(photos - uri)
        photoMessage = null
        try {
            contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // The provider can revoke access independently.
        }
    }

    private fun persistPhotos(items: List<Uri>) {
        preferences.edit()
            .putString("wallpaper_photos", JSONArray(items.map(Uri::toString)).toString())
            .remove("wallpaper_photo")
            .apply()
        photos = items
    }

    private fun openWallpaperGuide() {
        try {
            startActivity(Intent(
                Intent.ACTION_VIEW,
                "https://github.com/RaghulXander/TezVizard/blob/main/docs/wallpaper.md".toUri(),
            ))
        } catch (_: ActivityNotFoundException) {
            photoMessage = "Open the wallpaper setup guide from the TezVizard README."
        }
    }

    private fun loadPreview(uri: Uri): ImageBitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > 640) sampleSize *= 2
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
