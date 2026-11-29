package io.github.matteosmilz.stonemark.map.layers

import android.content.Context
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.HillshadeLayer
import org.maplibre.android.style.layers.Layer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.maps.MapLibreMap as MapController

data class MapLayers(val hidden: Set<MapElement> = emptySet()) {

    fun isVisible(element: MapElement) = element !in hidden

    fun with(element: MapElement, visible: Boolean) =
        MapLayers(if (visible) hidden - element else hidden + element)

    val isComplete get() = hidden.isEmpty()

    fun applyTo(map: MapController) {
        map.getStyle { style ->
            for (layer in style.layers) {
                val (source, sourceLayer) = sourceOf(layer) ?: continue
                val element = MapElement.of(layer.id, source, sourceLayer) ?: continue
                val visibility = if (isVisible(element)) Property.VISIBLE else Property.NONE
                layer.setProperties(PropertyFactory.visibility(visibility))
            }
        }
    }

    companion object {
        private const val PREFERENCES = "map_layers"
        private const val HIDDEN = "hidden"

        fun load(context: Context): MapLayers {
            val names = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getStringSet(HIDDEN, emptySet())
                .orEmpty()
            return MapLayers(MapElement.entries.filter { it.name in names }.toSet())
        }

        fun save(context: Context, layers: MapLayers) {
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
                .putStringSet(HIDDEN, layers.hidden.map { it.name }.toSet())
                .apply()
        }

        private fun sourceOf(layer: Layer): Pair<String?, String?>? = when (layer) {
            is LineLayer -> layer.sourceId to layer.sourceLayer
            is FillLayer -> layer.sourceId to layer.sourceLayer
            is SymbolLayer -> layer.sourceId to layer.sourceLayer
            is CircleLayer -> layer.sourceId to layer.sourceLayer
            is RasterLayer -> layer.sourceId to null
            is HillshadeLayer -> layer.sourceId to null
            else -> null
        }
    }
}
