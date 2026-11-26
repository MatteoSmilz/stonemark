package io.github.matteosmilz.stonemark.tiles.utils

import com.onthegomap.planetiler.geo.GeometryException
import com.onthegomap.planetiler.reader.SourceFeature
import com.onthegomap.planetiler.reader.osm.OsmElement
import com.onthegomap.planetiler.reader.osm.OsmSourceFeature

data class SearchName(
    val osmType: Char,
    val osmId: Long,
    val layer: String,
    val featureClass: String,
    val name: String,
    val otherNames: List<String>,
    val lon: Double,
    val lat: Double,
    val ele: Int? = null,
    val population: Long? = null,
    val importance: Int = 0,
) {
    companion object {
        private val OTHER_NAME_TAGS = listOf("name:it", "name:de", "name:fr", "name:en", "alt_name", "official_name")

        fun of(
            source: SourceFeature,
            layer: String,
            featureClass: String,
            name: String,
            ele: Int? = null,
            population: Long? = null,
            importance: Int = 0,
        ): SearchName? {
            val point = try {
                source.latLonGeometry().interiorPoint
            } catch (_: GeometryException) {
                return null
            }
            if (point.isEmpty) return null
            val otherNames = OTHER_NAME_TAGS
                .flatMap { tag -> source.getString(tag)?.split(';').orEmpty() }
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != name }
                .distinct()
            return SearchName(
                osmType = osmType(source),
                osmId = source.id(),
                layer = layer,
                featureClass = featureClass,
                name = name,
                otherNames = otherNames,
                lon = point.x,
                lat = point.y,
                ele = ele,
                population = population,
                importance = importance,
            )
        }

        private fun osmType(source: SourceFeature): Char = when ((source as? OsmSourceFeature<*>)?.originalElement()) {
            is OsmElement.Node -> 'n'
            is OsmElement.Way -> 'w'
            is OsmElement.Relation -> 'r'
            else -> '?'
        }
    }
}
