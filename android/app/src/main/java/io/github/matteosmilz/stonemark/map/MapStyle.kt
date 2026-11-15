package io.github.matteosmilz.stonemark.map

import android.content.Context
import java.io.File
import org.maplibre.android.maps.Style

object MapStyle {
    private const val BASE_STYLE_ASSET = "styles/base.json"

    fun base(context: Context, files: MapAreaFiles): Style.Builder {
        val json = context.assets.open(BASE_STYLE_ASSET)
            .bufferedReader()
            .use { it.readText() }
            .replace("{BASE_URI}", pmtilesUri(files.base))
            .replace("{TRAILS_URI}", pmtilesUri(files.trails))
            .replace("{HILLSHADE_URI}", pmtilesUri(files.hillshade))
            .replace("{CONTOURS_URI}", pmtilesUri(files.contours))
        return Style.Builder().fromJson(json)
    }

    private fun pmtilesUri(file: File): String = "pmtiles://file://${file.absolutePath}"
}
