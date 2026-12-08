package io.github.matteosmilz.stonemark.offline.screen

import android.graphics.RectF
import org.maplibre.android.maps.MapLibreMap as MapController

object PlaceNames {
    private val PLACE_RANK = listOf("city", "town", "village", "hamlet", "locality")
    private val NATURAL_RANK = listOf("lake", "valley")

    fun propose(map: MapController, frame: RectF): String? {
        val candidates = map.queryRenderedFeatures(frame).mapNotNull { feature ->
            val name = feature.getStringPropertyOrNull("name") ?: return@mapNotNull null
            val kind = feature.getStringPropertyOrNull("class") ?: feature.getStringPropertyOrNull("kind")
            val elevation = feature.getNumberPropertyOrNull("ele")?.toDouble()
            Candidate(name, rank(kind, elevation), elevation ?: 0.0)
        }
        return candidates
            .filter { it.rank < Int.MAX_VALUE }
            .sortedWith(compareBy<Candidate> { it.rank }.thenByDescending { it.elevation })
            .firstOrNull()
            ?.name
    }

    private fun rank(kind: String?, elevation: Double?): Int {
        PLACE_RANK.indexOf(kind).takeIf { it >= 0 }?.let { return it }
        if (kind == "peak" || elevation != null) return PLACE_RANK.size
        NATURAL_RANK.indexOf(kind).takeIf { it >= 0 }?.let { return PLACE_RANK.size + 1 + it }
        return Int.MAX_VALUE
    }

    private data class Candidate(val name: String, val rank: Int, val elevation: Double)

    private fun org.maplibre.geojson.Feature.getStringPropertyOrNull(key: String) =
        if (hasNonNullValueForProperty(key)) getStringProperty(key) else null

    private fun org.maplibre.geojson.Feature.getNumberPropertyOrNull(key: String) =
        if (hasNonNullValueForProperty(key)) getNumberProperty(key) else null
}
