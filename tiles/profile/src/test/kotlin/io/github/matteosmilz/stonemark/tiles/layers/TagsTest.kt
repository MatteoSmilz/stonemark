package io.github.matteosmilz.stonemark.tiles.layers

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TagsTest {

    @Test
    fun `meters are parsed from common formats`() {
        assertEquals(4061, Tags.meters("4061 m"))
        assertEquals(4061, Tags.meters("4061.4"))
        assertNull(Tags.meters("unknown"))
        assertNull(Tags.meters(null))
    }

    @Test
    fun `digits ignore separators and symbols`() {
        assertEquals(1234, Tags.digits("1.234"))
        assertEquals(1234, Tags.digits("~1234"))
        assertNull(Tags.digits("unknown"))
    }

    @Test
    fun `yes and no become booleans`() {
        assertEquals(true, Tags.yesNo("yes"))
        assertEquals(false, Tags.yesNo("no"))
        assertNull(Tags.yesNo("maybe"))
        assertNull(Tags.yesNo(null))
    }
}
