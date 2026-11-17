package io.github.matteosmilz.stonemark.map

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.Style

object MapStyle {
    private const val STYLE_DIR = "styles/stonemark"
    private const val LAYERS_DIR = "$STYLE_DIR/layers"

    fun base(context: Context, files: MapAreaFiles): Style.Builder {
        val style = JSONObject(withSources(readAsset(context, "$STYLE_DIR/style.json"), files))
        style.put("layers", collectLayers(context))
        return MapPatterns.addTo(Style.Builder().fromJson(style.toString()), context)
    }

    private fun withSources(json: String, files: MapAreaFiles): String = json
        .replace("{OSM_URI}", pmtilesUri(files.osm))
        .replace("{HILLSHADE_URI}", pmtilesUri(files.hillshade))
        .replace("{CONTOURS_URI}", pmtilesUri(files.contours))

    private fun collectLayers(context: Context): JSONArray {
        val layers = JSONArray()
        val fileNames = context.assets.list(LAYERS_DIR).orEmpty().sorted()
        for (fileName in fileNames) {
            val fileLayers = JSONArray(readAsset(context, "$LAYERS_DIR/$fileName"))
            for (i in 0 until fileLayers.length()) {
                layers.put(fileLayers.getJSONObject(i))
            }
        }
        return layers
    }

    private fun readAsset(context: Context, path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }

    private fun pmtilesUri(file: File): String = "pmtiles://file://${file.absolutePath}"
}
