package io.github.matteosmilz.stonemark.tiles.layers.trails

import com.onthegomap.planetiler.reader.osm.OsmElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HikingRoutesTest {

    private fun route(ref: String?, network: String? = null, name: String? = null) = RouteInfo(1, ref, name, network)

    @Test
    fun `refs are distinct, sorted and joined`() {
        val routes = listOf(route("AV2"), route("1"), route("AV2"), route(null), route(" "))
        assertEquals("1;AV2", HikingRoutes.refs(routes))
    }

    @Test
    fun `no refs means null`() {
        assertNull(HikingRoutes.refs(listOf(route(null))))
        assertNull(HikingRoutes.refs(emptyList()))
    }

    @Test
    fun `the most important network wins`() {
        assertEquals("rwn", HikingRoutes.network(listOf(route("1", "lwn"), route("AV2", "rwn"))))
    }

    @Test
    fun `the name is kept only for a single route`() {
        assertEquals("Alta Via 2", HikingRoutes.name(listOf(route("AV2", name = "Alta Via 2"))))
        assertNull(HikingRoutes.name(listOf(route("1", name = "A"), route("2", name = "B"))))
    }

    @Test
    fun `a hiking relation becomes a route`() {
        val relation = OsmElement.Relation(
            42,
            mapOf("type" to "route", "route" to "hiking", "ref" to "1"),
            mutableListOf(),
        )
        assertEquals("1", HikingRoutes.fromRelation(relation)?.ref())
    }

    @Test
    fun `a bus relation is not a hiking route`() {
        val relation = OsmElement.Relation(43, mapOf("type" to "route", "route" to "bus"), mutableListOf())
        assertNull(HikingRoutes.fromRelation(relation))
    }

    @Test
    fun `numbers are sorted naturally before letters`() {
        val routes = listOf(route("10"), route("AV2"), route("2"), route("10A"))
        assertEquals("2;10;10A;AV2", HikingRoutes.refs(routes))
    }

    @Test
    fun `the first ref is the local trail number`() {
        val routes = listOf(route("GTA"), route("543"), route("SI"), route("VA-D28"))
        assertEquals("543", HikingRoutes.firstRef(routes))
    }
}
