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

internal enum class TvColor(val label: String) {
    OCEAN("Ocean"), FOREST("Forest"), EMBER("Ember");

    fun palette(light: Boolean): TvPalette = when (this) {
        OCEAN -> if (light) LightTvPalette else DarkTvPalette
        FOREST -> if (light) TvPalette(
            Color(0xFFF2F6EE), Color(0xFFFAFCF7), Color(0xFFE2ECD9), Color(0xFFCBE2BE), Color(0xFFF9FBF4),
            Color(0xFF213524), Color(0xFF425E45), Color(0xFFBED2B9), Color(0xFF247045), Color(0xDEF2F6EE),
        ) else TvPalette(
            Color(0xFF101A14), Color(0xFF213126), Color(0xFF2A4131), Color(0xFF3B5941), Color(0xFF18271E),
            Color(0xFFF0F8EC), Color(0xFFD0E5CE), Color(0xFF65836C), Color(0xFFA9E5A5), Color(0xCC101A14),
        )
        EMBER -> if (light) TvPalette(
            Color(0xFFFAF3EC), Color(0xFFFFFBF7), Color(0xFFF3E5D7), Color(0xFFF1D5BC), Color(0xFFFFF8F1),
            Color(0xFF40291E), Color(0xFF6E4C39), Color(0xFFDCC1AC), Color(0xFF975029), Color(0xDEFAF3EC),
        ) else TvPalette(
            Color(0xFF1C1512), Color(0xFF33251F), Color(0xFF462F23), Color(0xFF624232), Color(0xFF281D17),
            Color(0xFFFFF3E8), Color(0xFFEBD4C3), Color(0xFF8A6B5B), Color(0xFFFFBF93), Color(0xCC1C1512),
        )
    }
}
