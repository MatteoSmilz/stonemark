package io.github.matteosmilz.stonemark.tracking.service

internal class ServiceAlertSink(private val notification: RecordingNotification, private val sensors: Sensors) :
    PauseAlerts.Sink {
    override fun driving(sinceMs: Long) {
        notification.driving(sinceMs)
    }

    override fun drivingInPause() {
        notification.drivingInPause()
    }

    override fun walkingInPause(sinceMs: Long) {
        notification.walkingInPause(sinceMs)
    }

    override fun lightGps(light: Boolean) {
        sensors.setLight(light)
    }
}
