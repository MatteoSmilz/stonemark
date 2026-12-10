package io.github.matteosmilz.stonemark.tiles.layers.places

import com.onthegomap.planetiler.FeatureCollector
import com.onthegomap.planetiler.VectorTile
import com.onthegomap.planetiler.reader.SourceFeature
import com.onthegomap.planetiler.util.ZoomFunction
import io.github.matteosmilz.stonemark.tiles.layers.Layer
import io.github.matteosmilz.stonemark.tiles.utils.NameSink
import io.github.matteosmilz.stonemark.tiles.utils.PointDeduplication
import io.github.matteosmilz.stonemark.tiles.utils.SearchName
import io.github.matteosmilz.stonemark.tiles.utils.Tags

class PoiLayer(
    private val settlements: Settlements,
    private val names: NameSink = NameSink.NONE,
) : Layer {

    override val name = NAME

    override fun process(source: SourceFeature, features: FeatureCollector) {
        val poi = classify(source) ?: return
        val feature = when {
            source.isPoint -> features.point(NAME)
            source.canBePolygon() -> features.pointOnSurface(NAME)
            poi == FORD && source.canBeLine() -> features.pointOnSurface(NAME)
            else -> return
        }
        val poiName = source.getString("name")
        val ele = Tags.meters(source.getString("ele"))
        feature
            .setMinZoom(poi.minZoom)
            .setSortKey(poi.rank)
            .setPointLabelGridSizeAndLimit(GRID_MAX_ZOOM, GRID_SIZE, GRID_LIMIT)
            .setBufferPixelOverrides(ZoomFunction.maxZoom(GRID_MAX_ZOOM, GRID_SIZE))
            .setAttr("class", poi.poiClass)
            .setAttr("name", poiName)
            .setAttr("ele", ele)
            .setAttr("operator", source.getString("operator"))
            .setAttr("phone", Tags.firstOf(source, "phone", "contact:phone", "contact:mobile"))
            .setAttr("website", Tags.firstOf(source, "website", "contact:website", "url"))
            .setAttr("capacity", Tags.digits(Tags.firstOf(source, "capacity", "beds")))
            .setAttr("opening_hours", source.getString("opening_hours"))
            .setAttr("drinkable", drinkable(source, poi))
            .setAttr("notable", if (poi == CAVE && isNotable(source)) true else null)
        if (poiName != null) {
            SearchName.of(source, NAME, poi.poiClass, poiName, ele = ele, importance = MAX_RANK - poi.rank)
                ?.let(names::record)
        }
    }

    override fun postProcess(zoom: Int, items: List<VectorTile.Feature>): List<VectorTile.Feature> =
        PointDeduplication.dropDuplicates(items, zoom, DUPLICATE_DISTANCE_METERS) { item ->
            item.tags()["name"]?.let { name -> item.tags()["class"] to name }
        }

    private fun classify(source: SourceFeature): Poi? {
        val words = HutNames.words(source.getString("name"))
        if (source.getString("amenity") in EATERY_AMENITIES && !source.hasTag("tourism", "alpine_hut")) {
            return eatery(source, words)
        }
        val byTags = classifyByTags(source) ?: return null
        if (byTags == PARKING) return parking(source, hasName = words.isNotEmpty())
        if (byTags in OUTSIDE_VILLAGES_ONLY && isInSettlement(source)) return null
        if (byTags == WILDERNESS_HUT || byTags == SHELTER) {
            return shelterByName(words) ?: byTags
        }
        return byTags
    }

    private fun classifyByTags(source: SourceFeature): Poi? = when {
        source.hasTag("tourism", "alpine_hut") -> ALPINE_HUT
        source.hasTag("tourism", "wilderness_hut") -> WILDERNESS_HUT
        source.hasTag("amenity", "shelter") && source.getString("shelter_type") !in NOT_HIKING_SHELTERS -> SHELTER
        source.hasTag("ford", "yes") -> FORD
        source.hasTag("natural", "spring") -> SPRING
        source.hasTag("amenity", "drinking_water") -> DRINKING_WATER
        source.hasTag("tourism", "viewpoint") -> VIEWPOINT
        source.hasTag("aerialway", "station") -> LIFT_STATION
        source.hasTag("tourism", "camp_site") -> CAMP_SITE
        source.hasTag("railway", "station", "halt") && !source.hasTag("station", "subway") -> TRAIN_STATION
        source.hasTag("highway", "bus_stop") -> BUS_STOP
        source.hasTag("amenity", "place_of_worship") -> CHAPEL
        source.hasTag("historic", "wayside_shrine", "wayside_cross") -> SHRINE
        source.hasTag("historic", "ruins", "fort") || source.hasTag("military", "bunker") -> RUINS
        source.hasTag("natural", "cave_entrance") -> CAVE
        source.hasTag("waterway", "waterfall") -> WATERFALL
        source.hasTag("amenity", "parking") -> PARKING
        source.hasTag("tourism", "information") && source.hasTag("information", "guidepost") -> GUIDEPOST
        else -> null
    }

    private fun eatery(source: SourceFeature, words: List<String>): Poi? = when {
        words.isEmpty() -> null
        HutNames.isHutEatery(words) -> null
        HutNames.isNamedMountainHut(words) -> ALPINE_HUT
        HutNames.isFarmHut(words) || HutNames.isGenericHutte(words) -> FARM_HUT
        isInSettlement(source) -> null
        else -> FARM_HUT
    }

    private fun parking(source: SourceFeature, hasName: Boolean): Poi? = when {
        source.getString("access") in PRIVATE_ACCESS -> null
        isInSettlement(source) -> if (hasName) PARKING else null
        hasName -> PARKING_NAMED
        else -> PARKING
    }

    private fun shelterByName(words: List<String>): Poi? = when {
        HutNames.isBivouac(words) -> WILDERNESS_HUT
        HutNames.isFarmHut(words) -> FARM_HUT
        else -> null
    }

    private fun isInSettlement(source: SourceFeature): Boolean {
        val location = source.latLonGeometry().centroid
        return settlements.contains(location.x, location.y)
    }

    private fun drinkable(source: SourceFeature, poi: Poi): Boolean? {
        val tagged = Tags.yesNo(source.getString("drinking_water"))
        return tagged ?: if (poi == DRINKING_WATER) true else null
    }

    private fun isNotable(source: SourceFeature): Boolean =
        source.hasTag("wikipedia") || source.hasTag("wikidata") || source.hasTag("tourism", "attraction")

    private data class Poi(val poiClass: String, val minZoom: Int, val rank: Int)

    companion object {
        const val NAME = "poi"

        private val ALPINE_HUT = Poi("alpine_hut", 11, 0)
        private val WILDERNESS_HUT = Poi("wilderness_hut", 12, 1)
        private val SHELTER = Poi("shelter", 13, 2)
        private val FARM_HUT = Poi("farm_hut", 12, 3)
        private val SPRING = Poi("spring", 13, 4)
        private val DRINKING_WATER = Poi("drinking_water", 14, 5)
        private val FORD = Poi("ford", 14, 5)
        private val TRAIN_STATION = Poi("train_station", 11, 6)
        private val CHAPEL = Poi("chapel", 13, 7)
        private val WATERFALL = Poi("waterfall", 13, 8)
        private val VIEWPOINT = Poi("viewpoint", 13, 9)
        private val LIFT_STATION = Poi("lift_station", 13, 10)
        private val CAVE = Poi("cave", 14, 11)
        private val RUINS = Poi("ruins", 14, 12)
        private val SHRINE = Poi("shrine", 14, 13)
        private val CAMP_SITE = Poi("camp_site", 13, 14)
        private val PARKING_NAMED = Poi("parking", 13, 15)
        private val PARKING = Poi("parking", 14, 15)
        private val BUS_STOP = Poi("bus_stop", 14, 16)
        private val GUIDEPOST = Poi("guidepost", 14, 17)

        private const val MAX_RANK = 20

        private val OUTSIDE_VILLAGES_ONLY = setOf(CHAPEL, RUINS)
        private val EATERY_AMENITIES = setOf("restaurant", "cafe", "bar")
        private val PRIVATE_ACCESS = setOf("private", "customers", "no")

        private const val DUPLICATE_DISTANCE_METERS = 150.0

        private const val GRID_MAX_ZOOM = 13
        private const val GRID_SIZE = 64.0
        private const val GRID_LIMIT = 4

        private val NOT_HIKING_SHELTERS = setOf(
            "public_transport",
            "picnic_shelter",
            "field_shelter",
            "sun_shelter",
            "gazebo",
            "changing_rooms",
        )
    }
}
