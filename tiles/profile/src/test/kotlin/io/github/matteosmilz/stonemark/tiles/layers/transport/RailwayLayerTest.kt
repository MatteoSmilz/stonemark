package io.github.matteosmilz.stonemark.tiles.layers.transport

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RailwayLayerTest {

    private fun railway(tags: Map<String, Any>) = TestFeatures.line(RailwayLayer.NAME, tags)

    @Test
    fun `a main railway appears from zoom 8`() {
        val features = railway(mapOf("railway" to "rail"))
        assertEquals("rail", features.single().getAttrsAtZoom(14)["class"])
        assertNull(features.single().getAttrsAtZoom(14)["service"])
        assertEquals(8, features.single().minZoom)
    }

    @Test
    fun `a siding appears only from zoom 13`() {
        val features = railway(mapOf("railway" to "rail", "service" to "siding"))
        assertEquals(true, features.single().getAttrsAtZoom(14)["service"])
        assertEquals(13, features.single().minZoom)
    }

    @Test
    fun `a railway tunnel keeps its structure`() {
        assertEquals(
            "tunnel",
            railway(mapOf("railway" to "rail", "tunnel" to "yes"))[0].getAttrsAtZoom(14)["structure"],
        )
    }

    @Test
    fun `a funicular is a railway`() {
        assertEquals("funicular", railway(mapOf("railway" to "funicular"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `disused railways and trams are not included`() {
        assertTrue(railway(mapOf("railway" to "disused")).isEmpty())
        assertTrue(railway(mapOf("railway" to "tram")).isEmpty())
    }
}
