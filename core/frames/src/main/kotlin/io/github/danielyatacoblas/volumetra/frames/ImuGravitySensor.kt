package io.github.danielyatacoblas.volumetra.frames

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import io.github.danielyatacoblas.volumetra.spatial.ComplementaryFilter
import io.github.danielyatacoblas.volumetra.spatial.RotationMath
import io.github.danielyatacoblas.volumetra.spatial.Vec3
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** IMU path used for gravity. The UI maps it to localized text. */
enum class ImuMode { FUSED_ROTATION_VECTOR, COMPLEMENTARY_FILTER, ACCELEROMETER_ONLY, NONE }

/**
 * Gravity direction in device coordinates.
 *
 * Prefers the fused `GAME_ROTATION_VECTOR` / `ROTATION_VECTOR`. Without them it runs our own
 * complementary filter on accelerometer + gyroscope.
 */
class ImuGravitySensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val fused: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accel: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyro: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val filter = ComplementaryFilter()
    private var lastAccel: Vec3? = null
    private var lastGyroNanos = 0L

    private val _gravity = MutableStateFlow<Vec3?>(null)
    val gravity: StateFlow<Vec3?> = _gravity.asStateFlow()

    /** Which IMU path is active; shown on the device check screen. */
    val mode: ImuMode = when {
        fused != null -> ImuMode.FUSED_ROTATION_VECTOR
        accel != null && gyro != null -> ImuMode.COMPLEMENTARY_FILTER
        accel != null -> ImuMode.ACCELEROMETER_ONLY
        else -> ImuMode.NONE
    }

    fun start() {
        val sm = sensorManager ?: return
        if (fused != null) {
            sm.registerListener(this, fused, SensorManager.SENSOR_DELAY_GAME)
        } else {
            accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            gyro?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
        filter.reset()
        lastAccel = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR -> {
                val r = RotationMath.rotationMatrixFromVector(event.values)
                _gravity.value = RotationMath.gravityInDevice(r)
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val a = Vec3(event.values[0].toDouble(), event.values[1].toDouble(), event.values[2].toDouble())
                lastAccel = a
                if (gyro == null) _gravity.value = (-a).normalized()
            }

            Sensor.TYPE_GYROSCOPE -> {
                val a = lastAccel ?: return
                val dt = if (lastGyroNanos == 0L) 0.0 else (event.timestamp - lastGyroNanos) / NANOS_PER_SECOND
                lastGyroNanos = event.timestamp
                val g = Vec3(event.values[0].toDouble(), event.values[1].toDouble(), event.values[2].toDouble())
                _gravity.value = filter.update(a, g, dt)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    private companion object {
        const val NANOS_PER_SECOND = 1e9
    }
}
