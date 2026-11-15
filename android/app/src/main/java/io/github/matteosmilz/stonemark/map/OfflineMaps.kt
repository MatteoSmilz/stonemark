package io.github.matteosmilz.stonemark.map

import android.content.Context
import java.io.File

object OfflineMaps {
    private const val DIRECTORY = "maps"

    fun directory(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, DIRECTORY).apply { mkdirs() }
    }

    fun areaDirectory(context: Context, area: String): File = File(directory(context), area)

    fun areaFiles(context: Context, area: String): MapAreaFiles {
        val dir = areaDirectory(context, area)
        return MapAreaFiles(
            base = File(dir, "base.pmtiles"),
            trails = File(dir, "trails.pmtiles"),
            hillshade = File(dir, "hillshade.pmtiles"),
            contours = File(dir, "contours.pmtiles"),
        )
    }
}
