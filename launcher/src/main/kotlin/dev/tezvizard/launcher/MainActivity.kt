package dev.tezvizard.launcher

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont
import dev.tezvizard.personalization.PersonalizationScreen
import dev.tezvizard.personalization.PersonalizationStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

internal data class TvApp(val component: ComponentName, val label: String) {
    val id: String get() = component.packageName
}

@OptIn(ExperimentalTvMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private val wallpaperStore by lazy { WallpaperStore(this) }
    private var apps by mutableStateOf(emptyList<TvApp>())
    private var appsLoaded by mutableStateOf(false)
    private var refreshJob: Job? = null
    private var favorites by mutableStateOf(emptySet<String>())
    private var hiddenApps by mutableStateOf(emptySet<String>())
    private var recentAppIds by mutableStateOf(emptyList<String>())
    private var showContinue by mutableStateOf(true)
    private var largeTiles by mutableStateOf(false)
    private var wallpaperRevision by mutableStateOf(0)
    private val appChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        favorites = readAppIds("favorites")
        hiddenApps = readAppIds("hidden_apps")
        recentAppIds = readRecentApps()
        showContinue = preferences.getBoolean("show_continue", true)
        largeTiles = preferences.getBoolean("large_tiles", false)
        val store = PersonalizationStore(this)
        setContent {
            var wallpaperOpen by rememberSaveable { mutableStateOf(false) }
            var wallpaperAddress by rememberSaveable {
                mutableStateOf(preferences.getString("wallpaper_service", "").orEmpty())
            }
            val wallpaper by produceState<ImageBitmap?>(null, wallpaperRevision) {
                value = withContext(Dispatchers.IO) { wallpaperStore.read() }
            }
            MaterialTheme {
                if (!appsLoaded) {
                    LauncherLoading()
                    return@MaterialTheme
                }
                if (wallpaperOpen) {
                    WallpaperScreen(
                        initialAddress = wallpaperAddress,
                        hasWallpaper = wallpaper != null,
                        onAddress = {
                            wallpaperAddress = it
                            preferences.edit().putString("wallpaper_service", it).apply()
                        },
                        save = { bytes ->
                            withContext(Dispatchers.IO) { wallpaperStore.replace(bytes) }
                            wallpaperRevision++
                        },
                        remove = {
                            lifecycleScope.launch {
                                withContext(Dispatchers.IO) { wallpaperStore.remove() }
                                wallpaperRevision++
                            }
                        },
                        close = { wallpaperOpen = false },
                    )
                    return@MaterialTheme
                }
                PersonalizationScreen(
                    title = "TezVizard TV",
                    store = store,
                    homeContent = { name, accent, personalize ->
                        TvHome(
                            name = name,
                            accent = accent,
                            wallpaper = wallpaper,
                            openWallpaper = { wallpaperOpen = true },
                            apps = apps,
                            favorites = favorites,
                            hiddenApps = hiddenApps,
                            recentApps = recentAppIds.mapNotNull(apps.associateBy(TvApp::id)::get),
                            showContinue = showContinue,
                            largeTiles = largeTiles,
                            toggleContinue = {
                                showContinue = !showContinue
                                preferences.edit().putBoolean("show_continue", showContinue).apply()
                            },
                            toggleTileSize = {
                                largeTiles = !largeTiles
                                preferences.edit().putBoolean("large_tiles", largeTiles).apply()
                            },
                            launch = ::launch,
                            resumeApp = ::resumeApp,
                            toggleFavorite = ::toggleFavorite,
                            toggleHidden = ::toggleHidden,
                            personalize = personalize,
                            openSettings = ::openSettings,
                        )
                    },
                ) { label, onClick ->
                    Button(onClick = onClick) {
                        Text(label, fontFamily = LocalPersonalizationFont.current)
                    }
                }
            }
        }
        registerAppChanges()
        refreshApps()
    }

    private fun registerAppChanges() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, appChanges, filter, ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onDestroy() {
        unregisterReceiver(appChanges)
        super.onDestroy()
    }

    private fun refreshApps() {
        refreshJob?.cancel()
        refreshJob = lifecycleScope.launch {
            apps = withContext(Dispatchers.IO) { discoverApps() }
            appsLoaded = true
        }
    }

    @Suppress("DEPRECATION")
    private fun discoverApps(): List<TvApp> {
        val tvApps = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        return packageManager.queryIntentActivities(tvApps, 0)
            .filter { it.activityInfo.packageName != packageName && it.activityInfo.exported }
            .distinctBy { it.activityInfo.packageName }
            .map {
                TvApp(
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                    it.loadLabel(packageManager).toString(),
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, TvApp::label))
    }

    private fun launch(app: TvApp) = openApp(app, Intent.makeMainActivity(app.component))

    private fun resumeApp(app: TvApp) = openApp(
        app,
        Intent.makeMainActivity(app.component).apply {
            removeFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        },
    )

    private fun openApp(app: TvApp, intent: Intent) {
        try {
            startActivity(intent)
            recentAppIds = (listOf(app.id) + recentAppIds.filterNot { it == app.id }).take(6)
            preferences.edit()
                .putString("recent_apps", JSONArray(recentAppIds).toString())
                .remove("last_app")
                .apply()
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "This app is no longer available.", Toast.LENGTH_SHORT).show()
            refreshApps()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android blocked access to this app.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun readRecentApps(): List<String> {
        val saved = preferences.getString("recent_apps", null)
            ?: return listOfNotNull(preferences.getString("last_app", null)?.let(::packageId))
        return try {
            val entries = JSONArray(saved)
            (0 until entries.length()).map { packageId(entries.optString(it)) }
                .filter(String::isNotBlank).distinct().take(6)
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun readAppIds(key: String): Set<String> =
        preferences.getStringSet(key, emptySet()).orEmpty().map(::packageId).toSet()

    // Earlier launcher builds stored package/activity. Keep those preferences at package level.
    private fun packageId(value: String): String = value.substringBefore('/')

    private fun openSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "TV settings are unavailable.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFavorite(app: TvApp) {
        favorites = if (app.id in favorites) favorites - app.id else favorites + app.id
        preferences.edit().putStringSet("favorites", favorites).apply()
    }

    private fun toggleHidden(app: TvApp) {
        hiddenApps = if (app.id in hiddenApps) hiddenApps - app.id else hiddenApps + app.id
        preferences.edit().putStringSet("hidden_apps", hiddenApps).apply()
    }
}
