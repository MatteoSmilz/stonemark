package io.github.matteosmilz.stonemark.tiles.layers.trails

import io.github.matteosmilz.stonemark.tiles.TestFeatures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrailLayerTest {

    private fun trail(tags: Map<String, Any>) = TestFeatures.line(TrailLayer.NAME, tags)

    private fun trailInRoutes(tags: Map<String, Any>, vararg routes: RouteInfo) =
        TestFeatures.lineInRelations(TrailLayer.NAME, tags, routes.toList())

    @Test
    fun `an unnumbered path appears from zoom 12 with its estimated difficulty`() {
        val features = trail(mapOf("highway" to "path", "sac_scale" to "mountain_hiking"))
        val attrs = features[0].getAttrsAtZoom(14)
        assertEquals(TrailLayer.PATH, attrs["class"])
        assertEquals("E", attrs["difficulty"])
        assertEquals("sac", attrs["difficulty_source"])
        assertEquals("mountain_hiking", attrs["sac_scale"])
        assertEquals(12, features[0].minZoom)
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
    fun `a track is in the trail layer from zoom 12`() {
        val features = trail(mapOf("highway" to "track", "tracktype" to "grade3"))
        assertEquals(TrailLayer.TRACK, features.single().getAttrsAtZoom(14)["class"])
        assertEquals("grade3", features.single().getAttrsAtZoom(14)["tracktype"])
        assertEquals(12, features.single().minZoom)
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
    fun `a via ferrata is EEA even when sac scale says otherwise`() {
        val features = trail(mapOf("highway" to "via_ferrata", "sac_scale" to "demanding_mountain_hiking"))
        assertEquals("EEA", features[0].getAttrsAtZoom(14)["difficulty"])
    }

    @Test
    fun `a track in a hiking route stays a track with its number`() {
        val features = trailInRoutes(mapOf("highway" to "track"), RouteInfo(1, "1", null, "lwn"))
        assertEquals(TrailLayer.TRACK, features[0].getAttrsAtZoom(14)["class"])
        assertEquals("1", features[0].getAttrsAtZoom(14)["routes"])
    }

    @Test
    fun `a road in a hiking route is included as road`() {
        val features = trailInRoutes(mapOf("highway" to "unclassified"), RouteInfo(1, "1", null, "lwn"))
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

    @Test
    fun `the grade is the worst of difficulty, visibility and surface`() {
        val attrs = trail(mapOf("highway" to "path", "sac_scale" to "mountain_hiking", "trail_visibility" to "bad"))[0]
            .getAttrsAtZoom(14)
        assertEquals("hard", attrs["grade"])
        assertEquals(false, attrs["grade_estimated"])
    }

    @Test
    fun `a path without information is estimated medium`() {
        val attrs = trail(mapOf("highway" to "path"))[0].getAttrsAtZoom(14)
        assertEquals("medium", attrs["grade"])
        assertEquals(true, attrs["grade_estimated"])
    }

    @Test
    fun `a footway without information is estimated easy`() {
        assertEquals("easy", trail(mapOf("highway" to "footway"))[0].getAttrsAtZoom(14)["grade"])
    }

    @Test
    fun `a track has no grade`() {
        assertNull(trail(mapOf("highway" to "track"))[0].getAttrsAtZoom(14)["grade"])
    }

    @Test
    fun `access no is restricted unless foot is allowed`() {
        assertEquals(true, trail(mapOf("highway" to "path", "access" to "no"))[0].getAttrsAtZoom(14)["restricted"])
        assertNull(
            trail(mapOf("highway" to "path", "access" to "no", "foot" to "yes"))[0].getAttrsAtZoom(14)["restricted"],
        )
    }

    @Test
    fun `a private track is restricted`() {
        assertEquals(
            true,
            trail(mapOf("highway" to "track", "access" to "private"))[0].getAttrsAtZoom(14)["restricted"],
        )
    }

    @Test
    fun `an abandoned path is not on the map`() {
        assertTrue(trail(mapOf("highway" to "path", "abandoned" to "yes")).isEmpty())
    }

    @Test
    fun `a footbridge is marked as a bridge`() {
        assertEquals(true, trail(mapOf("highway" to "path", "bridge" to "yes"))[0].getAttrsAtZoom(14)["bridge"])
        assertNull(trail(mapOf("highway" to "path"))[0].getAttrsAtZoom(14)["bridge"])
    }

    @Test
    fun `a numbered path appears from zoom 11`() {
        val features = trailInRoutes(mapOf("highway" to "path"), RouteInfo(1, "7", null, "lwn"))
        assertEquals(11, features[0].minZoom)
        assertEquals(true, features[0].getAttrsAtZoom(11)["numbered"])
    }

    @Test
    fun `details are only at zoom 14`() {
        val features = trailInRoutes(
            mapOf("highway" to "path", "name" to "Via dei Colli", "surface" to "ground"),
            RouteInfo(1, "7", null, "lwn"),
        )
        val low = features[0].getAttrsAtZoom(12)
        assertNull(low["name"])
        assertNull(low["surface"])
        assertNull(low["route_ref"])
        assertEquals("7", features[0].getAttrsAtZoom(13)["route_ref"])
        assertEquals("Via dei Colli", features[0].getAttrsAtZoom(14)["name"])
    }

    @Test
    fun `a ref on the segment is enough to be numbered`() {
        val attrs = trail(mapOf("highway" to "path", "ref" to "12A"))[0].getAttrsAtZoom(13)
        assertEquals(true, attrs["numbered"])
        assertEquals("12A", attrs["route_ref"])
    }
}
