package io.github.matteosmilz.stonemark.tiles.layers.nature

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NaturalLabelLayerTest {

    private fun area(tags: Map<String, Any>) = TestFeatures.area(NaturalLabelLayer.NAME, tags)
    private fun point(tags: Map<String, Any>) = TestFeatures.point(NaturalLabelLayer.NAME, tags)

    @Test
    fun `a named lake becomes a single point`() {
        val features = area(mapOf("natural" to "water", "name" to "Lago di Braies"))
        assertEquals("Point", features.single().geometry.geometryType)
        assertEquals("lake", features.single().getAttrsAtZoom(14)["class"])
        assertEquals("Lago di Braies", features.single().getAttrsAtZoom(14)["name"])
    }

    @Test
    fun `a lake without a name has no label`() {
        assertTrue(area(mapOf("natural" to "water")).isEmpty())
    }

    @Test
    fun `a river area is not a lake`() {
        assertTrue(area(mapOf("natural" to "water", "water" to "river", "name" to "Piave")).isEmpty())
    }

    @Test
    fun `a named glacier is labelled`() {
        assertEquals(
            "glacier",
            area(mapOf("natural" to "glacier", "name" to "Ghiacciaio del Lys"))[0].getAttrsAtZoom(14)["class"],
        )
    }

    @Test
    fun `a sea is a point from zoom 5`() {
        val features = point(mapOf("place" to "sea", "name" to "Mar Ligure"))
        assertEquals("sea", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(5, features.single().minZoom)
    }

    @Test
    fun `a valley mapped as a point is labelled here`() {
        assertEquals(
            "valley",
            point(mapOf("natural" to "valley", "name" to "Val Fiscalina"))[0].getAttrsAtZoom(14)["class"],
        )
    }

    @Test
    fun `a big lake is labelled before a small one`() {
        val features = area(mapOf("natural" to "water", "name" to "Lago grande"))
        assertTrue(features.single().minZoom <= 10)
    }
}
