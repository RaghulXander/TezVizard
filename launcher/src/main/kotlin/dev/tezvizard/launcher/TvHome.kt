package dev.tezvizard.launcher

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import dev.tezvizard.personalization.LocalPersonalizationFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun TvHome(
    name: String,
    accent: Color,
    wallpaper: ImageBitmap?,
    openWallpaper: () -> Unit,
    apps: List<TvApp>,
    appsLoaded: Boolean,
    favorites: Set<String>,
    hiddenApps: Set<String>,
    recentApps: List<TvApp>,
    showContinue: Boolean,
    largeTiles: Boolean,
    toggleContinue: () -> Unit,
    toggleTileSize: () -> Unit,
    launch: (TvApp) -> Unit,
    toggleFavorite: (TvApp) -> Unit,
    toggleHidden: (TvApp) -> Unit,
    personalize: () -> Unit,
    openSettings: () -> Unit,
) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var layoutOpen by rememberSaveable { mutableStateOf(false) }
    var managingVisibility by rememberSaveable { mutableStateOf(false) }
    val availableApps = apps.filterNot { it.id in hiddenApps }
    val dock = availableApps.filter { it.id in favorites }
    val visibleApps = when {
        managingVisibility -> apps
        showAll || editing || dock.isEmpty() -> availableApps
        else -> dock
    }
    val visibleRecentApps = recentApps.filterNot { it.id in hiddenApps }
    val font = LocalPersonalizationFont.current

    BackHandler(enabled = layoutOpen || editing || showAll || managingVisibility) {
        when {
            layoutOpen -> layoutOpen = false
            managingVisibility -> managingVisibility = false
            editing -> editing = false
            else -> showAll = false
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B141B))) {
        wallpaper?.let {
            Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Color(0xCC0B141B)))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (largeTiles) 164.dp else 124.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentPadding = PaddingValues(horizontal = 42.dp, vertical = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "TezVizard",
                        modifier = Modifier.weight(1f),
                        color = accent,
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HomeAction("Home layout", accent) { layoutOpen = !layoutOpen }
                    HomeAction("Wallpaper", accent, openWallpaper)
                    HomeAction("Personalization", accent, personalize)
                    HomeAction("TV settings", accent, openSettings)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF192B34), Color(0xFF111B25)),
                            ),
                        )
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    Text(
                        if (name.isBlank()) "Welcome home" else "Welcome, $name",
                        color = Color.White,
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (layoutOpen) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HomeAction(if (largeTiles) "Tile size: Large" else "Tile size: Compact", accent, toggleTileSize)
                        HomeAction(if (showContinue) "Continue row: On" else "Continue row: Off", accent, toggleContinue)
                        HomeAction("App visibility", accent) {
                            editing = false
                            layoutOpen = false
                            managingVisibility = true
                        }
                        HomeAction("Done", accent) { layoutOpen = false }
                    }
                }
            }
            if (showContinue && !managingVisibility && visibleRecentApps.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Continue",
                            color = Color.White,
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
                                    AppTile(app, app.label, accent) { launch(app) }
                                }
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        when {
                            managingVisibility -> "App visibility"
                            editing -> "Choose favorites"
                            dock.isEmpty() || showAll -> "All apps"
                            else -> "Favorites"
                        },
                        modifier = Modifier.weight(1f),
                        color = Color.White,
                        fontFamily = font,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                    )
                    if (!editing && !managingVisibility && dock.isNotEmpty()) {
                        HomeAction(if (showAll) "Favorites" else "All apps", accent) {
                            showAll = !showAll
                        }
                    }
                    if (managingVisibility) {
                        HomeAction("Done", accent) { managingVisibility = false }
                    } else if (availableApps.isNotEmpty()) {
                        HomeAction(if (editing) "Done" else "Edit favorites", accent) {
                            editing = !editing
                        }
                    }
                }
            }
            if (visibleApps.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        if (appsLoaded) "No TV apps available" else "Loading apps…",
                        color = Color.White,
                        fontFamily = font,
                    )
                }
            }
            items(visibleApps, key = TvApp::id) { app ->
                val label = when {
                    managingVisibility && app.id in hiddenApps -> "Show ${app.label}"
                    managingVisibility -> "Hide ${app.label}"
                    editing && app.id in favorites -> "Unpin ${app.label}"
                    editing -> "Pin ${app.label}"
                    else -> app.label
                }
                AppTile(app, label, accent) {
                    when {
                        managingVisibility -> toggleHidden(app)
                        editing -> toggleFavorite(app)
                        else -> launch(app)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HomeAction(label: String, accent: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.colors(
            containerColor = Color(0xFF27343D),
            contentColor = Color.White,
            focusedContainerColor = accent,
            focusedContentColor = Color(0xFF0B141B),
        ),
    ) {
        Text(
            label,
            fontFamily = LocalPersonalizationFont.current,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class AppArtwork(val bitmap: ImageBitmap, val banner: Boolean)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun AppTile(app: TvApp, label: String, accent: Color, onClick: () -> Unit) {
    val packageManager = LocalContext.current.packageManager
    val artwork by produceState<AppArtwork?>(null, app.component, packageManager) {
        value = withContext(Dispatchers.IO) {
            try {
                val banner = packageManager.getActivityBanner(app.component)
                if (banner == null) {
                    AppArtwork(packageManager.getActivityIcon(app.component).render(96, 96), false)
                } else {
                    AppArtwork(banner.render(256, 144), true)
                }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ButtonDefaults.colors(
            containerColor = Color(0xFF1B2932),
            contentColor = Color.White,
            focusedContainerColor = accent,
            focusedContentColor = Color(0xFF0B141B),
        ),
        contentPadding = PaddingValues(8.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().height(64.dp),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun Drawable.render(width: Int, height: Int): ImageBitmap {
    val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    setBounds(0, 0, width, height)
    draw(Canvas(image))
    return image.asImageBitmap()
}
