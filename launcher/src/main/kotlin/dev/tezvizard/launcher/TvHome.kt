package dev.tezvizard.launcher

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont
import dev.tezvizard.personalization.TezVizardBrandFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun TvHome(
    name: String,
    accent: Color,
    wallpaper: ImageBitmap?,
    openWallpaper: () -> Unit,
    apps: List<TvApp>,
    favorites: List<String>,
    hiddenApps: Set<String>,
    recentApps: List<TvApp>,
    showContinue: Boolean,
    showNetworkActivity: Boolean,
    homeInForeground: Boolean,
    toggleNetworkActivity: () -> Unit,
    lowMemoryMode: Boolean,
    manualLowMemoryMode: Boolean,
    memoryPressure: Boolean,
    toggleLowMemoryMode: () -> Unit,
    clearRecentApps: () -> Unit,
    openAppDetails: (TvApp) -> Unit,
    openSystemApps: () -> Unit,
    largeTiles: Boolean,
    toggleContinue: () -> Unit,
    toggleTileSize: () -> Unit,
    launch: (TvApp) -> Unit,
    resumeApp: (TvApp) -> Unit,
    toggleFavorite: (TvApp) -> Unit,
    moveFavorite: (String, Int) -> Unit,
    pinAll: (Boolean) -> Unit,
    lightTheme: Boolean,
    tvColor: TvColor,
    season: TvSeason,
    activeSeason: TvSeason,
    changeSeason: (TvSeason) -> Unit,
    cycleTvColor: () -> Unit,
    onlineArt: Boolean,
    toggleTheme: () -> Unit,
    toggleOnlineArt: () -> Unit,
    watchVideos: List<WatchNextVideo>,
    watchReady: Boolean,
    continueVisibilityChanged: (Boolean) -> Unit,
    clearContinue: (String) -> Unit,
    showWatchVideos: Boolean,
    toggleWatchVideos: () -> Unit,
    resumeVideo: (WatchNextVideo) -> Unit,
    weatherCity: String,
    setWeatherCity: (String) -> Unit,
    weather: String?,
    toggleHidden: (TvApp) -> Unit,
    personalize: () -> Unit,
    openSettings: () -> Unit,
    openWifi: () -> Unit,
    openHomeSetup: () -> Unit,
    openStockHome: () -> Unit,
) {
    var weatherOpen by rememberSaveable { mutableStateOf(false) }
    var continueOpen by rememberSaveable { mutableStateOf(false) }
    var memoryOpen by rememberSaveable { mutableStateOf(false) }
    var showAll by rememberSaveable { mutableStateOf(favorites.isEmpty()) }
    var manageOpen by rememberSaveable { mutableStateOf(false) }
    var layoutOpen by rememberSaveable { mutableStateOf(false) }
    var seasonsOpen by rememberSaveable { mutableStateOf(false) }
    val appControls = remember { FocusRequester() }
    val homeList = rememberLazyListState()
    val availableApps = remember(apps, hiddenApps) { apps.filterNot { it.id in hiddenApps } }
    val appsById = remember(availableApps) { availableApps.associateBy(TvApp::id) }
    val dock = remember(favorites, appsById) { favorites.mapNotNull(appsById::get) }
    val showingLibrary = showAll
    val visibleApps = if (showingLibrary) availableApps else dock
    val visibleRecentApps = remember(recentApps, appsById) { recentApps.filter { it.id in appsById } }
    val font = LocalPersonalizationFont.current
    val palette = LocalTvPalette.current
    val videosByApp = remember(watchVideos, appsById) {
        watchVideos.filter { it.packageName in appsById }.groupBy(WatchNextVideo::packageName)
    }
    DisposableEffect(continueOpen, showContinue) {
        continueVisibilityChanged(continueOpen && showContinue)
        onDispose { continueVisibilityChanged(false) }
    }
    if (weatherOpen) {
        WeatherDialog(weatherCity, accent, save = { setWeatherCity(it); weatherOpen = false }) {
            weatherOpen = false
        }
    }

    if (memoryOpen) {
        TvMemoryDialog(accent, manualLowMemoryMode, memoryPressure, toggleLowMemoryMode, recentApps, clearRecentApps, openAppDetails, openSystemApps) {
            memoryOpen = false
        }
    }

    if (manageOpen) {
        ManageTvApps(apps, favorites, hiddenApps, accent, toggleFavorite, toggleHidden, moveFavorite, pinAll) {
            manageOpen = false
        }
    }
    LaunchedEffect(showAll, continueOpen) {
        val tabs = homeList.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "app-tabs" }
        if (tabs != null && homeList.firstVisibleItemIndex > tabs.index) {
            homeList.scrollToItem(tabs.index)
        }
    }
    BackHandler(enabled = seasonsOpen || layoutOpen || continueOpen || showAll) {
        when {
            seasonsOpen -> seasonsOpen = false
            layoutOpen -> layoutOpen = false
            continueOpen -> continueOpen = false
            else -> showAll = false
        }
    }

    val backdrop = remember(palette) {
        Brush.verticalGradient(listOf(palette.panel, palette.background, palette.background))
    }
    Box(Modifier.fillMaxSize().background(backdrop)) {
        wallpaper?.let {
            Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(palette.wallpaperTint))
        }
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val sidePadding = (maxWidth * .05f).coerceIn(22.dp, 58.dp)
            val tileGap = 16.dp
            val minimumTile = if (largeTiles) 174.dp else 134.dp
            val columns = ((maxWidth - sidePadding * 2 + tileGap) / (minimumTile + tileGap))
                .toInt().coerceIn(1, if (largeTiles) 5 else 7)
            val appRows = remember(visibleApps, columns) { visibleApps.chunked(columns) }
            LazyColumn(
                state = homeList,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = sidePadding, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(painterResource(dev.tezvizard.personalization.R.drawable.tezvizard_logo), null, Modifier.size(42.dp))
                        Text(
                            "TezVizard",
                            modifier = Modifier.weight(1f),
                            color = palette.ink,
                            fontFamily = TezVizardBrandFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TvHeaderClock(weather, accent) { weatherOpen = true }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ToolbarAction("Home layout", R.drawable.ic_home_layout, accent) {
                                layoutOpen = !layoutOpen
                            }
                            ToolbarAction("Wallpaper", R.drawable.ic_wallpaper, accent, openWallpaper)
                            ToolbarAction("Personalization", R.drawable.ic_personalization, accent, personalize)
                            ToolbarAction("Stock Android TV Home", dev.tezvizard.personalization.R.drawable.ic_stock_home,
                                accent, openStockHome)
                        }
                    }
                }
                item {
                    if (!showNetworkActivity) {
                        TvWelcome(name, activeSeason)
                    } else if (maxWidth >= 600.dp) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { TvWelcome(name, activeSeason) }
                            TvNetworkTile(homeInForeground, Modifier.width(198.dp))
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TvWelcome(name, activeSeason)
                            TvNetworkTile(homeInForeground, Modifier.width(198.dp))
                        }
                    }
                }
                stickyHeader(key = "app-tabs") {
                    Box(Modifier.fillMaxWidth().background(palette.background).padding(vertical = 10.dp)) {
                        val shape = RoundedCornerShape(20.dp)
                        FlowRow(
                            Modifier.fillMaxWidth().clip(shape).background(palette.panel)
                                .border(1.dp, palette.track.copy(alpha = .38f), shape)
                                .padding(horizontal = 10.dp, vertical = 9.dp).focusGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HomeAction("All apps", accent, modifier = Modifier.focusRequester(appControls),
                                selected = !continueOpen && showingLibrary, icon = R.drawable.ic_home_layout) {
                                continueOpen = false
                                showAll = true
                            }
                            HomeAction("Favorites", accent, selected = !continueOpen && !showingLibrary, icon = R.drawable.ic_tv_star) {
                                continueOpen = false
                                showAll = false
                            }
                            HomeAction("Continue", accent, selected = continueOpen, icon = R.drawable.ic_tv_play) { continueOpen = true }
                            HomeAction("Manage apps", accent, icon = R.drawable.ic_tv_manage_apps) { manageOpen = true }
                            HomeAction("Settings", accent, icon = R.drawable.ic_tv_settings, onClick = openSettings)
                            HomeAction("Wi-Fi", accent, icon = R.drawable.ic_tv_wifi, onClick = openWifi)
                            HomeAction("Set as Home", accent, icon = R.drawable.ic_tv_set_home,
                                onClick = openHomeSetup)
                            HomeAction("Memory", accent, icon = R.drawable.ic_tv_memory) { memoryOpen = true }
                        }
                    }
                    LaunchedEffect(manageOpen) {
                        if (!manageOpen) appControls.requestFocus()
                    }
                }
                if (layoutOpen) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            HomeAction(if (largeTiles) "Tile size: Large" else "Tile size: Compact", accent, toggleTileSize)
                            HomeAction(if (showContinue) "Continue row: On" else "Continue row: Off", accent, toggleContinue)
                            HomeAction(if (lightTheme) "Theme: Light" else "Theme: Dark", accent, toggleTheme)
                            HomeAction("Done", accent) {
                                seasonsOpen = false
                                layoutOpen = false
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            HomeAction("Color: ${tvColor.label}", accent, cycleTvColor)
                            HomeAction(if (showWatchVideos) "Continue videos: On" else "Continue videos: Off", accent, toggleWatchVideos)
                            if (showWatchVideos) HomeAction(
                                when {
                                    lowMemoryMode -> "Online thumbnails: Paused"
                                    onlineArt -> "Online thumbnails: On"
                                    else -> "Online thumbnails: Off"
                                }, accent, enabled = !lowMemoryMode, onClick = toggleOnlineArt,
                            )
                            if (showWatchVideos && videosByApp.isEmpty()) {
                                Text("No in-progress videos shared by TV apps", color = palette.secondary, fontFamily = font)
                            }
                        }
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeAction("Seasonal style: ${season.label}", accent) { seasonsOpen = !seasonsOpen }
                            HomeAction(if (showNetworkActivity) "Network activity: On" else "Network activity: Off",
                                accent, toggleNetworkActivity)
                        }
                    }
                    if (seasonsOpen) {
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                TvSeason.entries.forEach { option ->
                                    HomeAction(option.label, accent, selected = season == option) { changeSeason(option) }
                                }
                            }
                        }
                    }
                }
                if (showContinue && continueOpen && visibleRecentApps.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                "Recent apps",
                                color = palette.ink,
                                fontFamily = font,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 5.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(visibleRecentApps, key = TvApp::id) { app ->
                                    Box(Modifier.width(if (largeTiles) 164.dp else 124.dp)) {
                                        AppTile(app, app.label, accent, lowMemoryMode) { resumeApp(app) }
                                    }
                                }
                            }
                        }
                    }
                }
                if (showContinue && showWatchVideos && continueOpen) {
                    for ((packageName, videos) in videosByApp) {
                        val app = appsById.getValue(packageName)
                        item(key = "watch-${app.id}") {
                            WatchVideoRow(app.label, videos, accent, onlineArt, lowMemoryMode, resumeVideo) { clearContinue(app.id) }
                        }
                    }
                }
                if (continueOpen) {
                    if (!showContinue || (visibleRecentApps.isEmpty() && videosByApp.isEmpty())) {
                        item {
                            val message = when {
                                !showContinue -> "Continue is off in Home layout."
                                showWatchVideos && !watchReady -> "Checking for unfinished titles…"
                                else -> "Nothing to continue yet."
                            }
                            Text(message, color = palette.secondary, fontFamily = font, fontSize = 17.sp)
                        }
                    }
                } else {
                    if (visibleApps.isEmpty()) {
                        item {
                            Text(
                                if (showingLibrary) "No visible TV apps. Use Manage apps to show them."
                                else "No favorites yet. Use Manage apps to pin one.",
                                color = palette.ink,
                                fontFamily = font,
                            )
                        }
                    }
                    items(appRows, key = { row -> "apps-${row.first().id}" }) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(tileGap)) {
                            row.forEach { app ->
                                key(app.id) {
                                    Box(Modifier.weight(1f)) {
                                        AppTile(app, app.label, accent, lowMemoryMode) { launch(app) }
                                    }
                                }
                            }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ManageTvApps(
    apps: List<TvApp>, favorites: List<String>, hidden: Set<String>, accent: Color,
    toggleFavorite: (TvApp) -> Unit, toggleHidden: (TvApp) -> Unit,
    move: (String, Int) -> Unit, pinAll: (Boolean) -> Unit, close: () -> Unit,
) {
    val palette = LocalTvPalette.current
    val done = remember { FocusRequester() }
    var reorder by rememberSaveable { mutableStateOf(false) }
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    val pinned = favorites.mapNotNull(apps.associateBy(TvApp::id)::get)
    val movable = pinned.filterNot { it.id in hidden }
    val movingIndex = movable.indexOfFirst { it.id == moving }
    val appRows = if (reorder) movable else apps
    val list = rememberLazyListState()
    val endReorder = {
        moving = null
        reorder = false
    }
    Dialog(onDismissRequest = {
        when {
            moving != null -> moving = null
            reorder -> endReorder()
            else -> close()
        }
    }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(.88f).background(palette.panel, RoundedCornerShape(22.dp)).padding(20.dp)
                .onPreviewKeyEvent { event ->
                    val active = moving ?: return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp, Key.DirectionDown -> {
                            if (event.type == KeyEventType.KeyDown) {
                                move(active, if (event.key == Key.DirectionUp) -1 else 1)
                            }
                            true
                        }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (event.type == KeyEventType.KeyUp) moving = null
                            true
                        }
                        else -> false
                    }
                },
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (reorder) "Reorder favorites" else "Manage apps", Modifier.weight(1f), color = palette.ink,
                    fontFamily = LocalPersonalizationFont.current, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                if (!reorder) {
                    HomeAction("Pin all", accent, enabled = apps.any { it.id !in hidden && it.id !in favorites }) { pinAll(true) }
                    HomeAction("Unpin all", accent, enabled = favorites.isNotEmpty()) { pinAll(false) }
                    HomeAction("Reorder", accent, enabled = movable.size > 1) {
                        reorder = true
                    }
                }
                HomeAction("Done", accent, modifier = Modifier.focusRequester(done)) {
                    if (reorder) endReorder() else close()
                }
            }
            Text(
                when {
                    moving != null -> "Press Up or Down to move the app. Press OK to finish."
                    reorder -> "Select a favorite to move it."
                    else -> "Pin or hide apps. Pin all adds visible apps."
                }, color = palette.secondary, fontFamily = LocalPersonalizationFont.current,
            )
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), state = list,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(appRows, key = TvApp::id) { app ->
                    if (reorder) {
                        val index = movable.indexOf(app)
                        HomeAction(
                            "${index + 1}.  ${app.label}", accent,
                            modifier = Modifier.fillMaxWidth(),
                            selected = moving == app.id,
                        ) { moving = if (moving == app.id) null else app.id }
                    } else {
                        Row(Modifier.fillMaxWidth().background(palette.card, RoundedCornerShape(12.dp)).padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(app.label, Modifier.weight(1f), color = palette.ink, fontFamily = LocalPersonalizationFont.current,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            HomeAction(if (app.id in favorites) "Unpin" else "Pin", accent) { toggleFavorite(app) }
                            HomeAction(if (app.id in hidden) "Show" else "Hide", accent) { toggleHidden(app) }
                        }
                    }
                }
            }
        }
        LaunchedEffect(reorder) {
            list.scrollToItem(0)
            done.requestFocus()
        }
        LaunchedEffect(movingIndex) {
            if (movingIndex >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == movingIndex }) {
                list.scrollToItem(movingIndex)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ToolbarAction(
    label: String,
    icon: Int,
    accent: Color,
    onClick: () -> Unit,
) {
    val palette = LocalTvPalette.current
    var focused by remember { mutableStateOf(false) }
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        colors = IconButtonDefaults.colors(
            containerColor = palette.action,
            focusedContainerColor = accent,
        ),
    ) {
        Image(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(23.dp),
            colorFilter = ColorFilter.tint(if (focused) Color(0xFF0B141B) else palette.ink),
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun HomeAction(label: String, accent: Color, onClick: () -> Unit) {
    HomeAction(label, accent, modifier = Modifier, onClick = onClick)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun HomeAction(
    label: String, accent: Color, modifier: Modifier = Modifier, selected: Boolean = false,
    enabled: Boolean = true, icon: Int? = null, onClick: () -> Unit,
) {
    val palette = LocalTvPalette.current
    var focused by remember { mutableStateOf(false) }
    Button(
        onClick = onClick,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        enabled = enabled,
        contentPadding = if (icon != null) PaddingValues(horizontal = 10.dp, vertical = 8.dp) else ButtonDefaults.ContentPadding,
        colors = ButtonDefaults.colors(
            containerColor = if (selected) palette.selected else palette.action,
            contentColor = palette.ink,
            focusedContainerColor = accent,
            focusedContentColor = Color(0xFF0B141B),
        ),
    ) {
        if (icon != null) {
            Image(painterResource(icon), null, Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(if (focused) Color(0xFF0B141B) else palette.ink))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, fontFamily = LocalPersonalizationFont.current, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private data class AppArtwork(val bitmap: ImageBitmap, val banner: Boolean)
private data class AppArtworkKey(val component: ComponentName, val lowMemory: Boolean, val revision: Int)
private val appArtwork = object : LruCache<AppArtworkKey, AppArtwork>(3 * 1024 * 1024) {
    override fun sizeOf(key: AppArtworkKey, value: AppArtwork): Int = value.bitmap.width * value.bitmap.height * 4
}

@OptIn(ExperimentalCoroutinesApi::class)
private val artworkDispatcher = Dispatchers.IO.limitedParallelism(2)

private var artworkRevision by mutableIntStateOf(0)

internal fun clearAppArtworkCache() {
    artworkRevision++
    appArtwork.evictAll()
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun AppTile(app: TvApp, label: String, accent: Color, lowMemoryMode: Boolean, onClick: () -> Unit) {
    val palette = LocalTvPalette.current
    val packageManager = LocalContext.current.packageManager
    val revision = artworkRevision
    val artworkKey = remember(app.component, lowMemoryMode, revision) { AppArtworkKey(app.component, lowMemoryMode, revision) }
    var artwork by remember(artworkKey) { mutableStateOf(appArtwork.get(artworkKey)) }
    LaunchedEffect(artworkKey, packageManager) {
        if (artwork != null) return@LaunchedEffect
        val loaded = withContext(artworkDispatcher) {
            appArtwork.get(artworkKey)?.let { return@withContext it }
            try {
                val banner = if (lowMemoryMode) null else packageManager.getActivityBanner(app.component)
                if (banner == null) {
                    val iconSize = if (lowMemoryMode) 56 else 96
                    AppArtwork(packageManager.getActivityIcon(app.component).render(iconSize, iconSize), false)
                } else {
                    AppArtwork(banner.render(256, 144), true)
                }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
        artwork = loaded
        if (loaded != null && artworkRevision == revision) appArtwork.put(artworkKey, loaded)
    }
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ButtonDefaults.colors(
            containerColor = palette.card,
            contentColor = palette.ink,
            focusedContainerColor = accent,
            focusedContentColor = Color(0xFF0B141B),
        ),
        contentPadding = PaddingValues(8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().height(if (lowMemoryMode) 56.dp else 72.dp),
                contentAlignment = Alignment.Center,
            ) {
                val art = artwork
                if (art != null) {
                    Image(
                        bitmap = art.bitmap,
                        contentDescription = null,
                        modifier = if (art.banner) {
                            Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
                        } else {
                            Modifier.size(42.dp)
                        },
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Text(app.label.take(1), fontFamily = LocalPersonalizationFont.current, fontSize = 25.sp)
                }
            }
            Text(
                label,
                fontFamily = LocalPersonalizationFont.current,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun Drawable.render(width: Int, height: Int): ImageBitmap {
    val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    setBounds(0, 0, width, height)
    draw(Canvas(image))
    return image.asImageBitmap()
}
