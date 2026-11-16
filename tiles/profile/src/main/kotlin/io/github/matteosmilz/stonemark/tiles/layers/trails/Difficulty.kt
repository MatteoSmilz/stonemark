package io.github.matteosmilz.stonemark.tiles.layers.trails

object Difficulty {

    data class Grade(val value: String, val source: String)

    private val CAI_GRADES = setOf("T", "E", "EE")

    val VIA_FERRATA = Grade("EEA", "via_ferrata")

    private val FROM_SAC = mapOf(
        "hiking" to "T",
        "mountain_hiking" to "E",
        "demanding_mountain_hiking" to "EE",
        "alpine_hiking" to "EE",
        "demanding_alpine_hiking" to "EEA",
        "difficult_alpine_hiking" to "EEA",
    )

    fun of(caiScale: String?, sacScale: String?): Grade? {
        cai(caiScale)?.let { return Grade(it, "cai") }
        return sacScale?.let { FROM_SAC[it] }?.let { Grade(it, "sac") }
    }

    private fun cai(value: String?): String? {
        val normalized = value?.trim()?.uppercase() ?: return null
        return when {
            normalized.startsWith("EEA") -> "EEA"
            normalized in CAI_GRADES -> normalized
            else -> null
        }
    }
}
