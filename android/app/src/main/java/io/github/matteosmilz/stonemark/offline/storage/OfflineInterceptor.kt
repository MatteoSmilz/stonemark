package io.github.matteosmilz.stonemark.offline.storage

import android.util.Log
import io.github.matteosmilz.stonemark.BuildConfig
import io.github.matteosmilz.stonemark.offline.download.ZoneDownloader
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import uniffi.stonemark_ffi.OfflineException
import uniffi.stonemark_ffi.OfflineStore

class OfflineInterceptor(private val files: Map<String, String>, private val store: OfflineStore) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val fileName = files[request.url.toString()] ?: return chain.proceed(request)
        val range = parseRange(request.header("Range")) ?: return chain.proceed(request)
        val local = try {
            store.read(fileName, range.first.toULong(), (range.last + 1).toULong())
        } catch (error: OfflineException) {
            Log.w(ZoneDownloader.TAG, "Copia locale illeggibile: $fileName", error)
            null
        }
        if (BuildConfig.DEBUG) {
            Log.v(
                ZoneDownloader.TAG,
                "${if (local != null) "locale" else "rete  "} $fileName ${range.first}-${range.last}",
            )
        }
        if (local == null) return chain.proceed(request)

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(206)
            .message("Partial Content")
            .header("Content-Range", "bytes ${range.first}-${range.last}/${local.fileSize}")
            .body(local.bytes.toResponseBody(OCTET_STREAM))
            .build()
    }

    companion object {
        private val OCTET_STREAM = "application/octet-stream".toMediaType()
        private val RANGE = Regex("""bytes=(\d+)-(\d+)""")

        fun parseRange(header: String?): LongRange? {
            val match = header?.let { RANGE.matchEntire(it.trim()) } ?: return null
            val (start, end) = match.destructured
            return start.toLong()..end.toLong()
        }
    }
}
