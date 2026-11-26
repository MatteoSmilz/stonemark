package io.github.matteosmilz.stonemark.tiles.layers.places

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HutNamesTest {

    @Test
    fun `words ignore punctuation and digits`() {
        assertEquals(listOf("biv", "musatti"), HutNames.words("Biv. Musatti"))
        assertEquals(listOf("reider", "biwak"), HutNames.words("Reider Biwak12"))
        assertEquals(emptyList(), HutNames.words(null))
    }

    @Test
    fun `bivouacs in several languages`() {
        assertTrue(HutNames.isBivouac(HutNames.words("Bivacco Fanton")))
        assertTrue(HutNames.isBivouac(HutNames.words("Biwak Elferkofel")))
        assertFalse(HutNames.isBivouac(HutNames.words("Ricovero Comici")))
    }

    @Test
    fun `named mountain huts in italian and german`() {
        assertTrue(HutNames.isNamedMountainHut(HutNames.words("Dürrensteinhütte - Rifugio Vallandro")))
        assertTrue(HutNames.isNamedMountainHut(HutNames.words("Drei Zinnen Schutzhütte")))
        assertFalse(HutNames.isNamedMountainHut(HutNames.words("Lärchenhütte")))
    }

    @Test
    fun `farm huts including german compound names`() {
        assertTrue(HutNames.isFarmHut(HutNames.words("Malga Coltrondo")))
        assertTrue(HutNames.isFarmHut(HutNames.words("Klammbachalm - Malga Klammbach")))
        assertTrue(HutNames.isFarmHut(HutNames.words("Baumgartner Kaser")))
        assertTrue(HutNames.isFarmHut(HutNames.words("Cason di Val d'Onge")))
        assertFalse(HutNames.isFarmHut(HutNames.words("Pizzeria Europa")))
    }

    @Test
    fun `a generic hutte is recognized but is not a farm hut`() {
        val words = HutNames.words("Rudi-Hütte")
        assertTrue(HutNames.isGenericHutte(words))
        assertFalse(HutNames.isFarmHut(words))
    }

    @Test
    fun `a bar named after a hut is the hut's eatery, a hut mapped as restaurant is the hut`() {
        assertTrue(HutNames.isHutEatery(HutNames.words("Bar del Rifugio Vittorio Sella")))
        assertTrue(HutNames.isHutEatery(HutNames.words("Self-service Rifugio Torino")))
        assertTrue(HutNames.isHutEatery(HutNames.words("Restaurant Zsigmondyhütte")))
        assertFalse(HutNames.isHutEatery(HutNames.words("Rifugio Monte Bianco")))
        assertFalse(HutNames.isHutEatery(HutNames.words("Bar Centrale")))
    }
}
