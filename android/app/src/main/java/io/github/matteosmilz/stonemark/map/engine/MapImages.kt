package io.github.matteosmilz.stonemark.map.engine

import android.content.Context
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import io.github.matteosmilz.stonemark.R
import kotlin.collections.iterator
import org.maplibre.android.maps.Style

object MapImages {
    private val TRAIL_NUMBERED = Color.parseColor("#C0392B")
    private val TRAIL_UNNUMBERED = Color.parseColor("#3E4743")

    private val PATTERNS = mapOf(
        "rock" to R.drawable.pattern_rock,
        "scree" to R.drawable.pattern_scree,
        "quarry" to R.drawable.pattern_quarry,
    )

    private val TINTED_ICONS = listOf(
        Triple("ferrata-cross", R.drawable.map_ferrata_cross, TRAIL_NUMBERED),
        Triple("restricted-cross", R.drawable.map_ferrata_cross, Color.parseColor("#A8A196")),
    )

    private val ICONS = mapOf(
        "poi-alpine_hut" to R.drawable.map_poi_alpine_hut,
        "poi-wilderness_hut" to R.drawable.map_poi_wilderness_hut,
        "poi-farm_hut" to R.drawable.map_poi_farm_hut,
        "poi-shelter" to R.drawable.map_poi_shelter,
        "poi-spring" to R.drawable.map_poi_spring,
        "poi-drinking_water" to R.drawable.map_poi_drinking_water,
        "poi-lift_station" to R.drawable.map_poi_lift_station,
        "poi-camp_site" to R.drawable.map_poi_camp_site,
        "poi-parking" to R.drawable.map_poi_parking,
        "peak-peak" to R.drawable.map_peak,
        "peak-saddle" to R.drawable.map_saddle,
        "lift-goods" to R.drawable.map_lift_goods,
        "lift-gondola" to R.drawable.map_lift_gondola,
        "lift-chair" to R.drawable.map_lift_chair,
        "lift-drag" to R.drawable.map_lift_drag,
        "cliff-tick" to R.drawable.map_cliff_tick,
        "poi-train_station" to R.drawable.map_poi_train_station,
        "poi-bus_stop" to R.drawable.map_poi_bus_stop,
        "peak-cross" to R.drawable.map_peak_cross,
        "poi-chapel" to R.drawable.map_poi_chapel,
        "poi-shrine" to R.drawable.map_poi_shrine,
        "poi-ruins" to R.drawable.map_poi_ruins,
        "poi-cave" to R.drawable.map_poi_cave,
        "poi-waterfall" to R.drawable.map_poi_waterfall,
        "poi-ford" to R.drawable.map_poi_ford,
    )

    fun addTo(builder: Style.Builder, context: Context): Style.Builder {
        for ((name, resource) in PATTERNS) {
            builder.withImage(name, load(context, resource).toBitmap())
        }
        for ((name, resource, color) in TINTED_ICONS) {
            builder.withImage(name, load(context, resource, color).toBitmap())
        }
        for ((name, resource) in ICONS) {
            builder.withImage(name, load(context, resource).toBitmap())
        }
        return builder
    }

    private fun load(context: Context, @DrawableRes resource: Int, @ColorInt tint: Int? = null) =
        requireNotNull(ContextCompat.getDrawable(context, resource)) { "Immagine $resource non trovata" }
            .mutate()
            .also { drawable -> tint?.let { drawable.setTint(it) } }
}
