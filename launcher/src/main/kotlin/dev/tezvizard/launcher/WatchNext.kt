package dev.tezvizard.launcher

import android.content.ContentResolver
import android.content.Intent
import android.media.tv.TvContract.WatchNextPrograms as Programs
import java.net.URISyntaxException

internal const val READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS"

internal data class WatchNextVideo(
    val id: Long,
    val packageName: String,
    val title: String,
    val position: Long,
    val duration: Long,
    val uri: String,
    val poster: String?,
) {
    val historyKey: String get() = "$packageName/$id/$position"

    fun resumeIntent(): Intent? {
        val intent = try {
            Intent.parseUri(uri, Intent.URI_INTENT_SCHEME or Intent.URI_ANDROID_APP_SCHEME)
        } catch (_: URISyntaxException) {
            return null
        }
        if (intent.component?.packageName?.let { it != packageName } == true) return null
        if (intent.action != Intent.ACTION_VIEW && intent.action != Intent.ACTION_MAIN) return null
        return intent.apply {
            selector = null
            setPackage(packageName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }
}

internal fun readWatchNext(resolver: ContentResolver): List<WatchNextVideo> {
    val columns = arrayOf("_id", "package_name", Programs.COLUMN_TITLE, Programs.COLUMN_INTENT_URI,
        Programs.COLUMN_LAST_PLAYBACK_POSITION_MILLIS, Programs.COLUMN_DURATION_MILLIS,
        Programs.COLUMN_WATCH_NEXT_TYPE, Programs.COLUMN_BROWSABLE, Programs.COLUMN_POSTER_ART_URI)
    return try {
        resolver.query(Programs.CONTENT_URI, columns,
            null, null,
            "${Programs.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS} DESC")?.use { cursor ->
            val groups = linkedMapOf<String, MutableList<WatchNextVideo>>()
            var remaining = 96
            while (remaining-- > 0 && cursor.moveToNext()) {
                if (cursor.getInt(6) != Programs.WATCH_NEXT_TYPE_CONTINUE || cursor.getInt(7) == 0) continue
                val pkg = cursor.getString(1)?.takeIf(String::isNotBlank) ?: continue
                val title = cursor.getString(2)?.takeIf(String::isNotBlank) ?: continue
                val uri = cursor.getString(3)?.takeIf(String::isNotBlank) ?: continue
                val position = cursor.getLong(4)
                val duration = cursor.getLong(5)
                if (position <= 0 || (duration > 0 && position >= duration)) continue
                if (groups.size >= 6 && pkg !in groups) continue
                val videos = groups.getOrPut(pkg) { mutableListOf() }
                if (videos.size >= 5 || videos.any { it.uri == uri }) continue
                videos.add(WatchNextVideo(cursor.getLong(0), pkg, title, position, duration, uri, cursor.getString(8)))
            }
            groups.values.flatten()
        }.orEmpty()
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: IllegalArgumentException) {
        emptyList()
    } catch (_: android.database.SQLException) {
        emptyList()
    }
}
