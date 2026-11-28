package io.github.matteosmilz.stonemark.map.screen

import org.junit.Assert.assertEquals
import org.junit.Test

class ScaleBarTest {

    @Test
    fun `distances round down to 1, 2 or 5 times a power of ten`() {
        assertEquals(100.0, roundDistance(137.0), 0.0)
        assertEquals(200.0, roundDistance(380.0), 0.0)
        assertEquals(500.0, roundDistance(999.0), 0.0)
        assertEquals(1000.0, roundDistance(1300.0), 0.0)
    }

    @Test
    fun `labels switch to kilometres from 1000 m`() {
        assertEquals("500 m", distanceLabel(500.0))
        assertEquals("2 km", distanceLabel(2000.0))
    }
}
