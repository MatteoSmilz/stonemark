package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.TestUtils
import com.onthegomap.planetiler.reader.SimpleFeature
import org.locationtech.jts.geom.Geometry

object TestFeatures {
    private val profile = StonemarkProfile()

    fun area(layer: String, tags: Map<String, Any>): List<FeatureCollector.Feature> =
        process(TestUtils.rectangle(0.0, 0.1), tags, layer)

    fun line(layer: String, tags: Map<String, Any>): List<FeatureCollector.Feature> =
        process(TestUtils.newLineString(0.0, 0.0, 0.1, 0.1), tags, layer)

    fun point(layer: String, tags: Map<String, Any>): List<FeatureCollector.Feature> =
        process(TestUtils.newPoint(0.05, 0.05), tags, layer)

    private fun process(geometry: Geometry, tags: Map<String, Any>, layer: String) =
        TestUtils.processSourceFeature(SimpleFeature.create(geometry, tags), profile)
            .filter { it.layer == layer }
}
