package io.github.matteosmilz.stonemark.tiles.layers

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaceLayerTest {

    private fun placeFromPoint(tags: Map<String, Any>) = TestFeatures.point(PlaceLayer.NAME, tags)

    @Test
    fun `a village appears from zoom 10 with its name`() {
        val features = placeFromPoint(mapOf("place" to "village", "name" to "Cogne"))
        assertEquals("village", features[0].getAttrsAtZoom(14)["class"])
        assertEquals("Cogne", features[0].getAttrsAtZoom(14)["name"])
        assertEquals(10, features[0].minZoom)
    }

    @Test
    fun `a place without a name is ignored`() {
        assertTrue(placeFromPoint(mapOf("place" to "hamlet")).isEmpty())
    }

    @Test
    fun `a locality drawn as an area becomes a point`() {
        val features = TestFeatures.area(PlaceLayer.NAME, mapOf("place" to "locality", "name" to "Pian del Nivolet"))
        assertEquals("Point", features[0].geometry.geometryType)
    }

    @Test
    fun `a town comes before any village`() {
        val bigVillage = placeFromPoint(mapOf("place" to "village", "name" to "A", "population" to "50000"))[0]
        val smallTown = placeFromPoint(mapOf("place" to "town", "name" to "B", "population" to "100"))[0]
        assertTrue(smallTown.sortKey < bigVillage.sortKey)
    }

    @Test
    fun `a bigger village comes before a smaller one`() {
        val big = placeFromPoint(mapOf("place" to "village", "name" to "A", "population" to "5000"))[0]
        val small = placeFromPoint(mapOf("place" to "village", "name" to "B", "population" to "500"))[0]
        assertTrue(big.sortKey < small.sortKey)
    }

    @Test
    fun `population is parsed from common formats`() {
        assertEquals(1234, PlaceLayer.parsePopulation("1.234"))
        assertEquals(1234, PlaceLayer.parsePopulation("~1234"))
        assertNull(PlaceLayer.parsePopulation("unknown"))
        assertNull(PlaceLayer.parsePopulation(null))
    }
}
