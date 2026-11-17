package io.github.matteosmilz.stonemark.tiles.layers.places

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PoiLayerTest {

    private fun poi(tags: Map<String, Any>) = TestFeatures.point(PoiLayer.NAME, tags)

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
    fun `a bus shelter is not a hiking shelter`() {
        assertTrue(poi(mapOf("amenity" to "shelter", "shelter_type" to "public_transport")).isEmpty())
    }

    @Test
    fun `a shelter without type is included`() {
        assertEquals("shelter", poi(mapOf("amenity" to "shelter"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `restaurants and chalets share one class`() {
        assertEquals("restaurant", poi(mapOf("amenity" to "restaurant"))[0].getAttrsAtZoom(14)["class"])
        assertEquals("restaurant", poi(mapOf("tourism" to "chalet"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a hut with a restaurant stays a hut`() {
        val features = poi(mapOf("tourism" to "alpine_hut", "amenity" to "restaurant"))
        assertEquals("alpine_hut", features[0].getAttrsAtZoom(14)["class"])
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
        val guidepost = poi(mapOf("tourism" to "information", "information" to "guidepost"))
        assertEquals("guidepost", guidepost[0].getAttrsAtZoom(14)["class"])
        assertTrue(poi(mapOf("tourism" to "information", "information" to "board")).isEmpty())
    }

    @Test
    fun `huts come before parking`() {
        val hut = poi(mapOf("tourism" to "alpine_hut"))[0]
        val parking = poi(mapOf("amenity" to "parking"))[0]
        assertTrue(hut.sortKey < parking.sortKey)
    }
}
