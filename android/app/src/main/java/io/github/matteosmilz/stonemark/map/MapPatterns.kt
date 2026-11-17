package io.github.matteosmilz.stonemark.map

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import io.github.matteosmilz.stonemark.R
import org.maplibre.android.maps.Style

object MapPatterns {
    private val PATTERNS = mapOf(
        "rock" to R.drawable.pattern_rock,
        "scree" to R.drawable.pattern_scree,
    )

    fun addTo(builder: Style.Builder, context: Context): Style.Builder {
        for ((name, resource) in PATTERNS) {
            val drawable = requireNotNull(ContextCompat.getDrawable(context, resource)) {
                "Motivo $name non trovato"
            }
            builder.withImage(name, drawable.toBitmap())
        }
        return builder
    }
}
