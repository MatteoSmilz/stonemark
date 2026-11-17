package io.github.matteosmilz.stonemark.map

import android.content.Context
import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import io.github.matteosmilz.stonemark.R
import org.maplibre.android.maps.Style

object MapImages {
    private val TRAIL_NUMBERED = Color.parseColor("#C0392B")
    private val TRAIL_UNNUMBERED = Color.parseColor("#3E4743")

    private val PATTERNS = mapOf(
        "rock" to R.drawable.pattern_rock,
        "scree" to R.drawable.pattern_scree,
    )

    private val TINTED_ICONS = listOf(
        Triple("ferrata-cross-numbered", R.drawable.map_ferrata_cross, TRAIL_NUMBERED),
        Triple("ferrata-cross", R.drawable.map_ferrata_cross, TRAIL_UNNUMBERED),
    )

    fun addTo(builder: Style.Builder, context: Context): Style.Builder {
        for ((name, resource) in PATTERNS) {
            builder.withImage(name, load(context, resource).toBitmap())
        }
        for ((name, resource, color) in TINTED_ICONS) {
            builder.withImage(name, load(context, resource, color).toBitmap())
        }
        return builder
    }

    private fun load(context: Context, @DrawableRes resource: Int, @ColorInt tint: Int? = null) =
        requireNotNull(ContextCompat.getDrawable(context, resource)) { "Immagine $resource non trovata" }
            .mutate()
            .also { drawable -> tint?.let { drawable.setTint(it) } }
}
