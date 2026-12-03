package io.github.matteosmilz.stonemark.map.engine

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.Style

object MapStyle {
    private const val STYLE_DIR = "styles/stonemark"
    private const val LAYERS_DIR = "$STYLE_DIR/layers"
    private const val ONLINE_STYLE_FILE = "style-online.json"

    fun base(context: Context, sources: MapSources): Style.Builder =
        MapImages.addTo(Style.Builder().fromJson(json(context, sources)), context)

    fun inFile(context: Context, sources: MapSources): Pair<String, Style.Builder> {
        val file = File(context.filesDir, ONLINE_STYLE_FILE)
        file.writeText(json(context, sources))
        val uri = "file://${file.absolutePath}"
        return uri to MapImages.addTo(Style.Builder().fromUri(uri), context)
    }

    private fun json(context: Context, sources: MapSources): String {
        val style = JSONObject(withSources(readAsset(context, "$STYLE_DIR/style.json"), sources))
        style.put("layers", collectLayers(context))
        return style.toString()
    }

    private fun withSources(json: String, sources: MapSources): String = json
        .replace("{OSM_URI}", sources.osm)
        .replace("{HILLSHADE_URI}", sources.hillshade)
        .replace("{CONTOURS_URI}", sources.contours)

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
