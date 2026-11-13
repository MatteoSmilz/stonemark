package io.github.matteosmilz.stonemark.map

import android.content.Context
import java.io.File

object OfflineMaps {
    private const val DIRECTORY = "maps"

    fun directory(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, DIRECTORY).apply { mkdirs() }
    }

    fun file(context: Context, name: String): File = File(directory(context), "$name.pmtiles")
}
