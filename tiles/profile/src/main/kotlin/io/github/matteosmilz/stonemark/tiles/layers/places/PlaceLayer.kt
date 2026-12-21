package io.github.matteosmilz.stonemark.tiles.layers.places

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import com.onthegomap.planetiler.util.ZoomFunction
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.NameSink
import io.github.matteosmilz.stonemark.tiles.utils.PointDeduplication
import io.github.matteosmilz.stonemark.tiles.utils.SearchName

class PlaceLayer(private val names: NameSink = NameSink.NONE) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        val place = PLACES[source.getString("place") ?: return] ?: return
        val placeName = source.getString("name") ?: return
        val feature = when {
            source.isPoint -> features.point(NAME)
            source.canBePolygon() -> features.pointOnSurface(NAME)
            else -> return
        }
        val population = parsePopulation(source.getString("population"))
        val sortKey = sortKey(place, population)
        feature
            .setMinZoom(place.minZoom)
            .setSortKey(sortKey)
            .setPointLabelGridSizeAndLimit(GRID_MAX_ZOOM, GRID_SIZE, GRID_LIMIT)
            .setBufferPixelOverrides(ZoomFunction.maxZoom(GRID_MAX_ZOOM, GRID_SIZE))
            .setAttr("class", place.placeClass)
            .setAttr("name", placeName)
            .setAttr("population", population)
        SearchName.of(
            source,
            NAME,
            place.placeClass,
            placeName,
            population = population?.toLong(),
            importance = -sortKey,
        )?.let(names::record)
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        PointDeduplication.dropDuplicates(items, zoom, DUPLICATE_DISTANCE_METERS) { it.tags()["name"] }

    private data class Place(val placeClass: String, val minZoom: Int, val rank: Int)

    companion object {
        const val NAME = "place"

        private const val DUPLICATE_DISTANCE_METERS = 500.0

        private const val GRID_MAX_ZOOM = 12
        private const val GRID_SIZE = 64.0
        private const val GRID_LIMIT = 4

        private val PLACES = listOf(
            Place("city", 6, 0),
            Place("town", 8, 1),
            Place("village", 10, 2),
            Place("hamlet", 12, 3),
            Place("locality", 13, 4),
            Place("isolated_dwelling", 14, 5),
        ).associateBy { it.placeClass }

        private fun sortKey(place: Place, population: Int?): Int {
            val thousands = ((population ?: 0) / 1_000).coerceIn(0, 999)
            return place.rank * 1_000 - thousands
        }

        internal fun parsePopulation(value: String?): Int? = value?.filter { it.isDigit() }?.toIntOrNull()
    }
}
