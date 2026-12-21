package io.github.matteosmilz.stonemark.tracking.history

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.matteosmilz.stonemark.tracking.Activities
import java.io.File
import java.io.IOException
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GpxExport {
    private const val FOLDER = "exports"
    const val MIME = "application/gpx+xml"

    suspend fun share(context: Context, id: Long, title: String) {
        val file = withContext(Dispatchers.IO) {
            val text = Activities.store(context).gpx(id, title)
            val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
            folder.listFiles()?.forEach(File::delete)
            File(folder, fileName(title)).apply { writeText(text) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(MIME)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TITLE, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(title, uri)
        context.startActivity(Intent.createChooser(send, "Condividi la traccia"))
    }

    suspend fun save(context: Context, target: Uri, id: Long, title: String) {
        withContext(Dispatchers.IO) {
            val text = Activities.store(context).gpx(id, title)
            val stream = context.contentResolver.openOutputStream(target) ?: throw IOException("file non scrivibile")
            stream.use { it.write(text.toByteArray()) }
        }
    }

    fun fileName(title: String): String {
        val plain = Normalizer.normalize(title, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        val slug = plain.lowercase(Locale.ITALIAN).replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return (slug.ifEmpty { "traccia" }) + ".gpx"
    }
}
