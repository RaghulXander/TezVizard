package dev.tezvizard.launcher

import android.app.Activity
import android.content.Intent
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
            "settings", "wifi" -> {
                val action = if (shortcut == "wifi") Settings.ACTION_WIFI_SETTINGS else Settings.ACTION_SETTINGS
                if (runCatching { startActivity(Intent(action)) }.isFailure && shortcut == "wifi") {
                    runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
                finish()
                return
            }
        }
        val packages = when (shortcut) {
            "youtube" -> listOf("com.google.android.youtube.tv")
            "prime" -> listOf("com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient")
            "hotstar" -> listOf("in.startv.hotstar.dplus.tv", "in.startv.hotstar")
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
}
