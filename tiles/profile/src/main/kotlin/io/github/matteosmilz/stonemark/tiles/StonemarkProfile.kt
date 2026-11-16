package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.Profile
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import com.onthegomap.planetiler.reader.osm.OsmElement
import com.onthegomap.planetiler.reader.osm.OsmRelationInfo
import io.github.matteosmilz.stonemark.tiles.layers.AerialwayLayer
import io.github.matteosmilz.stonemark.tiles.layers.HikingRoutes
import io.github.matteosmilz.stonemark.tiles.layers.LandcoverLayer
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.layers.PeakLayer
import io.github.matteosmilz.stonemark.tiles.layers.PlaceLayer
import io.github.matteosmilz.stonemark.tiles.layers.PoiLayer
import io.github.matteosmilz.stonemark.tiles.layers.RoadLayer
import io.github.matteosmilz.stonemark.tiles.layers.TrailLayer
import io.github.matteosmilz.stonemark.tiles.layers.WaterLayer
import io.github.matteosmilz.stonemark.tiles.layers.WaterwayLayer

class StonemarkProfile : Profile {

    private val layers: List<Layer> = listOf(
        LandcoverLayer(),
        WaterLayer(),
        WaterwayLayer(),
        RoadLayer(),
        AerialwayLayer(),
        PlaceLayer(),
        PeakLayer(),
        PoiLayer(),
        TrailLayer(),
    )

    private val layersByName: Map<String, Layer> = layers.associateBy { it.name }

    override fun preprocessOsmRelation(relation: OsmElement.Relation): List<OsmRelationInfo>? =
        HikingRoutes.fromRelation(relation)?.let { listOf(it) }

    override fun processFeature(source: SourceFeature, features: FeatureCollector) {
        layers.forEach { it.process(source, features) }
    }

    override fun postProcessLayerFeatures(
        layer: String,
        zoom: Int,
        items: List<VectorTile.Feature>,
    ): List<VectorTile.Feature> = layersByName[layer]?.postProcess(zoom, items) ?: items

    override fun name(): String = "Stonemark"

    override fun description(): String = "Mappa escursionistica di Stonemark"

    override fun attribution(): String =
        """<a href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>"""
}
