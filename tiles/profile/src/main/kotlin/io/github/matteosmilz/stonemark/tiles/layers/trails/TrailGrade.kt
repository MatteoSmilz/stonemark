package io.github.matteosmilz.stonemark.tiles.layers.trails

object TrailGrade {

    enum class Grade(val value: String) { EASY("easy"), MEDIUM("medium"), HARD("hard") }

    data class Result(val grade: Grade, val estimated: Boolean)

    private val FROM_DIFFICULTY = mapOf(
        "T" to Grade.EASY,
        "E" to Grade.MEDIUM,
        "EE" to Grade.HARD,
        "EEA" to Grade.HARD,
    )

    private val FROM_VISIBILITY = mapOf(
        "excellent" to Grade.EASY,
        "good" to Grade.EASY,
        "intermediate" to Grade.MEDIUM,
        "bad" to Grade.HARD,
        "horrible" to Grade.HARD,
        "no" to Grade.HARD,
    )

    private val FROM_SURFACE = listOf(
        "asphalt",
        "concrete",
        "paved",
        "paving_stones",
        "sett",
        "compacted",
        "fine_gravel",
    ).associateWith { Grade.EASY } + listOf(
        "gravel", "ground", "dirt", "earth", "grass", "unpaved", "mud", "sand", "wood", "woodchips",
    ).associateWith { Grade.MEDIUM } + listOf(
        "rock",
        "rocks",
        "stone",
        "scree",
    ).associateWith { Grade.HARD }

    fun of(difficulty: String?, visibility: String?, surface: String?): Grade? = listOfNotNull(
        difficulty?.let { FROM_DIFFICULTY[it] },
        visibility?.let { FROM_VISIBILITY[it] },
        surface?.let { FROM_SURFACE[it] },
    ).maxOrNull()
}
