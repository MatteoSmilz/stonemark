package io.github.matteosmilz.stonemark.map.details

import org.maplibre.android.geometry.LatLng
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point
import uniffi.stonemark_ffi.SearchHit

data class OsmRef(val type: String, val id: Long) {
    val url: String get() = "https://www.openstreetmap.org/$type/$id"

    val tileId: Long
        get() = id * 10 + when (type) {
            "node" -> 1
            "way" -> 2
            else -> 3
        }

    companion object {
        fun fromTileId(value: String?): OsmRef? {
            val number = value?.toLongOrNull() ?: return null
            val type = when (number % 10) {
                1L -> "node"
                2L -> "way"
                3L -> "relation"
                else -> return null
            }
            return OsmRef(type, number / 10)
        }

        fun fromSearch(value: String): OsmRef? {
            val type = when (value.firstOrNull()) {
                'n' -> "node"
                'w' -> "way"
                'r' -> "relation"
                else -> return null
            }
            val id = value.dropWhile { it.isLetter() }.toLongOrNull() ?: return null
            return OsmRef(type, id)
        }
    }
}

data class Place(
    val position: LatLng,
    val name: String? = null,
    val featureClass: String? = null,
    val layer: String? = null,
    val ele: Int? = null,
    val operator: String? = null,
    val phone: String? = null,
    val website: String? = null,
    val capacity: Int? = null,
    val openingHours: String? = null,
    val drinkable: Boolean? = null,
    val osm: OsmRef? = null,
    val incomplete: Boolean = false,
) {
    val isPoint: Boolean get() = featureClass == null

    companion object {
        fun point(position: LatLng) = Place(position)

        fun from(hit: SearchHit) = Place(
            position = LatLng(hit.lat, hit.lon),
            name = hit.name,
            featureClass = hit.featureClass,
            layer = hit.layer,
            ele = hit.ele?.toInt(),
            osm = OsmRef.fromSearch(hit.osm),
            incomplete = true,
        )

        fun from(feature: Feature): Place? {
            val point = feature.geometry() as? Point ?: return null
            val featureClass = feature.text("class")
            return Place(
                position = LatLng(point.latitude(), point.longitude()),
                name = feature.text("name"),
                featureClass = featureClass,
                layer = layerOf(featureClass),
                ele = feature.integer("ele"),
                operator = feature.text("operator"),
                phone = feature.text("phone")?.split(';')?.first()?.trim(),
                website = feature.text("website")?.let(::withScheme),
                capacity = feature.integer("capacity"),
                openingHours = feature.text("opening_hours"),
                drinkable = if (feature.hasNonNullValueForProperty(
                        "drinkable",
                    )
                ) {
                    feature.getBooleanProperty("drinkable")
                } else {
                    null
                },
                osm = OsmRef.fromTileId(feature.id()),
            )
        }

        private fun layerOf(featureClass: String?): String = when (featureClass) {
            "peak", "saddle" -> "peak"
            "city", "town", "village", "hamlet", "locality", "isolated_dwelling" -> "place"
            "national_park", "regional_park" -> "park"
            "lake", "glacier", "valley", "sea", "bay", "mountain_range" -> "natural_label"
            else -> "poi"
        }

        private fun withScheme(url: String) = if (url.startsWith("http://") ||
            url.startsWith("https://")
        ) {
            url
        } else {
            "https://$url"
        }

        private fun Feature.text(key: String): String? =
            if (hasNonNullValueForProperty(key)) getStringProperty(key)?.takeIf { it.isNotBlank() } else null

        private fun Feature.integer(key: String): Int? {
            if (!hasNonNullValueForProperty(key)) return null
            return runCatching { getNumberProperty(key).toInt() }.getOrNull() ?: getStringProperty(key)?.toIntOrNull()
        }
    }
}
