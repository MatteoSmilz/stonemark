package io.github.matteosmilz.stonemark.tiles.layers.nature

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReliefLayerTest {

    private fun relief(tags: Map<String, Any>) = TestFeatures.line(ReliefLayer.NAME, tags)

    @Test
    fun `a cliff appears from zoom 13`() {
        val features = relief(mapOf("natural" to "cliff"))
        assertEquals("cliff", features.single().getAttrsAtZoom(14)["class"])
        assertEquals(13, features.single().minZoom)
    }

    @Test
    fun `an arete keeps its name`() {
        val features = relief(mapOf("natural" to "arete", "name" to "Cresta del Leone"))
        assertEquals("arete", features.single().getAttrsAtZoom(14)["class"])
        assertEquals("Cresta del Leone", features.single().getAttrsAtZoom(14)["name"])
    }

    @Test
    fun `a ridge is relief`() {
        assertEquals("ridge", relief(mapOf("natural" to "ridge"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a cliff mapped as a point is ignored`() {
        assertTrue(TestFeatures.point(ReliefLayer.NAME, mapOf("natural" to "cliff")).isEmpty())
    }
}
