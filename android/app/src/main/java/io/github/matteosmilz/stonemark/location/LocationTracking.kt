package io.github.matteosmilz.stonemark.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import io.github.matteosmilz.stonemark.R
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.OnCameraTrackingChangedListener
import org.maplibre.android.location.engine.LocationEngineRequest
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap as MapController

enum class Follow {
    Off,

    Position,

    Heading,

    ;

    fun next(): Follow = when (this) {
        Off -> Position
        Position -> Heading
        Heading -> Position
    }
}

object LocationTracking {

    @SuppressLint("MissingPermission")
    fun enable(context: Context, map: MapController, color: Int, onDismissed: () -> Unit) {
        map.getStyle { style ->
            val component = map.locationComponent
            if (!component.isLocationComponentActivated) {
                val options = LocationComponentOptions.builder(context)
                    .foregroundDrawable(R.drawable.location_dot)
                    .foregroundDrawableStale(R.drawable.location_dot_stale)
                    .backgroundDrawable(R.drawable.location_shadow)
                    .backgroundDrawableStale(R.drawable.location_shadow)
                    .bearingDrawable(R.drawable.location_heading)
                    .accuracyColor(color)
                    .accuracyAlpha(ACCURACY_ALPHA)
                    .elevation(0f)
                    .build()
                component.activateLocationComponent(
                    LocationComponentActivationOptions.builder(context, style)
                        .locationComponentOptions(options)
                        .useDefaultLocationEngine(false)
                        .build(),
                )
                component.addOnCameraTrackingChangedListener(object : OnCameraTrackingChangedListener {
                    override fun onCameraTrackingDismissed() = onDismissed()
                    override fun onCameraTrackingChanged(currentMode: Int) = Unit
                })
            }
            component.isLocationComponentEnabled = true
            component.renderMode = RenderMode.COMPASS
        }
    }

    fun follow(map: MapController, mode: Follow) {
        map.getStyle {
            val component = map.locationComponent
            if (!component.isLocationComponentActivated) return@getStyle
            when (mode) {
                Follow.Off -> component.cameraMode = CameraMode.NONE

                Follow.Position -> component.setCameraMode(
                    CameraMode.TRACKING,
                    TRANSITION_MS,
                    maxOf(map.cameraPosition.zoom, FOLLOW_MIN_ZOOM),
                    NORTH_UP,
                    null,
                    null,
                )

                Follow.Heading -> component.cameraMode = CameraMode.TRACKING_COMPASS
            }
        }
    }

    private const val ACCURACY_ALPHA = 0.15f
    private const val FOLLOW_MIN_ZOOM = 14.0
    private const val TRANSITION_MS = 750L
    private const val NORTH_UP = 0.0

    fun update(map: MapController, location: Location) {
        val component = map.locationComponent
        if (component.isLocationComponentActivated) component.forceLocationUpdate(location)
    }
}
