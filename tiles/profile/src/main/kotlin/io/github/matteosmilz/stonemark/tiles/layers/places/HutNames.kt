package io.github.matteosmilz.stonemark.tiles.layers.places

object HutNames {
    private val NON_LETTERS = Regex("""[^\p{L}]+""")

    private val BIVOUAC_WORDS = setOf("bivacco", "biv", "biwak", "bivouac")
    private val MOUNTAIN_HUT_WORDS = setOf("rifugio", "schutzhütte")
    private val FARM_HUT_WORDS = setOf("malga", "alm", "almhütte", "baita", "casera", "cason", "kaser", "stavolo")

    private val EATERY_WORDS = setOf(
        "bar", "ristorante", "trattoria", "pizzeria", "osteria", "caffè", "caffe", "café", "cafe",
        "self", "snack", "restaurant", "gasthaus", "gaststube",
    )

    fun words(name: String?): List<String> =
        name?.lowercase()?.split(NON_LETTERS)?.filter { it.isNotEmpty() }.orEmpty()

    fun isBivouac(words: List<String>): Boolean = words.any { it in BIVOUAC_WORDS }

    fun isNamedMountainHut(words: List<String>): Boolean = words.any { it in MOUNTAIN_HUT_WORDS }

    fun isFarmHut(words: List<String>): Boolean =
        words.any { it in FARM_HUT_WORDS || it.endsWith("alm") || it.endsWith("almhütte") }

    fun isGenericHutte(words: List<String>): Boolean = words.any { it.endsWith("hütte") }

    fun isHutEatery(words: List<String>): Boolean =
        words.firstOrNull() in EATERY_WORDS && words.drop(1).any { it in MOUNTAIN_HUT_WORDS || it.endsWith("hütte") }
}
