package io.github.matteosmilz.stonemark.tiles.contours

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContoursProfileTest {

    @Test
    fun `contours at sea level and below are dropped`() {
        assertFalse(ContoursProfile.keep(0))
        assertFalse(ContoursProfile.keep(-20))
        assertTrue(ContoursProfile.keep(20))
    }

    @Test
    fun `glacier flags are read in every form a geopackage gives them`() {
        assertTrue(ContoursProfile.isGlacier(1))
        assertTrue(ContoursProfile.isGlacier(true))
        assertFalse(ContoursProfile.isGlacier(0L))
        assertFalse(ContoursProfile.isGlacier(null))
    }
}
