package io.github.matteosmilz.stonemark.tiles.layers

import com.onthegomap.planetiler.reader.SourceFeature
import kotlin.math.roundToInt

object Tags {
    private val NUMBER = Regex("""\d+(\.\d+)?""")

    fun meters(value: String?): Int? =
        value?.let { NUMBER.find(it)?.value?.toDoubleOrNull()?.roundToInt() }

    fun digits(value: String?): Int? =
        value?.filter { it.isDigit() }?.toIntOrNull()

    fun firstOf(source: SourceFeature, vararg keys: String): String? =
        keys.firstNotNullOfOrNull { source.getString(it) }

    fun yesNo(value: String?): Boolean? = when (value) {
        "yes" -> true
        "no" -> false
        else -> null
    }
}
