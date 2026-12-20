package io.github.matteosmilz.stonemark.tracking.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener2
import android.hardware.SensorManager
import android.os.SystemClock
import java.util.concurrent.Executor
import uniffi.stonemark_ffi.PressureSample

class PressureRecorder private constructor(
    private val manager: SensorManager,
    private val sensor: Sensor,
    private val executor: Executor,
    private var visible: Boolean,
    private val onSamples: (List<PressureSample>) -> Unit,
) {
    private val buffer = ArrayList<PressureSample>()
    private var bucket = NONE
    private var sum = 0.0
    private var count = 0
    private var lastFlushMs = SystemClock.elapsedRealtime()

    @Volatile
    private var running = false

    private val listener = object : SensorEventListener2 {
        override fun onSensorChanged(event: SensorEvent) {
            val timeMs = wallClockMs(event.timestamp)
            val hpa = event.values[0].toDouble()
            executor.execute { if (running) add(timeMs, hpa) }
        }

        override fun onFlushCompleted(sensor: Sensor) {
            executor.execute {
                if (running && visible) {
                    manager.unregisterListener(this)
                    register()
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    }

    fun start() {
        running = true
        register()
    }

    fun setVisible(value: Boolean) {
        if (value == visible) return
        visible = value
        if (value) {
            manager.flush(listener)
            flush()
        } else {
            manager.unregisterListener(listener)
            register()
        }
    }

    fun stop() {
        running = false
        manager.unregisterListener(listener)
        close()
        flush()
    }

    private fun register() {
        val latencyUs = if (visible) 0 else BATCH_US
        manager.registerListener(listener, sensor, SAMPLING_US, latencyUs)
    }

    private fun add(timeMs: Long, hpa: Double) {
        val key = timeMs / AVERAGE_MS
        if (key != bucket) {
            close()
            bucket = key
        }
        sum += hpa
        count++
        val every = if (visible) FLUSH_VISIBLE_MS else FLUSH_HIDDEN_MS
        if (SystemClock.elapsedRealtime() - lastFlushMs >= every) flush()
    }

    private fun close() {
        if (count > 0) {
            buffer.add(PressureSample(timeMs = bucket * AVERAGE_MS + AVERAGE_MS / 2, hpa = sum / count))
        }
        sum = 0.0
        count = 0
        bucket = NONE
    }

    private fun flush() {
        if (buffer.isNotEmpty()) {
            onSamples(buffer.toList())
            buffer.clear()
        }
        lastFlushMs = SystemClock.elapsedRealtime()
    }

    companion object {
        fun create(
            context: Context,
            executor: Executor,
            visible: Boolean,
            onSamples: (List<PressureSample>) -> Unit,
        ): PressureRecorder? {
            val manager = context.getSystemService(SensorManager::class.java) ?: return null
            val sensor = manager.getDefaultSensor(Sensor.TYPE_PRESSURE, true)
                ?: manager.getDefaultSensor(Sensor.TYPE_PRESSURE)
                ?: return null
            return PressureRecorder(manager, sensor, executor, visible, onSamples)
        }

        private const val SAMPLING_US = 1_000_000
        private const val BATCH_US = 60_000_000

        private const val AVERAGE_MS = 5_000L

        private const val FLUSH_VISIBLE_MS = 10_000L
        private const val FLUSH_HIDDEN_MS = 60_000L

        private const val NONE = Long.MIN_VALUE
    }
}

private fun wallClockMs(timestampNs: Long): Long =
    System.currentTimeMillis() - (SystemClock.elapsedRealtimeNanos() - timestampNs) / 1_000_000
