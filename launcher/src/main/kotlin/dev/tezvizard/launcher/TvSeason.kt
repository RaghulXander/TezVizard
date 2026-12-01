package dev.tezvizard.launcher

import androidx.compose.ui.graphics.Color
import java.time.DayOfWeek
import java.time.LocalDate

internal enum class TvSeason(val label: String, val greeting: String, val tint: Color) {
    OFF("Off", "", Color.Unspecified),
    AUTO("Automatic", "", Color.Unspecified),
    BLACK_FRIDAY("Black Friday", "Black Friday", Color(0xFFC8B8FA)),
    CHRISTMAS("Christmas", "Merry Christmas", Color(0xFFA5DBBE)),
    NEW_YEAR("New Year", "Happy New Year", Color(0xFFFFD68F)),
    PONGAL("Pongal", "Happy Pongal", Color(0xFFF4BD78)),
    HOLI("Holi", "Happy Holi", Color(0xFFF3A6D4)),
    DIWALI("Diwali", "Happy Diwali", Color(0xFFFFBD80));

    fun resolve(date: LocalDate): TvSeason {
        if (this != AUTO) return this
        return when {
            date.monthValue == 11 && date.dayOfMonth in 23..29 &&
                date.minusDays(1).dayOfWeek == DayOfWeek.THURSDAY -> BLACK_FRIDAY
            date.monthValue == 12 && date.dayOfMonth in 24..25 -> CHRISTMAS
            (date.monthValue == 12 && date.dayOfMonth == 31) ||
                (date.monthValue == 1 && date.dayOfMonth == 1) -> NEW_YEAR
            else -> OFF
        }
    }
}
