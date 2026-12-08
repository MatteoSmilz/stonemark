package io.github.matteosmilz.stonemark.offline.download

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.matteosmilz.stonemark.BuildConfig
import io.github.matteosmilz.stonemark.catalog.CatalogClient
import io.github.matteosmilz.stonemark.catalog.CatalogStore
import io.github.matteosmilz.stonemark.offline.zones.OfflineZones
import io.github.matteosmilz.stonemark.util.DevServer
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val client = CatalogClient(DevServer.url(BuildConfig.CATALOG_URL))
        val latest = try {
            val text = client.fetchText()
            CatalogClient.parse(text).also { CatalogStore(applicationContext).save(text, it.version) }
        } catch (error: IOException) {
            Log.w(ZoneDownloader.TAG, "controllo aggiornamenti: catalogo non raggiungibile", error)
            return Result.retry()
        }
        val update = withContext(Dispatchers.IO) { OfflineZones.pendingUpdate(applicationContext, latest) }
        if (update == null) {
            Log.i(ZoneDownloader.TAG, "controllo aggiornamenti: niente da aggiornare")
            return Result.success()
        }
        val free = withContext(Dispatchers.IO) { OfflineZones.storage(applicationContext).free }
        if (free < OfflineZones.requiredSpace(update.size)) {
            Log.i(ZoneDownloader.TAG, "controllo aggiornamenti: spazio insufficiente")
            return Result.success()
        }
        Log.i(ZoneDownloader.TAG, "controllo aggiornamenti: ${update.zones.size} zone alla ${update.version}")
        ZoneDownloads.enqueueUpdate(applicationContext, latest, update.zones, waitForWifi = true)
        return Result.success()
    }
}
