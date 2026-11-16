package io.github.matteosmilz.stonemark.tiles.layers.transport

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoadLayerTest {

    private fun road(tags: Map<String, Any>) = TestFeatures.line(RoadLayer.NAME, tags)

    @Test
    fun `a motorway link has the motorway class`() {
        val features = road(mapOf("highway" to "motorway_link"))
        assertEquals("motorway", features[0].getAttrsAtZoom(14)["class"])
        assertEquals(6, features[0].minZoom)
    }

    @Test
    fun `an unclassified road is minor and appears before residential streets`() {
        val unclassified = road(mapOf("highway" to "unclassified"))[0]
        val residential = road(mapOf("highway" to "residential"))[0]
        assertEquals("minor", unclassified.getAttrsAtZoom(14)["class"])
        assertTrue(unclassified.minZoom < residential.minZoom)
    }

    @Test
    fun `a track keeps its grade`() {
        val features = road(mapOf("highway" to "track", "tracktype" to "grade3"))
        assertEquals("grade3", features[0].getAttrsAtZoom(14)["tracktype"])
    }

    @Test
    fun `tracktype is ignored on paved roads`() {
        val features = road(mapOf("highway" to "secondary", "tracktype" to "grade1"))
        assertNull(features[0].getAttrsAtZoom(14)["tracktype"])
    }

    @Test
    fun `a viaduct is a bridge`() {
        val features = road(mapOf("highway" to "primary", "bridge" to "viaduct"))
        assertEquals("bridge", features[0].getAttrsAtZoom(14)["structure"])
    }

    @Test
    fun `bridge no is not a bridge`() {
        val features = road(mapOf("highway" to "primary", "bridge" to "no"))
        assertNull(features[0].getAttrsAtZoom(14)["structure"])
    }

    @Test
    fun `a path is not a road`() {
        assertTrue(road(mapOf("highway" to "path")).isEmpty())
    }
}
