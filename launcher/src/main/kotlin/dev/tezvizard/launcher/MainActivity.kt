package dev.tezvizard.launcher

import android.content.ActivityNotFoundException
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import java.time.LocalDate

internal data class TvApp(val component: ComponentName, val label: String) {
    val id: String get() = component.packageName
}

@OptIn(ExperimentalTvMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private val weather by lazy { TvWeather(preferences, lifecycleScope) }
    private val wallpaperStore by lazy { WallpaperStore(this) }
    private var apps by mutableStateOf(emptyList<TvApp>())
    private var appsLoaded by mutableStateOf(false)
    private var refreshJob: Job? = null
    private var favorites by mutableStateOf(emptyList<String>())
    private var hiddenApps by mutableStateOf(emptySet<String>())
    private var recentAppIds by mutableStateOf(emptyList<String>())
    private var clearedVideos by mutableStateOf(emptySet<String>())
    private var watchVideos by mutableStateOf(emptyList<WatchNextVideo>())
    private var showWatchVideos by mutableStateOf(false)
    private var watchReady by mutableStateOf(false)
    private var watchJob: Job? = null
    private var continueVisible = false
    private val watchPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) setWatchVideos(true)
    }
    private var tvColor by mutableStateOf(TvColor.OCEAN)
    private var season by mutableStateOf(TvSeason.OFF)
    private var localDate by mutableStateOf(LocalDate.now())
    private var lightTheme by mutableStateOf(false)
    private var lowMemoryMode by mutableStateOf(false)
    private var memoryPressure by mutableStateOf(false)
    private var memorySample: Job? = null
    private var pressureGeneration = 0
    private val conserveMemory get() = lowMemoryMode || memoryPressure
    private var onlineArt by mutableStateOf(false)
    private var showContinue by mutableStateOf(true)
    private var showNetworkActivity by mutableStateOf(true)
    private var homeInForeground by mutableStateOf(false)
    private var largeTiles by mutableStateOf(false)
    private var wallpaperRevision by mutableIntStateOf(0)
    private val appChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        favorites = preferences.getString("favorite_order", null)?.let { saved ->
            runCatching {
                val items = JSONArray(saved)
                (0 until items.length()).map { packageId(items.getString(it)) }.distinct()
            }.getOrNull()
        } ?: readAppIds("favorites").sorted()
        hiddenApps = readAppIds("hidden_apps")
        recentAppIds = readRecentApps()
        clearedVideos = preferences.getStringSet("cleared_continue_videos", emptySet()).orEmpty().toSet()
        showWatchVideos = preferences.getBoolean("show_watch_videos", false)
        tvColor = TvColor.entries.firstOrNull { it.name == preferences.getString("tv_color", null) } ?: TvColor.OCEAN
        season = TvSeason.entries.firstOrNull { it.name == preferences.getString("seasonal_style", null) } ?: TvSeason.OFF
        lightTheme = preferences.getBoolean("light_theme", false)
        lowMemoryMode = preferences.getBoolean("low_memory_mode", false)
        onlineArt = preferences.getBoolean("online_watch_art", false)
        showContinue = preferences.getBoolean("show_continue", true)
        showNetworkActivity = preferences.getBoolean("show_network_activity", true)
        largeTiles = preferences.getBoolean("large_tiles", false)
        val store = PersonalizationStore(this)
        setContent {
            ReportDrawnWhen { appsLoaded }
            var wallpaperOpen by rememberSaveable { mutableStateOf(false) }
            var wallpaperAddress by rememberSaveable {
                mutableStateOf(preferences.getString("wallpaper_service", "").orEmpty())
            }
            var wallpaper by remember { mutableStateOf<ImageBitmap?>(null) }
            val showWallpaper = wallpaperOpen || (appsLoaded && !conserveMemory)
            LaunchedEffect(wallpaperRevision, showWallpaper) {
                wallpaper = if (showWallpaper) {
                    withContext(Dispatchers.IO) { wallpaperStore.read() }
                } else null
            }
            val palette = tvColor.palette(lightTheme)
            val activeSeason = if (conserveMemory) TvSeason.OFF else season.resolve(localDate)
            MaterialTheme {
                CompositionLocalProvider(LocalTvPalette provides palette) {
                if (!appsLoaded) {
                    LauncherLoading(activeSeason)
                    return@CompositionLocalProvider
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
                    return@CompositionLocalProvider
                }
                PersonalizationScreen(
                    title = "TezVizard TV",
                    backgroundColor = palette.background,
                    textColor = palette.ink,
                    accentTextColor = palette.ink,
                    store = store,
                    homeContent = { name, accent, personalize ->
                        TvHome(
                            name = name,
                            accent = accent,
                            wallpaper = wallpaper.takeUnless { conserveMemory },
                            openWallpaper = { wallpaperOpen = true },
                            apps = apps,
                            favorites = favorites,
                            hiddenApps = hiddenApps,
                            recentApps = recentAppIds.mapNotNull(apps.associateBy(TvApp::id)::get),
                            showContinue = showContinue,
                            showNetworkActivity = showNetworkActivity,
                            homeInForeground = homeInForeground,
                            toggleNetworkActivity = {
                                showNetworkActivity = !showNetworkActivity
                                preferences.edit().putBoolean("show_network_activity", showNetworkActivity).apply()
                            },
                            lowMemoryMode = conserveMemory,
                            manualLowMemoryMode = lowMemoryMode,
                            memoryPressure = memoryPressure,
                            toggleLowMemoryMode = ::toggleLowMemoryMode,
                            clearRecentApps = ::clearRecentApps,
                            openAppDetails = ::openAppDetails,
                            openSystemApps = ::openSystemApps,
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
                            moveFavorite = ::moveFavorite,
                            pinAll = ::setAllFavorites,
                            lightTheme = lightTheme,
                            tvColor = tvColor,
                            season = season,
                            activeSeason = activeSeason,
                            changeSeason = {
                                season = it
                                preferences.edit().putString("seasonal_style", it.name).apply()
                            },
                            cycleTvColor = {
                                tvColor = TvColor.entries[(tvColor.ordinal + 1) % TvColor.entries.size]
                                preferences.edit().putString("tv_color", tvColor.name).apply()
                            },
                            onlineArt = onlineArt,
                            toggleTheme = {
                                lightTheme = !lightTheme
                                preferences.edit().putBoolean("light_theme", lightTheme).apply()
                            },
                            toggleOnlineArt = {
                                onlineArt = !onlineArt
                                preferences.edit().putBoolean("online_watch_art", onlineArt).apply()
                            },
                            watchVideos = watchVideos.filterNot { it.historyKey in clearedVideos },
                            watchReady = watchReady,
                            continueVisibilityChanged = ::continueVisibilityChanged,
                            clearContinue = ::clearContinue,
                            showWatchVideos = showWatchVideos,
                            toggleWatchVideos = ::toggleWatchVideos,
                            resumeVideo = ::resumeVideo,
                            weatherCity = weather.city,
                            setWeatherCity = weather::updateCity,
                            weather = weather.summary,
                            toggleHidden = ::toggleHidden,
                            personalize = personalize,
                            openSettings = ::openSettings,
                            openWifi = ::openWifi,
                            openHomeSetup = ::openHomeSetup,
                            openStockHome = ::openStockHome,
                        )
                    },
                ) { label, onClick ->
                    Button(onClick = onClick) {
                        Text(label, fontFamily = LocalPersonalizationFont.current)
                    }
                }
                }
            }
        }
        registerAppChanges()
        refreshApps()
    }

    override fun onStart() {
        super.onStart()
        homeInForeground = true
        localDate = LocalDate.now()
        sampleMemoryPressure()
        weather.refresh()
        refreshWatchVideos()
    }

    override fun onStop() {
        homeInForeground = false
        weather.pause()
        watchJob?.cancel()
        memorySample?.cancel()
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
            pressureGeneration++
            updateMemoryPressure(true)
        }
    }

    private fun sampleMemoryPressure() {
        val generation = pressureGeneration
        memorySample = lifecycleScope.launch {
            val memory = withContext(Dispatchers.IO) {
                val manager = getSystemService(ActivityManager::class.java) ?: return@withContext null
                ActivityManager.MemoryInfo().also(manager::getMemoryInfo)
            } ?: return@launch
            if (generation != pressureGeneration || memory.totalMem <= 0L) return@launch
            val margin = 32L * 1024 * 1024
            val threshold = maxOf(memory.threshold, 100L * 1024 * 1024)
            val recoveryThreshold = threshold + (if (memoryPressure) margin else 0L)
            val low = memory.lowMemory || memory.availMem <= recoveryThreshold
            updateMemoryPressure(low)
        }
    }

    private fun updateMemoryPressure(low: Boolean) {
        if (memoryPressure == low) return
        memoryPressure = low
        if (low && !lowMemoryMode) dropLauncherArtwork()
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
        clearAppArtworkCache()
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

    private fun openApp(app: TvApp, intent: Intent, onUnavailable: (() -> Unit)? = null) {
        try {
            startActivity(intent)
            if (recentAppIds.firstOrNull() == app.id) return
            recentAppIds = (listOf(app.id) + recentAppIds.filterNot { it == app.id }).take(6)
            preferences.edit()
                .putString("recent_apps", JSONArray(recentAppIds).toString())
                .remove("last_app")
                .apply()
        } catch (_: ActivityNotFoundException) {
            if (onUnavailable != null) {
                onUnavailable()
                return
            }
            Toast.makeText(this, "This app is no longer available.", Toast.LENGTH_SHORT).show()
            refreshApps()
        } catch (_: SecurityException) {
            if (onUnavailable != null) {
                onUnavailable()
                return
            }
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

    private fun toggleLowMemoryMode() {
        lowMemoryMode = !lowMemoryMode
        preferences.edit().putBoolean("low_memory_mode", lowMemoryMode).apply()
        if (lowMemoryMode) {
            dropLauncherArtwork()
        }
    }

    private fun dropLauncherArtwork() {
        clearAppArtworkCache()
        clearTvThumbnailCache()
    }
    private fun clearRecentApps() {
        recentAppIds = emptyList()
        preferences.edit().putString("recent_apps", "[]").remove("last_app").apply()
    }

    private fun openSystemApps() {
        if (!openSettingsPage(Settings.ACTION_APPLICATION_SETTINGS)) {
            Toast.makeText(this, "Choose Apps in TV settings.", Toast.LENGTH_SHORT).show()
            openSettings()
        }
    }

    private fun openAppDetails(app: TvApp) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.id, null))
        if (runCatching { startActivity(intent) }.isFailure) {
            Toast.makeText(this, "Choose Apps in TV settings.", Toast.LENGTH_SHORT).show()
            openSettings()
        }
    }

    private fun clearContinue(id: String) {
        clearedVideos = (clearedVideos + watchVideos.filter { it.packageName == id }.map { it.historyKey })
            .toList().takeLast(300).toSet()
        recentAppIds = recentAppIds.filterNot { it == id }
        preferences.edit().putStringSet("cleared_continue_videos", clearedVideos)
            .putString("recent_apps", JSONArray(recentAppIds).toString()).apply()
    }

    private fun toggleWatchVideos() {
        if (showWatchVideos) {
            setWatchVideos(false)
        } else if (ContextCompat.checkSelfPermission(this, READ_TV_LISTINGS) == PackageManager.PERMISSION_GRANTED) {
            setWatchVideos(true)
        } else {
            watchPermission.launch(READ_TV_LISTINGS)
        }
    }

    private fun setWatchVideos(enabled: Boolean) {
        if (enabled) watchReady = false
        preferences.edit().putBoolean("show_watch_videos", enabled).apply()
        showWatchVideos = enabled
        refreshWatchVideos()
    }

    private fun refreshWatchVideos() {
        watchJob?.cancel()
        if (!showWatchVideos || ContextCompat.checkSelfPermission(this, READ_TV_LISTINGS) != PackageManager.PERMISSION_GRANTED) {
            watchVideos = emptyList()
            watchReady = true
            return
        }
        if (!continueVisible) return
        watchJob = lifecycleScope.launch {
            watchVideos = withContext(Dispatchers.IO) { readWatchNext(contentResolver) }
            watchReady = true
        }
    }

    private fun continueVisibilityChanged(visible: Boolean) {
        if (continueVisible == visible) return
        continueVisible = visible
        refreshWatchVideos()
    }

    private fun resumeVideo(video: WatchNextVideo) {
        val app = apps.firstOrNull { it.id == video.packageName } ?: return
        val fallback = {
            Toast.makeText(this, "Opening ${app.label} to continue there.", Toast.LENGTH_SHORT).show()
            resumeApp(app)
        }
        val intent = video.resumeIntent()
        if (intent == null) fallback() else openApp(app, intent, onUnavailable = fallback)
    }

    private fun openSettings() {
        if (!openSystemPage(Settings.ACTION_SETTINGS)) {
            Toast.makeText(this, "TV settings are unavailable.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openWifi() {
        if (!openSystemPage(Settings.ACTION_WIFI_SETTINGS)) {
            Toast.makeText(this, "Opening TV settings. Choose Network & Internet.", Toast.LENGTH_SHORT).show()
            openSettings()
        }
    }

    private fun openHomeSetup() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Set TezVizard as Home")
            .setMessage(
                "Choose TezVizard in Default Home. If this TV keeps opening stock Home, " +
                    "enable TezVizard Home redirect under Accessibility. You can turn it off there at any time.",
            )
            .setPositiveButton("Default Home") { _, _ ->
                if (!openAvailableSettingsPage(Settings.ACTION_HOME_SETTINGS)) {
                    Toast.makeText(this, "This TV has no Home chooser. Use Accessibility.", Toast.LENGTH_LONG).show()
                    openAccessibilitySettings()
                }
            }
            .setNeutralButton("Accessibility") { _, _ -> openAccessibilitySettings() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openStockHome() {
        if (!TvHomeRouting.openStock(this)) {
            Toast.makeText(this, "Stock Android TV Home is unavailable.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openAccessibilitySettings() {
        if (!openAvailableSettingsPage(Settings.ACTION_ACCESSIBILITY_SETTINGS)) {
            Toast.makeText(this, "Choose Device Preferences → Accessibility.", Toast.LENGTH_LONG).show()
            openSettings()
        }
    }

    @Suppress("DEPRECATION")
    private fun openAvailableSettingsPage(action: String): Boolean {
        val activity = packageManager.resolveActivity(Intent(action), 0)?.activityInfo ?: return false
        return !activity.name.contains("Stub") && openSystemPage(action)
    }

    private fun openSystemPage(action: String): Boolean {
        try {
            startActivity(Intent(action))
            return true
        } catch (_: ActivityNotFoundException) {
            return false
        } catch (_: SecurityException) {
            return false
        }
    }

    private fun toggleFavorite(app: TvApp) {
        favorites = if (app.id in favorites) favorites - app.id else favorites + app.id
        saveFavoriteOrder()
    }

    private fun setAllFavorites(pin: Boolean) {
        favorites = if (pin) {
            (favorites + apps.map(TvApp::id).filterNot { it in hiddenApps }).distinct()
        } else emptyList()
        saveFavoriteOrder()
    }

    private fun moveFavorite(id: String, offset: Int) {
        val visible = favorites.filter { candidate -> candidate !in hiddenApps && apps.any { it.id == candidate } }
        val neighbor = visible.getOrNull(visible.indexOf(id) + offset) ?: return
        val from = favorites.indexOf(id)
        val to = favorites.indexOf(neighbor)
        if (from < 0 || from == to) return
        favorites = favorites.toMutableList().apply { this[from] = neighbor; this[to] = id }
        saveFavoriteOrder()
    }

    private fun saveFavoriteOrder() {
        preferences.edit().putString("favorite_order", JSONArray(favorites).toString()).apply()
    }

    private fun toggleHidden(app: TvApp) {
        hiddenApps = if (app.id in hiddenApps) hiddenApps - app.id else hiddenApps + app.id
        preferences.edit().putStringSet("hidden_apps", hiddenApps).apply()
    }
}
