package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.TestUtils
import com.onthegomap.planetiler.reader.SimpleFeature
import com.onthegomap.planetiler.reader.osm.OsmReader
import com.onthegomap.planetiler.reader.osm.OsmRelationInfo
import org.locationtech.jts.geom.Geometry

object TestFeatures {
    private val profile = StonemarkProfile()

    fun area(layer: String, tags: Map<String, Any>): List<FeatureCollector.Feature> =
        process(TestUtils.rectangle(0.0, 0.1), tags, layer)

    fun line(layer: String, tags: Map<String, Any>): List<FeatureCollector.Feature> =
        process(TestUtils.newLineString(0.0, 0.0, 0.1, 0.1), tags, layer)

    fun point(layer: String, tags: Map<String, Any>): List<FeatureCollector.Feature> =
        process(TestUtils.newPoint(0.05, 0.05), tags, layer)

    fun lineInRelations(
        layer: String,
        tags: Map<String, Any>,
        relations: List<OsmRelationInfo>,
    ): List<FeatureCollector.Feature> {
        val members = relations.map { OsmReader.RelationMember("", it) }
        val feature = SimpleFeature.createFakeOsmFeature(
            TestUtils.newLineString(0.0, 0.0, 0.1, 0.1),
            tags,
            "osm",
            null,
            1,
            members,
        )
        return TestUtils.processSourceFeature(feature, profile).filter { it.layer == layer }
    }

    fun point(
        layer: String,
        tags: Map<String, Any>,
        profile: StonemarkProfile = this.profile,
    ): List<FeatureCollector.Feature> = process(TestUtils.newPoint(0.05, 0.05), tags, layer, profile)

    fun areaFromSource(layer: String, sourceName: String): List<FeatureCollector.Feature> {
        val feature = SimpleFeature.create(TestUtils.rectangle(0.0, 0.1), emptyMap(), sourceName, null, 1)
        return TestUtils.processSourceFeature(feature, profile).filter { it.layer == layer }
    }

    private fun process(
        geometry: Geometry,
        tags: Map<String, Any>,
        layer: String,
        profile: StonemarkProfile = this.profile,
    ) = TestUtils.processSourceFeature(SimpleFeature.create(geometry, tags), profile)
        .filter { it.layer == layer }
}
