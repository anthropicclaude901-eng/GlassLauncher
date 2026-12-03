package com.glasslauncher.system

import android.app.Activity
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.glasslauncher.core.QuickTile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class TileState(val on: Boolean, val subtitle: String)
data class MediaInfo(val title: String, val artist: String, val playing: Boolean, val controller: MediaController)

/**
 * Real toggles where Android allows (flashlight, DND, auto-rotate, brightness, volume).
 * For Wi-Fi/Bluetooth/etc. Android blocks third-party toggling, so we open the system panel.
 */
@Singleton
class QuickSettingsController @Inject constructor(@ApplicationContext private val ctx: Context) {

    private val cam = ctx.getSystemService(CameraManager::class.java)
    private val torchId: String? = runCatching {
        cam.cameraIdList.firstOrNull { id ->
            val c = cam.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    }.getOrNull()

    val torchOn = MutableStateFlow(false)

    init {
        runCatching {
            cam.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchId) torchOn.value = enabled
                }
            }, null)
        }
    }

    private fun onOff(b: Boolean) = if (b) "On" else "Off"

    fun states(darkGlass: Boolean): Map<QuickTile, TileState> = QuickTile.entries.associateWith { t ->
        runCatching { stateOf(t, darkGlass) }.getOrDefault(TileState(false, "Off"))
    }

    @Suppress("DEPRECATION")
    private fun stateOf(t: QuickTile, darkGlass: Boolean): TileState = when (t) {
        QuickTile.WIFI -> ctx.getSystemService(WifiManager::class.java).isWifiEnabled.let { TileState(it, onOff(it)) }
        QuickTile.DATA -> {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val on = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            TileState(on, onOff(on))
        }
        QuickTile.BLUETOOTH -> (ctx.getSystemService(BluetoothManager::class.java).adapter?.isEnabled == true)
            .let { TileState(it, onOff(it)) }
        QuickTile.AIRPLANE -> (Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1)
            .let { TileState(it, onOff(it)) }
        QuickTile.FLASHLIGHT -> torchOn.value.let { TileState(it, onOff(it)) }
        QuickTile.ROTATE -> (Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1)
            .let { TileState(it, if (it) "Auto" else "Locked") }
        QuickTile.DND -> ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter
            .let { f -> (f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) }
            .let { TileState(it, onOff(it)) }
        QuickTile.LOCATION -> ctx.getSystemService(LocationManager::class.java).let { lm ->
            if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled else lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
        }.let { TileState(it, onOff(it)) }
        QuickTile.HOTSPOT -> TileState(false, "Open")
        QuickTile.BATTERY_SAVER -> ctx.getSystemService(PowerManager::class.java).isPowerSaveMode
            .let { TileState(it, onOff(it)) }
        QuickTile.DARK_MODE -> TileState(darkGlass, if (darkGlass) "Dark" else "Light")
        QuickTile.NFC -> (NfcAdapter.getDefaultAdapter(ctx)?.isEnabled == true).let { TileState(it, onOff(it)) }
    }

    private fun open(from: Context, i: Intent) {
        if (from !is Activity) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { from.startActivity(i) }
    }

    private fun writeSettingsIntent() =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun toggle(tile: QuickTile, from: Context) {
        when (tile) {
            QuickTile.WIFI, QuickTile.DATA ->
                open(from, Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIFI_SETTINGS))
            QuickTile.BLUETOOTH -> open(from, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            QuickTile.AIRPLANE -> open(from, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS))
            QuickTile.LOCATION -> open(from, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            QuickTile.BATTERY_SAVER -> open(from, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            QuickTile.NFC -> open(from, Intent(if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_NFC else Settings.ACTION_NFC_SETTINGS))
            QuickTile.HOTSPOT -> {
                val tether = Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings")
                if (tether.resolveActivity(ctx.packageManager) != null) open(from, tether)
                else open(from, Intent(Settings.ACTION_WIRELESS_SETTINGS))
            }
            QuickTile.FLASHLIGHT -> torchId?.let { runCatching { cam.setTorchMode(it, !torchOn.value) } }
            QuickTile.ROTATE -> {
                if (Settings.System.canWrite(ctx)) {
                    val cur = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
                    Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1 - cur)
                } else open(from, writeSettingsIntent())
            }
            QuickTile.DND -> {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                if (nm.isNotificationPolicyAccessGranted) {
                    val on = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                    nm.setInterruptionFilter(
                        if (on) NotificationManager.INTERRUPTION_FILTER_ALL else NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    )
                } else open(from, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
            QuickTile.DARK_MODE -> Unit // handled by the UI (it is a launcher setting)
        }
    }

    // ---- Sliders -------------------------------------------------------------------------

    fun brightness(): Float = runCatching {
        Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrDefault(0.5f)

    fun setBrightness(v: Float, from: Context) {
        if (!Settings.System.canWrite(ctx)) { open(from, writeSettingsIntent()); return }
        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (v * 255).toInt().coerceIn(1, 255))
    }

    private val audio get() = ctx.getSystemService(AudioManager::class.java)
    fun volume(): Float = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    fun setVolume(v: Float) {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (v * audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0)
    }

    // ---- Media (needs notification access) -------------------------------------------------

    fun activeMedia(): MediaInfo? = try {
        val msm = ctx.getSystemService(MediaSessionManager::class.java)
        val c = msm.getActiveSessions(ComponentName(ctx, NotificationService::class.java)).firstOrNull()
        c?.let {
            MediaInfo(
                title = it.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                artist = it.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                playing = it.playbackState?.state == PlaybackState.STATE_PLAYING,
                controller = it
            )
        }
    } catch (e: SecurityException) { null }
}
