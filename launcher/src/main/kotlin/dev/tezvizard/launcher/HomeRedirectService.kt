package dev.tezvizard.launcher

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

private val stockHomePackages = listOf(
    "com.google.android.tvlauncher",
    "com.google.android.apps.tv.launcherx",
)

internal object TvHomeRouting {
    private var stockRequestedAt: Long? = null
    private var stockVisible = false

    fun launcherIntent(context: Context): Intent =
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun openStock(context: Context): Boolean {
        val component = stockHome(context) ?: return false
        stockRequestedAt = SystemClock.elapsedRealtime()
        stockVisible = false
        val launched = runCatching {
            context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!launched) stockRequestedAt = null
        return launched
    }

    fun redirect(context: Context, foreground: ComponentName): Boolean {
        if (foreground.packageName in stockHomePackages) {
            if (stockHome(context, foreground.packageName) != foreground) return false
            val pending = stockRequestedAt
            stockRequestedAt = null
            if (pending != null && SystemClock.elapsedRealtime() - pending < 8_000) stockVisible = true
            return !stockVisible
        }
        if (stockVisible && isActivity(context, foreground)) stockVisible = false
        return false
    }

    @Suppress("DEPRECATION")
    private fun isActivity(context: Context, component: ComponentName): Boolean =
        runCatching { context.packageManager.getActivityInfo(component, 0) }.isSuccess

    @Suppress("DEPRECATION")
    private fun stockHome(context: Context, onlyPackage: String? = null): ComponentName? {
        return (if (onlyPackage == null) stockHomePackages else listOf(onlyPackage)).firstNotNullOfOrNull { pkg ->
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(pkg)
            context.packageManager.queryIntentActivities(intent, 0).firstOrNull()?.activityInfo
                ?.let { ComponentName(it.packageName, it.name) }
        }
    }
}

class HomeRedirectService : AccessibilityService() {
    private var lastRedirect: Long? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        val className = event.className?.toString() ?: return
        if (!TvHomeRouting.redirect(this, ComponentName(packageName, className))) return
        val now = SystemClock.elapsedRealtime()
        if (lastRedirect?.let { now - it < 700 } == true) return
        lastRedirect = now
        runCatching { startActivity(TvHomeRouting.launcherIntent(this)) }
    }

    override fun onInterrupt() = Unit
}
