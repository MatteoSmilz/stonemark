package io.github.matteosmilz.stonemark.catalog

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class CatalogClient(
    private val catalogUrl: String,
    private val http: OkHttpClient = defaultClient,
) {
    suspend fun fetchText(): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(catalogUrl).build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Catalogo non disponibile: HTTP ${response.code}")
            response.body?.string() ?: throw IOException("Catalogo vuoto")
        }
    }

    fun fileUrl(file: CatalogFile): HttpUrl =
        catalogUrl.toHttpUrl().resolve(file.url) ?: throw IOException("Indirizzo non valido: ${file.url}")

    companion object {
        const val SCHEMA = 1

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): Catalog {
            val catalog = json.decodeFromString<Catalog>(text)
            if (catalog.schema != SCHEMA) throw IOException("Formato del catalogo non supportato: ${catalog.schema}")
            return catalog
        }

        private val defaultClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(2, TimeUnit.MINUTES)
            .build()
    }
}
