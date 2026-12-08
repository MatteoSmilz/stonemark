package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import io.github.matteosmilz.stonemark.offline.storage.OfflineFiles
import io.github.matteosmilz.stonemark.offline.zones.DrawnAreas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.stonemark_ffi.deleteZone
import uniffi.stonemark_ffi.deletionSize

object ZoneDeletion {

    suspend fun size(context: Context, zoneId: String): Long = withContext(Dispatchers.IO) {
        deletionSize(ZoneDownloader.offlineRoot(context).absolutePath, zoneId).toLong()
    }

    suspend fun delete(context: Context, zoneId: String): Long = ZoneDownloader.exclusive {
        withContext(Dispatchers.IO) {
            val freed = deleteZone(ZoneDownloader.offlineRoot(context).absolutePath, zoneId).toLong()
            DrawnAreas.remove(context, zoneId)
            OfflineFiles.reload()
            freed
        }
    }
}
