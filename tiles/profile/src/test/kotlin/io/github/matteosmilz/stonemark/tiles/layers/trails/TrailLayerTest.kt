package io.github.matteosmilz.stonemark.tiles.layers.trails

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrailLayerTest {

    private fun trail(tags: Map<String, Any>) = TestFeatures.line(TrailLayer.NAME, tags)

    private fun trailInRoutes(tags: Map<String, Any>, vararg routes: RouteInfo) =
        TestFeatures.lineInRelations(TrailLayer.NAME, tags, routes.toList())

    @Test
    fun `a path appears from zoom 11 with its estimated difficulty`() {
        val features = trail(mapOf("highway" to "path", "sac_scale" to "mountain_hiking"))
        val attrs = features[0].getAttrsAtZoom(14)
        assertEquals(TrailLayer.PATH, attrs["class"])
        assertEquals("E", attrs["difficulty"])
        assertEquals("sac", attrs["difficulty_source"])
        assertEquals("mountain_hiking", attrs["sac_scale"])
        assertEquals(11, features[0].minZoom)
    }

    @Test
    fun `a via ferrata has its own class`() {
        val features = trail(mapOf("highway" to "via_ferrata", "via_ferrata_scale" to "3"))
        assertEquals(TrailLayer.VIA_FERRATA, features[0].getAttrsAtZoom(14)["class"])
        assertEquals("3", features[0].getAttrsAtZoom(14)["via_ferrata_scale"])
        assertEquals("EEA", features[0].getAttrsAtZoom(14)["difficulty"])
        assertEquals("via_ferrata", features[0].getAttrsAtZoom(14)["difficulty_source"])
    }

    @Test
    fun `a mountain footway is a path`() {
        assertEquals(TrailLayer.PATH, trail(mapOf("highway" to "footway"))[0].getAttrsAtZoom(14)["class"])
    }

    @Test
    fun `a sidewalk is not a trail`() {
        assertTrue(trail(mapOf("highway" to "footway", "footway" to "sidewalk")).isEmpty())
    }

    @Test
    fun `a track is not a trail by itself`() {
        assertTrue(trail(mapOf("highway" to "track")).isEmpty())
    }

    @Test
    fun `a via ferrata is EEA even when sac scale says otherwise`() {
        val features = trail(mapOf("highway" to "via_ferrata", "sac_scale" to "demanding_mountain_hiking"))
        assertEquals("EEA", features[0].getAttrsAtZoom(14)["difficulty"])
    }

    @Test
    fun `a track in a hiking route is included as road`() {
        val features = trailInRoutes(mapOf("highway" to "track"), RouteInfo(1, "1", null, "lwn"))
        assertEquals(TrailLayer.ROAD, features[0].getAttrsAtZoom(14)["class"])
        assertEquals("1", features[0].getAttrsAtZoom(14)["routes"])
    }

    @Test
    fun `a path in two routes lists both numbers`() {
        val features = trailInRoutes(
            mapOf("highway" to "path"),
            RouteInfo(1, "AV2", "Alta Via 2", "rwn"),
            RouteInfo(2, "1", null, "lwn"),
        )
        val attrs = features[0].getAttrsAtZoom(14)
        assertEquals("1;AV2", attrs["routes"])
        assertEquals("rwn", attrs["network"])
        assertEquals(null, attrs["route_name"])
    }

    @Test
    fun `a ferry in a hiking route is not a trail`() {
        assertTrue(trailInRoutes(mapOf("route" to "ferry"), RouteInfo(1, "1", null, null)).isEmpty())
    }
}
