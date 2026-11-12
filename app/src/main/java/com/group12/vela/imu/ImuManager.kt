package com.group12.vela.imu

import android.os.SystemClock
import com.group12.vela.core.EventLog
import com.group12.vela.core.ImuChoice
import com.group12.vela.core.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sin

/** One orientation reading. */
class ImuSample(
    /** SystemClock.elapsedRealtimeNanos() - the same clock ultrasound frames are stamped with. */
    val timeNanos: Long,
    /** Orientation straight from the sensor, before tare. */
    val raw: Quat,
    /** Orientation after tare (and inversion if selected): what the app uses. */
    val orientation: Quat,
)

/**
 * A source of orientation readings.
 *
 * TO ADD THE REAL SENSOR (Yost 3-Space, or WitMotion if the team switches): write a class that
 * implements this interface, read the quaternion the same way ThreeSpaceAPI.py's
 * getTaredOrientation() does (Yost order X, Y, Z, W), and call [ImuManager.publish] with each
 * reading. Then add it to [ImuChoice] and to [ImuManager.sourceFor]. Nothing else in the app
 * changes: the 3D viewer, the "keep the probe flat" prompt and the recording already consume
 * whatever this produces.
 */
interface ImuSource {
    val name: String
    fun start(scope: CoroutineScope, publish: (Quat) -> Unit)
    fun stop()
}

/** A slowly rocking, slowly turning fake sensor so the IMU features can be tried today. */
class SimulatedImu : ImuSource {
    override val name = "Simulated IMU"
    private var job: Job? = null

    override fun start(scope: CoroutineScope, publish: (Quat) -> Unit) {
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            val t0 = SystemClock.elapsedRealtime()
            while (isActive) {
                val t = (SystemClock.elapsedRealtime() - t0) / 1000.0
                val roll = Quat.fromAxisAngle(1.0, 0.0, 0.0, 18.0 * sin(t * 0.9))
                val pitch = Quat.fromAxisAngle(0.0, 1.0, 0.0, 12.0 * sin(t * 0.6 + 1.0))
                val yaw = Quat.fromAxisAngle(0.0, 0.0, 1.0, 25.0 * t)
                publish((yaw * pitch * roll).normalized())
                delay(20) // 50 Hz
            }
        }
    }

    override fun stop() {
        job?.cancel()
        job = null
    }
}

/**
 * Chooses the IMU source, applies tare and inversion (the same two things the `t` and `i` keys
 * do in imu_3d.py), and publishes the latest sample.
 */
class ImuManager(
    private val scope: CoroutineScope,
    private val settingsStore: SettingsStore,
) {
    private val _sample = MutableStateFlow<ImuSample?>(null)
    val sample: StateFlow<ImuSample?> = _sample.asStateFlow()

    private val _sourceName = MutableStateFlow("Off")
    val sourceName: StateFlow<String> = _sourceName.asStateFlow()

    private var source: ImuSource? = null

    @Volatile private var tareReference: Quat = Quat.IDENTITY
    @Volatile private var lastRaw: Quat? = null
    private var started = false

    fun start() {
        if (started) return
        started = true
        scope.launch {
            settingsStore.settings
                // The simulated sensor is only allowed in demo mode.
                .map { if (it.demoMode) it.imuChoice else ImuChoice.OFF }
                .distinctUntilChanged()
                .collect { choice -> switchTo(choice) }
        }
    }

    private fun sourceFor(choice: ImuChoice): ImuSource? = when (choice) {
        ImuChoice.OFF -> null
        ImuChoice.SIMULATED -> SimulatedImu()
    }

    private fun switchTo(choice: ImuChoice) {
        source?.stop()
        _sample.value = null
        lastRaw = null
        tareReference = Quat.IDENTITY
        val next = sourceFor(choice)
        source = next
        _sourceName.value = next?.name ?: "Off"
        next?.start(scope) { raw -> publish(raw) }
        EventLog.add("IMU", "IMU source: ${_sourceName.value}")
    }

    /** Hand a new raw reading to the app. Safe to call from any thread. */
    fun publish(raw: Quat) {
        lastRaw = raw
        var q = tareReference.conjugate() * raw
        if (settingsStore.settings.value.imuInvert) q = q.conjugate()
        _sample.value = ImuSample(SystemClock.elapsedRealtimeNanos(), raw, q.normalized())
    }

    /** Treat the current pose as zero. */
    fun tare() {
        val raw = lastRaw ?: return
        tareReference = raw
        EventLog.add("IMU", "Tare")
    }

    /** Tilt away from the tared pose in degrees, or null when no IMU is running. */
    fun tiltDeg(): Double? = _sample.value?.orientation?.tiltDeg()
}
