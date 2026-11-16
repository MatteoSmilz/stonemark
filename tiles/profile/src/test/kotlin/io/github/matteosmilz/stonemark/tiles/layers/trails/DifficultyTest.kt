package io.github.matteosmilz.stonemark.tiles.layers.trails

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DifficultyTest {

    @Test
    fun `cai scale is used when present`() {
        assertEquals(Difficulty.Grade("EE", "cai"), Difficulty.of("EE", "mountain_hiking"))
    }

    @Test
    fun `cai scale is normalized`() {
        assertEquals("EE", Difficulty.of(" ee ", null)?.value)
        assertEquals("EEA", Difficulty.of("EEA-F", null)?.value)
    }

    @Test
    fun `sac scale is used when cai scale is missing`() {
        assertEquals(Difficulty.Grade("E", "sac"), Difficulty.of(null, "mountain_hiking"))
        assertEquals(Difficulty.Grade("EE", "sac"), Difficulty.of(null, "demanding_mountain_hiking"))
        assertEquals(Difficulty.Grade("EEA", "sac"), Difficulty.of(null, "difficult_alpine_hiking"))
    }

    @Test
    fun `an unknown cai value falls back to sac`() {
        assertEquals(Difficulty.Grade("E", "sac"), Difficulty.of("medium", "mountain_hiking"))
    }

    @Test
    fun `no information means no difficulty`() {
        assertNull(Difficulty.of(null, null))
        assertNull(Difficulty.of("unknown", "unknown"))
    }
}
