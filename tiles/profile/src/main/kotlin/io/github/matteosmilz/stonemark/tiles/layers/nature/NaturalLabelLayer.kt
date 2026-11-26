package io.github.matteosmilz.stonemark.tiles.layers.nature

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.geo.GeometryException
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.NameSink
import io.github.matteosmilz.stonemark.tiles.utils.PointDeduplication
import io.github.matteosmilz.stonemark.tiles.utils.SearchName
import kotlin.math.ceil
import kotlin.math.log2
import kotlin.math.sqrt

class NaturalLabelLayer(private val names: NameSink = NameSink.NONE) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        val name = source.getString("name") ?: return
        val label = classify(source) ?: return
        val feature = when {
            source.isPoint -> features.point(NAME)
            source.canBePolygon() -> features.pointOnSurface(NAME)
            else -> return
        }
        feature
            .setMinZoom(if (label.bySize && !source.isPoint) zoomForArea(source, label.minZoom) else label.minZoom)
            .setSortKey(label.rank)
            .setAttr("class", label.labelClass)
            .setAttr("name", name)
        SearchName.of(source, NAME, label.labelClass, name, importance = MAX_RANK - label.rank)
            ?.let(names::record)
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        PointDeduplication.dropDuplicates(items, zoom, DUPLICATE_DISTANCE_METERS) { item ->
            item.tags()["name"]?.let { name -> item.tags()["class"] to name }
        }

    private fun classify(source: SourceFeature): Label? = when {
        source.hasTag("place", "sea", "ocean") -> SEA
        source.hasTag("natural", "bay") -> BAY
        source.hasTag("natural", "mountain_range") -> MOUNTAIN_RANGE
        source.hasTag("natural", "glacier") -> GLACIER
        isLake(source) -> LAKE
        source.hasTag("natural", "valley") && !source.canBeLine() -> VALLEY
        else -> null
    }

    private fun isLake(source: SourceFeature): Boolean =
        (source.hasTag("natural", "water") && !source.hasTag("water", "river")) ||
            source.hasTag("landuse", "reservoir")

    private fun zoomForArea(source: SourceFeature, minZoom: Int): Int = try {
        val area = source.area()
        if (area <= 0.0) {
            MAX_ZOOM
        } else {
            ceil(log2(sqrt(LABEL_AREA_PIXELS / area) / TILE_PIXELS)).toInt().coerceIn(minZoom, MAX_ZOOM)
        }
    } catch (error: GeometryException) {
        MAX_ZOOM
    }

    private data class Label(val labelClass: String, val minZoom: Int, val bySize: Boolean, val rank: Int)

    companion object {
        const val NAME = "natural_label"
        private const val MAX_ZOOM = 14

        private const val LABEL_AREA_PIXELS = 3000.0
        private const val TILE_PIXELS = 256.0

        private const val DUPLICATE_DISTANCE_METERS = 500.0

        private const val MAX_RANK = 5

        private val SEA = Label("sea", 5, bySize = false, rank = 0)
        private val MOUNTAIN_RANGE = Label("mountain_range", 9, bySize = false, rank = 1)
        private val LAKE = Label("lake", 8, bySize = true, rank = 2)
        private val GLACIER = Label("glacier", 11, bySize = true, rank = 3)
        private val BAY = Label("bay", 10, bySize = false, rank = 4)
        private val VALLEY = Label("valley", 12, bySize = false, rank = 5)
    }
}
