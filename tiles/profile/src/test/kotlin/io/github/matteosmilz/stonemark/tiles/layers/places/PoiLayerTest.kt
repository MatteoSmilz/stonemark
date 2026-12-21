package io.github.matteosmilz.stonemark.tiles.layers.places

import io.github.matteosmilz.stonemark.tiles.StonemarkProfile
import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PoiLayerTest {

    private fun poi(tags: Map<String, Any>) = TestFeatures.point(PoiLayer.NAME, tags)

    private fun classOf(tags: Map<String, Any>) = poi(tags).single().getAttrsAtZoom(14)["class"]

    private val villageProfile = StonemarkProfile(Settlements().apply { add("village", 0.05, 0.05) })

    private fun poiInVillage(tags: Map<String, Any>) = TestFeatures.point(PoiLayer.NAME, tags, villageProfile)

    @Test
    fun `an alpine hut keeps its details`() {
        val features = poi(
            mapOf(
                "tourism" to "alpine_hut",
                "name" to "Rifugio Vittorio Emanuele II",
                "ele" to "2732",
                "operator" to "CAI Torino",
                "contact:phone" to "+39 0165 95920",
                "capacity" to "120",
            ),
        )
        val attrs = features[0].getAttrsAtZoom(14)
        assertEquals("alpine_hut", attrs["class"])
        assertEquals(2732, attrs["ele"])
        assertEquals("CAI Torino", attrs["operator"])
        assertEquals("+39 0165 95920", attrs["phone"])
        assertEquals(120, attrs["capacity"])
        assertEquals(11, features[0].minZoom)
    }

    @Test
    fun `a hut drawn as a building becomes a point`() {
        val features = TestFeatures.area(PoiLayer.NAME, mapOf("tourism" to "alpine_hut", "building" to "yes"))
        assertEquals("Point", features[0].geometry.geometryType)
    }

    @Test
    fun `a hut with a restaurant stays a hut`() {
        assertEquals("alpine_hut", classOf(mapOf("tourism" to "alpine_hut", "amenity" to "restaurant")))
    }

    @Test
    fun `a bus shelter is not a hiking shelter`() {
        assertTrue(poi(mapOf("amenity" to "shelter", "shelter_type" to "public_transport")).isEmpty())
    }

    @Test
    fun `a shelter without a telling name stays a shelter`() {
        assertEquals("shelter", classOf(mapOf("amenity" to "shelter", "name" to "Ricovero Comici")))
    }

    @Test
    fun `a bivouac mapped as a shelter is a wilderness hut`() {
        assertEquals(
            "wilderness_hut",
            classOf(
                mapOf(
                    "amenity" to "shelter",
                    "shelter_type" to "basic_hut",
                    "name" to "Bivacco Fanton",
                ),
            ),
        )
        assertEquals("wilderness_hut", classOf(mapOf("amenity" to "shelter", "name" to "Biv. Musatti")))
    }

    @Test
    fun `a casera mapped as a wilderness hut is a farm hut`() {
        assertEquals("farm_hut", classOf(mapOf("tourism" to "wilderness_hut", "name" to "Casera Razzo")))
    }

    @Test
    fun `a restaurant named rifugio is a mountain hut`() {
        assertEquals(
            "alpine_hut",
            classOf(
                mapOf(
                    "amenity" to "restaurant",
                    "name" to "Dürrensteinhütte - Rifugio Vallandro",
                ),
            ),
        )
    }

    @Test
    fun `a generic hutte is a farm hut`() {
        assertEquals("farm_hut", classOf(mapOf("amenity" to "cafe", "name" to "Rudi-Hütte")))
    }

    @Test
    fun `a farm hut is kept even inside a village`() {
        val features = poiInVillage(mapOf("amenity" to "restaurant", "name" to "Malga Misurina"))
        assertEquals("farm_hut", features.single().getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `an ordinary restaurant outside villages is a farm hut from zoom 12`() {
        val features = poi(mapOf("amenity" to "restaurant", "name" to "Pizzeria Europa"))
        assertEquals("farm_hut", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(12, features.single().minZoom)
    }

    @Test
    fun `an ordinary restaurant inside a village is not on the map`() {
        assertTrue(poiInVillage(mapOf("amenity" to "restaurant", "name" to "Pizzeria Europa")).isEmpty())
        assertTrue(poiInVillage(mapOf("amenity" to "bar")).isEmpty())
    }

    @Test
    fun `a holiday chalet is not on the map`() {
        assertTrue(poi(mapOf("tourism" to "chalet", "name" to "Chalet Matilde")).isEmpty())
    }

    @Test
    fun `a drinking fountain is drinkable unless stated otherwise`() {
        assertEquals(true, poi(mapOf("amenity" to "drinking_water"))[0].getAttrsAtZoom(14)["drinkable"])
        val notDrinkable = poi(mapOf("amenity" to "drinking_water", "drinking_water" to "no"))
        assertEquals(false, notDrinkable[0].getAttrsAtZoom(14)["drinkable"])
    }

    @Test
    fun `a spring without information is not assumed drinkable`() {
        assertNull(poi(mapOf("natural" to "spring"))[0].getAttrsAtZoom(14)["drinkable"])
    }

    @Test
    fun `a guidepost needs both tags`() {
        assertEquals("guidepost", classOf(mapOf("tourism" to "information", "information" to "guidepost")))
        assertTrue(poi(mapOf("tourism" to "information", "information" to "board")).isEmpty())
    }

    @Test
    fun `huts come before parking`() {
        val hut = poi(mapOf("tourism" to "alpine_hut"))[0]
        val parking = poi(mapOf("amenity" to "parking"))[0]
        assertTrue(hut.sortKey < parking.sortKey)
    }

    @Test
    fun `an unnamed restaurant is not on the map even outside villages`() {
        assertTrue(poi(mapOf("amenity" to "restaurant")).isEmpty())
        assertTrue(poi(mapOf("amenity" to "bar")).isEmpty())
    }

    @Test
    fun `a train station appears from zoom 11`() {
        val features = poi(mapOf("railway" to "station", "name" to "Dobbiaco"))
        assertEquals("train_station", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(11, features.single().minZoom)
    }

    @Test
    fun `a halt is a train station, a subway station is not`() {
        assertEquals("train_station", classOf(mapOf("railway" to "halt")))
        assertTrue(poi(mapOf("railway" to "station", "station" to "subway")).isEmpty())
    }

    @Test
    fun `a bus stop appears from zoom 14`() {
        val features = poi(mapOf("highway" to "bus_stop", "name" to "Misurina"))
        assertEquals("bus_stop", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(14, features.single().minZoom)
    }

    @Test
    fun `a chapel outside villages is a landmark`() {
        val features = poi(mapOf("amenity" to "place_of_worship", "name" to "Cappella degli Alpini"))
        assertEquals("chapel", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(13, features.single().minZoom)
    }

    @Test
    fun `a church inside a village is not on the map`() {
        assertTrue(poiInVillage(mapOf("amenity" to "place_of_worship", "name" to "San Candido")).isEmpty())
    }

    @Test
    fun `shrines, ruins, caves and waterfalls are landmarks`() {
        assertEquals("shrine", classOf(mapOf("historic" to "wayside_cross")))
        assertEquals("ruins", classOf(mapOf("military" to "bunker")))
        assertEquals("cave", classOf(mapOf("natural" to "cave_entrance")))
        assertEquals("waterfall", classOf(mapOf("waterway" to "waterfall")))
    }

    @Test
    fun `a ford on a path is a point from zoom 14`() {
        val features = poi(mapOf("ford" to "yes"))
        assertEquals("ford", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(14, features.single().minZoom)
    }

    @Test
    fun `a ford mapped on a path segment becomes a point`() {
        val features = TestFeatures.line(PoiLayer.NAME, mapOf("highway" to "path", "ford" to "yes"))
        assertEquals("Point", features.single().geometry.geometryType)
    }

    @Test
    fun `a named parking outside villages appears from zoom 13`() {
        val features = poi(mapOf("amenity" to "parking", "name" to "Parcheggio Prato Piazza"))
        assertEquals(13, features.single().minZoom)
    }

    @Test
    fun `an unnamed parking outside villages appears from zoom 14`() {
        assertEquals(14, poi(mapOf("amenity" to "parking")).single().minZoom)
    }

    @Test
    fun `in a village only named parkings are kept`() {
        assertTrue(poiInVillage(mapOf("amenity" to "parking")).isEmpty())
        assertEquals(14, poiInVillage(mapOf("amenity" to "parking", "name" to "Parcheggio Centro")).single().minZoom)
    }

    @Test
    fun `a private parking is not on the map`() {
        assertTrue(poi(mapOf("amenity" to "parking", "access" to "customers")).isEmpty())
    }

    @Test
    fun `a cave with a wikipedia link is notable`() {
        val features = poi(mapOf("natural" to "cave_entrance", "name" to "Antro del Corchia", "wikidata" to "Q3620386"))
        assertEquals(true, features.single().getAttrsAtZoom(14)["notable"])
        assertNull(
            poi(mapOf("natural" to "cave_entrance", "name" to "Buca del Fagiolo"))[0].getAttrsAtZoom(14)["notable"],
        )
    }
}
