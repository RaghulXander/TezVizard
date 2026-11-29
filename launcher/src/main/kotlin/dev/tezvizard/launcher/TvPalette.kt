package dev.tezvizard.launcher

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

internal data class TvPalette(
    val background: Color,
    val card: Color,
    val action: Color,
    val selected: Color,
    val panel: Color,
    val ink: Color,
    val secondary: Color,
    val track: Color,
    val progress: Color,
    val wallpaperTint: Color,
)

internal val DarkTvPalette = TvPalette(
    Color(0xFF0B141B), Color(0xFF202F3A), Color(0xFF273F4B), Color(0xFF3B5664), Color(0xFF152630),
    Color(0xFFF5F8FC), Color(0xFFCEE0EA), Color(0xFF667C8A), Color(0xFF9DF3D5), Color(0xCC0B141B),
)
internal val LightTvPalette = TvPalette(
    Color(0xFFF2F6F7), Color.White, Color(0xFFE2EDF0), Color(0xFFC8E3DE), Color(0xFFF9FCFD),
    Color(0xFF142B39), Color(0xFF365465), Color(0xFFC5D8DF), Color(0xFF176E61), Color(0xDEF2F6F7),
)
internal val LocalTvPalette = staticCompositionLocalOf { DarkTvPalette }
