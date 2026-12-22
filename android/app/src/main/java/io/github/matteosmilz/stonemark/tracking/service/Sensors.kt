package io.github.matteosmilz.stonemark.tracking.service

import android.content.Context
import io.github.matteosmilz.stonemark.tracking.GpsStatus
import io.github.matteosmilz.stonemark.tracking.Recording
import java.util.concurrent.ExecutorService
import uniffi.stonemark_ffi.PressureSample
import uniffi.stonemark_ffi.RecordedPoint

internal class Sensors(
    private val context: Context,
    private val executor: ExecutorService,
    private val onPoints: (List<RecordedPoint>) -> Unit,
    private val onPressure: (List<PressureSample>) -> Unit,
) {
    private var location: LocationRecorder? = null
    private var pressure: PressureRecorder? = null
    private var visible = false

    fun full() {
        location?.setLight(false) ?: run {
            location = LocationRecorder(context, executor, visible, false, onPoints).also { it.start() }
        }
        if (pressure == null) {
            pressure = PressureRecorder.create(context, executor, visible, onPressure)?.also { it.start() }
        }
    }

    fun light() {
        pressure?.stop()
        pressure = null
        location?.setLight(true) ?: run {
            location = LocationRecorder(context, executor, visible, true, onPoints).also { it.start() }
        }
    }

    fun setLight(light: Boolean) {
        location?.setLight(light)
    }

    fun stop() {
        location?.stop()
        location = null
        pressure?.stop()
        pressure = null
        Recording.publishGps(GpsStatus())
    }

    fun setVisible(value: Boolean) {
        visible = value
        location?.setVisible(value)
        pressure?.setVisible(value)
    }
}
