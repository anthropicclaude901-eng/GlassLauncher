package com.glasslauncher.system

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import com.glasslauncher.core.LauncherSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface IslandEvent { val id: String }
data class CallEvent(val title: String, val text: String, val pkg: String) : IslandEvent { override val id = "call" }
data class TimerEvent(val remainingMs: Long, val done: Boolean) : IslandEvent { override val id = "timer" }
data class StopwatchEvent(val elapsedMs: Long, val running: Boolean) : IslandEvent { override val id = "stopwatch" }
data class NavEvent(val title: String, val text: String, val pkg: String) : IslandEvent { override val id = "nav" }
data class MediaEvent(val info: MediaInfo) : IslandEvent { override val id = "media" }
data class ChargingEvent(val percent: Int) : IslandEvent { override val id = "charging" }
data class OngoingEvent(val title: String, val text: String, val pkg: String) : IslandEvent { override val id = "ongoing" }

/**
 * Collects live events for the Dynamic Island pill: calls, timer, stopwatch, navigation, music,
 * charging and ongoing progress notifications (downloads, rides, deliveries). Highest priority first.
 * Timer and stopwatch are built in (Android gives launchers no access to the Clock app's timers).
 */
@Singleton
class IslandController @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val quick: QuickSettingsController
) {
    @Volatile private var timerEnd = 0L
    @Volatile private var timerDoneShownAt = 0L
    @Volatile private var swRunning = false
    @Volatile private var swStartedAt = 0L
    @Volatile private var swAccum = 0L

    fun startTimer(minutes: Int) { timerEnd = SystemClock.elapsedRealtime() + minutes * 60_000L; timerDoneShownAt = 0L }
    fun cancelTimer() { timerEnd = 0L; timerDoneShownAt = 0L }
    fun stopwatchToggle() {
        val now = SystemClock.elapsedRealtime()
        if (swRunning) { swAccum += now - swStartedAt; swRunning = false } else { swStartedAt = now; swRunning = true }
    }
    fun stopwatchReset() { swRunning = false; swAccum = 0L }

    fun compute(s: LauncherSettings): List<IslandEvent> {
        if (!s.islandEnabled) return emptyList()
        val now = SystemClock.elapsedRealtime()
        val out = mutableListOf<IslandEvent>()
        val notifs = NotificationHub.items.value

        if (s.islandCalls) notifs.firstOrNull { it.category == "call" }?.let { out += CallEvent(it.title, it.text, it.pkg) }

        if (timerEnd > 0L) {
            val left = timerEnd - now
            if (left > 0) out += TimerEvent(left, false) else {
                if (timerDoneShownAt == 0L) { timerDoneShownAt = now; buzz() }
                if (now - timerDoneShownAt < 10_000) out += TimerEvent(0, true) else cancelTimer()
            }
        }
        if (swRunning || swAccum > 0L) {
            val elapsed = swAccum + if (swRunning) now - swStartedAt else 0L
            out += StopwatchEvent(elapsed, swRunning)
        }
        notifs.firstOrNull { it.category == "navigation" }?.let { out += NavEvent(it.title, it.text, it.pkg) }
        if (s.islandMedia) quick.activeMedia()?.takeIf { it.playing }?.let { out += MediaEvent(it) }
        if (s.islandCharging) charging()?.let { out += ChargingEvent(it) }
        if (s.islandOngoing) {
            notifs.firstOrNull { it.ongoing && it.hasProgress && it.category != "call" && it.category != "navigation" && it.title.isNotBlank() }
                ?.let { out += OngoingEvent(it.title, it.text, it.pkg) }
        }
        return out
    }

    private fun charging(): Int? {
        val i: Intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return if (plugged && level >= 0) level * 100 / scale else null
    }

    private fun buzz() {
        runCatching {
            @Suppress("DEPRECATION")
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
