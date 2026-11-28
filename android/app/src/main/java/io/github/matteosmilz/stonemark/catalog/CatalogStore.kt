package io.github.matteosmilz.stonemark.catalog

import android.content.Context
import java.io.File

class CatalogStore(context: Context) {
    private val directory = File(context.filesDir, "catalogs")
    private val latestFile = File(directory, "latest.txt")

    fun save(text: String, version: String) {
        directory.mkdirs()
        write(File(directory, "$version.json"), text)
        write(latestFile, version)
    }

    fun load(version: String): String? = File(directory, "$version.json").takeIf { it.exists() }?.readText()

    fun loadLatest(): String? = latestFile.takeIf { it.exists() }?.readText()?.let { load(it.trim()) }

    private fun write(file: File, text: String) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        temporary.writeText(text)
        temporary.renameTo(file)
    }
}
