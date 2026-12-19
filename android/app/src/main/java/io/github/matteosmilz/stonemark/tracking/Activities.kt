package io.github.matteosmilz.stonemark.tracking

import android.content.Context
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import java.io.File
import uniffi.stonemark_ffi.ActivityStore

object Activities {
    @Volatile
    private var store: ActivityStore? = null

    fun store(context: Context): ActivityStore = store ?: synchronized(this) {
        store ?: ActivityStore.open(
            File(context.filesDir, FILE).absolutePath,
            ZoneDownloader.offlineRoot(context).absolutePath,
        ).also { store = it }
    }

    private const val FILE = "activities.sqlite"
}
