package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.Profile
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import com.onthegomap.planetiler.reader.osm.OsmElement
import com.onthegomap.planetiler.reader.osm.OsmRelationInfo
import io.github.matteosmilz.stonemark.tiles.layers.transport.AerialwayLayer
import io.github.matteosmilz.stonemark.tiles.layers.trails.HikingRoutes
import io.github.matteosmilz.stonemark.tiles.layers.nature.LandcoverLayer
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.layers.nature.NaturalLabelLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.PeakLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.ReliefLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.PlaceLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.PoiLayer
import io.github.matteosmilz.stonemark.tiles.layers.transport.RoadLayer
import io.github.matteosmilz.stonemark.tiles.layers.trails.TrailLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.WaterLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.WaterwayLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.BuildingLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.Settlements
import io.github.matteosmilz.stonemark.tiles.layers.trails.HardTerrain
import io.github.matteosmilz.stonemark.tiles.layers.transport.RailwayLayer

class StonemarkProfile(
    private val settlements: Settlements = Settlements(),
    private val hardTerrain: HardTerrain = HardTerrain(),
) : Profile {

    private val layers: List<Layer> = listOf(
        LandcoverLayer(),
        WaterLayer(),
        WaterwayLayer(),
        ReliefLayer(),
        BuildingLayer(),
        RoadLayer(),
        RailwayLayer(),
        AerialwayLayer(),
        PlaceLayer(),
        PeakLayer(),
        NaturalLabelLayer(),
        PoiLayer(settlements),
        TrailLayer(hardTerrain),
    )

    private val layersByName: Map<String, Layer> = layers.associateBy { it.name }

    override fun preprocessOsmNode(node: OsmElement.Node) {
        settlements.add(node.getString("place"), node.lon(), node.lat())
    }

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
