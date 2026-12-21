package io.github.matteosmilz.stonemark.tiles.layers.boundaries

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParkLayerTest {

    private fun park(tags: Map<String, Any>) = TestFeatures.area(ParkLayer.NAME, tags)

    @Test
    fun `a national park has an area and a named point`() {
        val features = park(mapOf("boundary" to "national_park", "name" to "Parco Nazionale Gran Paradiso"))
        val types = features.map { it.geometry.geometryType }.toSet()
        assertTrue("Point" in types && types.any { it.contains("Polygon") })
        val label = features.single { it.geometry.geometryType == "Point" }
        assertEquals("Parco Nazionale Gran Paradiso", label.getAttrsAtZoom(14)["name"])
        assertEquals("national_park", label.getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a protected area of class 5 is a regional park`() {
        val features = park(
            mapOf(
                "boundary" to "protected_area",
                "protect_class" to "5",
                "name" to "Parco Regionale delle Alpi Apuane",
            ),
        )
        assertEquals("regional_park", features[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `other protected areas and unnamed parks are not included`() {
        assertTrue(park(mapOf("boundary" to "protected_area", "protect_class" to "4", "name" to "Riserva")).isEmpty())
        assertTrue(park(mapOf("boundary" to "national_park")).isEmpty())
    }
}
