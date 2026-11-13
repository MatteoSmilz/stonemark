package io.github.matteosmilz.stonemark.map

import android.content.Context
import java.io.File
import org.maplibre.android.maps.Style

object MapStyle {
    private const val BASE_STYLE_ASSET = "styles/base.json"
    private const val SOURCE_PLACEHOLDER = "{PMTILES_URI}"

    fun base(context: Context, pmtiles: File): Style.Builder {
        val json = context.assets.open(BASE_STYLE_ASSET)
            .bufferedReader()
            .use { it.readText() }
            .replace(SOURCE_PLACEHOLDER, "pmtiles://file://${pmtiles.absolutePath}")
        return Style.Builder().fromJson(json)
    }
}
