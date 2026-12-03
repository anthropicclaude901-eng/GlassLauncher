package com.glasslauncher.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/** Used only for system-wide actions a launcher cannot perform on its own. */
class LauncherAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: LauncherAccessibilityService? = null }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}

object SystemActions {
    fun lockScreen(ctx: Context) = run(ctx, minSdk = 28) { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) }
    fun openShade(ctx: Context) = run(ctx) { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) }
    fun recents(ctx: Context) = run(ctx) { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) }
    fun screenshot(ctx: Context) = run(ctx, minSdk = 28) { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) }

    @android.annotation.SuppressLint("NewApi")
    private fun run(ctx: Context, minSdk: Int = 24, block: (LauncherAccessibilityService) -> Unit) {
        if (android.os.Build.VERSION.SDK_INT < minSdk) {
            Toast.makeText(ctx, "Not supported on this Android version", Toast.LENGTH_SHORT).show(); return
        }
        val s = LauncherAccessibilityService.instance
        if (s != null) block(s) else {
            Toast.makeText(ctx, "Enable the GlassLauncher accessibility service first", Toast.LENGTH_LONG).show()
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
