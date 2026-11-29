package dev.tezvizard.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

class TvShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shortcut = intent.data?.takeIf { it.scheme == "tezvizard" && it.host == "open" }
            ?.pathSegments?.singleOrNull()
        when (shortcut) {
            "home" -> {
                startActivity(TvHomeRouting.launcherIntent(this))
                finish()
                return
            }
            "stock" -> {
                if (!TvHomeRouting.openStock(this)) {
                    Toast.makeText(this, "Stock Android TV Home is unavailable.", Toast.LENGTH_SHORT).show()
                }
                finish()
                return
            }
        }
        val settingsAction = when (shortcut) {
            "settings" -> Settings.ACTION_SETTINGS
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "applications" -> Settings.ACTION_APPLICATION_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> null
        }
        if (settingsAction != null) {
            if (!openSettingsPage(settingsAction) && settingsAction != Settings.ACTION_SETTINGS) {
                openSettingsPage(Settings.ACTION_SETTINGS)
            }
            finish()
            return
        }
        val packages = when (shortcut) {
            "youtube" -> listOf("com.google.android.youtube.tv")
            "prime" -> listOf("com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient")
            "hotstar" -> listOf("in.startv.hotstar.dplus.tv", "in.startv.hotstar")
            "zee5" -> listOf("com.graymatrix.did", "com.zee5.tv")
            "sony" -> listOf("com.sonyliv")
            "spotify" -> listOf("com.spotify.tv.android", "com.spotify.music")
            "vlc" -> listOf("org.videolan.vlc")
            "playstore" -> listOf("com.android.vending")
            "netflix" -> listOf("com.netflix.ninja", "com.netflix.mediaclient")
            "files" -> listOf("com.xiaomi.mitv.mediaexplorer", "com.estrongs.android.pop",
                "com.lonelycatgames.Xplore", "com.alphainventor.filemanager", "me.zhanghai.android.files",
                "com.google.android.documentsui", "com.android.documentsui")
            else -> emptyList()
        }
        val launch = packages.firstNotNullOfOrNull { id ->
            packageManager.getLeanbackLaunchIntentForPackage(id) ?: packageManager.getLaunchIntentForPackage(id)
        }
        if (packages.isNotEmpty()) {
            val opened = launch != null && runCatching { startActivity(launch) }.isSuccess
            if (!opened) Toast.makeText(this, "This TV app is unavailable.", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    @Suppress("DEPRECATION")
    private fun openSettingsPage(action: String): Boolean {
        val intent = Intent(action)
        val pages = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo }
            .filter { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 && !it.name.contains("Stub") }
        val page = pages.firstOrNull { it.packageName == "com.android.tv.settings" } ?: pages.firstOrNull() ?: return false
        return runCatching {
            startActivity(intent.setComponent(ComponentName(page.packageName, page.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }
}
