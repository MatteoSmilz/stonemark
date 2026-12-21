package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.Profile
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import com.onthegomap.planetiler.reader.osm.OsmElement
import com.onthegomap.planetiler.reader.osm.OsmRelationInfo
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.layers.boundaries.Boundaries
import io.github.matteosmilz.stonemark.tiles.layers.boundaries.BoundaryLayer
import io.github.matteosmilz.stonemark.tiles.layers.boundaries.ParkLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.LandcoverLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.NaturalLabelLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.PeakLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.ReliefLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.WaterLayer
import io.github.matteosmilz.stonemark.tiles.layers.nature.WaterwayLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.BuildingLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.PlaceLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.PoiLayer
import io.github.matteosmilz.stonemark.tiles.layers.places.Settlements
import io.github.matteosmilz.stonemark.tiles.layers.trails.HardTerrain
import io.github.matteosmilz.stonemark.tiles.layers.trails.HikingRoutes
import io.github.matteosmilz.stonemark.tiles.layers.trails.TrailLayer
import io.github.matteosmilz.stonemark.tiles.layers.transport.AerialwayLayer
import io.github.matteosmilz.stonemark.tiles.layers.transport.RailwayLayer
import io.github.matteosmilz.stonemark.tiles.layers.transport.RoadLayer
import io.github.matteosmilz.stonemark.tiles.utils.NameSink

class StonemarkProfile(
    private val settlements: Settlements = Settlements(),
    private val hardTerrain: HardTerrain = HardTerrain(),
    private val names: NameSink = NameSink.NONE,
) : Profile {

    private val layers: List<Layer> = listOf(
        LandcoverLayer(),
        ParkLayer(names),
        BoundaryLayer(),
        WaterLayer(),
        WaterwayLayer(names),
        ReliefLayer(names),
        BuildingLayer(settlements),
        RoadLayer(),
        RailwayLayer(),
        AerialwayLayer(),
        PlaceLayer(names),
        PeakLayer(names),
        NaturalLabelLayer(names),
        PoiLayer(settlements, names),
        TrailLayer(hardTerrain),
    )

    private val layersByName: Map<String, Layer> = layers.associateBy { it.name }

    override fun preprocessOsmNode(node: OsmElement.Node) {
        settlements.add(node.getString("place"), node.lon(), node.lat())
    }

    override fun preprocessOsmRelation(relation: OsmElement.Relation): List<OsmRelationInfo>? {
        val infos = listOfNotNull(HikingRoutes.fromRelation(relation), Boundaries.fromRelation(relation))
        return infos.ifEmpty { null }
    }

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
