package io.github.matteosmilz.stonemark.tiles.layers.trails

import io.github.matteosmilz.stonemark.tiles.layers.trails.TrailGrade.Grade
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrailGradeTest {

    @Test
    fun `the worst factor wins`() {
        assertEquals(Grade.HARD, TrailGrade.of("E", "bad", "ground"))
        assertEquals(Grade.HARD, TrailGrade.of("T", null, "scree"))
        assertEquals(Grade.MEDIUM, TrailGrade.of("T", "good", "grass"))
    }

    @Test
    fun `missing factors are ignored`() {
        assertEquals(Grade.EASY, TrailGrade.of("T", null, null))
        assertEquals(Grade.HARD, TrailGrade.of(null, "horrible", null))
    }

    @Test
    fun `unknown values are ignored`() {
        assertEquals(Grade.MEDIUM, TrailGrade.of("E", "foggy", "lava"))
    }

    @Test
    fun `no information means no grade`() {
        assertNull(TrailGrade.of(null, null, null))
    }
}
