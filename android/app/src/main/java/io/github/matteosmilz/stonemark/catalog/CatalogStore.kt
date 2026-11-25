package io.github.matteosmilz.stonemark.catalog

import android.content.Context
import java.io.File

class CatalogStore(context: Context) {
    private val file = File(context.filesDir, "catalog.json")

    fun save(text: String) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(text)
        temporary.renameTo(file)
    }

    fun load(): String? = file.takeIf { it.exists() }?.readText()
}
