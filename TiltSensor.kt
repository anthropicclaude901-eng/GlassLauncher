package com.glasslauncher.system

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import javax.inject.Inject
import javax.inject.Singleton

/** Smoothed device tilt in -1..1 (x, y). Uses the accelerometer so it works on every phone (no gyroscope needed). */
@Singleton
class TiltSensor @Inject constructor(@ApplicationContext private val ctx: Context) {
    fun flow(): Flow<Pair<Float, Float>> = callbackFlow {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var fx = 0f
        var fy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = (-e.values[0] / 9.81f).coerceIn(-1f, 1f)
                val y = (e.values[1] / 9.81f).coerceIn(-1f, 1f)
                fx += (x - fx) * 0.08f
                fy += (y - fy) * 0.08f
                trySend(fx to fy)
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
        }
        if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) else trySend(0f to 0f)
        awaitClose { if (sensor != null) sm.unregisterListener(listener) }
    }.conflate()
}
