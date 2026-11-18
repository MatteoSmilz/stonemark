package io.github.matteosmilz.stonemark.tiles.layers.places

import org.locationtech.jts.io.WKTReader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettlementsTest {

    private val metersNorth = { meters: Double -> meters / 111_320.0 }

    private val village = 12.30 to 46.60

    private fun withVillage() = Settlements().apply { add("village", village.first, village.second) }

    @Test
    fun `a point close to a village is inside`() {
        assertTrue(withVillage().contains(village.first, village.second + metersNorth(300.0)))
    }

    @Test
    fun `a point far from a village is outside`() {
        assertFalse(withVillage().contains(village.first, village.second + metersNorth(1_000.0)))
    }

    @Test
    fun `a town has a larger radius than a village`() {
        val settlements = Settlements().apply { add("town", village.first, village.second) }
        assertTrue(settlements.contains(village.first, village.second + metersNorth(1_000.0)))
    }

    @Test
    fun `other places are not settlements`() {
        val settlements = Settlements().apply { add("locality", village.first, village.second) }
        assertFalse(settlements.contains(village.first, village.second))
    }

    @Test
    fun `no settlements means always outside`() {
        assertFalse(Settlements().contains(village.first, village.second))
    }

    @Test
    fun `distance is about right on short ranges`() {
        val meters = Settlements.distanceMeters(12.30, 46.60, 12.30, 46.60 + metersNorth(500.0))
        assertEquals(500.0, meters, 1.0)
    }

    @Test
    fun `a point inside a residential area is inside`() {
        val area = WKTReader().read("POLYGON ((12.0 46.0, 12.01 46.0, 12.01 46.01, 12.0 46.01, 12.0 46.0))")
        val settlements = Settlements(listOf(area))
        assertTrue(settlements.contains(12.005, 46.005))
        assertFalse(settlements.contains(12.02, 46.005))
    }
}
