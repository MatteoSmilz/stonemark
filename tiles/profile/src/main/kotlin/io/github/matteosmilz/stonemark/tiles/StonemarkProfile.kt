package io.github.matteosmilz.stonemark.tiles

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.Profile
import com.onthegomap.planetiler.reader.SourceFeature
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.layers.WaterLayer
import io.github.matteosmilz.stonemark.tiles.layers.WaterwayLayer

class StonemarkProfile : Profile {

    private val layers: List<Layer> = listOf(
        WaterLayer(),
        WaterwayLayer(),
    )

    override fun processFeature(source: SourceFeature, features: FeatureCollector) {
        layers.forEach { it.process(source, features) }
    }

    override fun name(): String = "Stonemark"

    override fun description(): String = "Mappa escursionistica di Stonemark"

    override fun attribution(): String =
        """<a href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>"""
}
