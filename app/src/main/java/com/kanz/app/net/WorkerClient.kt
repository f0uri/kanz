package com.kanz.app.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Talks to the Kanz relay. Every call carries the Google ID token; the Worker verifies it
 * and never returns anything but ciphertext and opaque Telegram file ids.
 */
class WorkerClient(private val baseUrl: String) {
    companion object {
        /** The relay reports and expects the index version in this header. */
        const val INDEX_VERSION_HEADER = "x-kanz-index-version"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var idToken: String? = null

    fun setToken(token: String) {
        idToken = token
    }

    fun hasToken(): Boolean = !idToken.isNullOrEmpty()

    @Serializable
    data class LinkStart(val code: String, val botHint: String)

    @Serializable
    data class LinkStatus(val linked: Boolean)

    @Serializable
    data class ChunkReceipt(val telegramFileId: String, val bytes: Long)

    /** The encrypted index as the relay holds it, with the version the next write must match. */
    data class IndexBlob(val bytes: ByteArray, val version: Long)

    suspend fun startLink(): LinkStart = withContext(Dispatchers.IO) {
        val request = authorized("/v1/link/start").post(ByteArray(0).toRequestBody(null)).build()
        execute(request) { body -> json.decodeFromString<LinkStart>(body) }
    }

    suspend fun linkStatus(): Boolean = withContext(Dispatchers.IO) {
        val request = authorized("/v1/link/status").get().build()
        execute(request) { body -> json.decodeFromString<LinkStatus>(body).linked }
    }

    suspend fun getWrappedKey(): ByteArray? = withContext(Dispatchers.IO) {
        val request = authorized("/v1/key").get().build()
        val response = http.newCall(request).execute()
        response.use {
            if (it.code == 404) return@withContext null
            if (!it.isSuccessful) throw IOException("key_fetch_failed_${it.code}")
            it.body?.bytes() ?: throw IOException("empty_key_blob")
        }
    }

    suspend fun putWrappedKey(blob: ByteArray) = withContext(Dispatchers.IO) {
        val request = authorized("/v1/key")
            .put(blob.toRequestBody("application/octet-stream".toMediaType()))
            .build()
        execute(request) { Unit }
    }

    suspend fun getIndex(): IndexBlob? = withContext(Dispatchers.IO) {
        val request = authorized("/v1/index").get().build()
        val response = http.newCall(request).execute()
        response.use {
            if (it.code == 404) return@withContext null
            if (!it.isSuccessful) throw IOException("index_fetch_failed_${it.code}")
            val bytes = it.body?.bytes() ?: throw IOException("empty_index_blob")
            IndexBlob(bytes, it.header(INDEX_VERSION_HEADER)?.toLongOrNull() ?: 0L)
        }
    }

    /**
     * Publishes the index over [version] and returns the version the relay now holds. A 409 means
     * another phone wrote first and is raised as [IndexConflictException], never as a plain failure.
     */
    suspend fun putIndex(blob: ByteArray, version: Long): Long = withContext(Dispatchers.IO) {
        val request = authorized("/v1/index")
            .header(INDEX_VERSION_HEADER, version.toString())
            .put(blob.toRequestBody("application/octet-stream".toMediaType()))
            .build()
        val response = http.newCall(request).execute()
        response.use {
            val serverVersion = it.header(INDEX_VERSION_HEADER)?.toLongOrNull()
            if (it.code == 409) throw IndexConflictException(serverVersion ?: -1L)
            val body = it.body?.string().orEmpty()
            if (!it.isSuccessful) throw IOException("worker_${it.code}: ${body.take(200)}")
            serverVersion ?: (version + 1)
        }
    }

    suspend fun uploadChunk(fileId: String, chunkIndex: Int, ciphertext: ByteArray): String =
        withContext(Dispatchers.IO) {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("fileId", fileId)
                .addFormDataPart("chunkIndex", chunkIndex.toString())
                .addFormDataPart(
                    "blob",
                    "$fileId.$chunkIndex.bin",
                    ciphertext.toRequestBody("application/octet-stream".toMediaType()),
                )
                .build()
            val request = authorized("/v1/chunk").post(body).build()
            execute(request) { response -> json.decodeFromString<ChunkReceipt>(response).telegramFileId }
        }

    suspend fun downloadChunk(telegramFileId: String): ByteArray = withContext(Dispatchers.IO) {
        val request = authorized("/v1/chunk?file=$telegramFileId").get().build()
        val response = http.newCall(request).execute()
        response.use {
            if (!it.isSuccessful) throw IOException("chunk_download_failed_${it.code}")
            it.body?.bytes() ?: throw IOException("empty_chunk")
        }
    }

    private fun authorized(path: String): Request.Builder {
        if (baseUrl.isBlank()) throw IOException("worker_url_missing")
        val token = idToken ?: throw IOException("not_signed_in")
        return Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .header("Authorization", "Bearer $token")
    }

    private fun <T> execute(request: Request, parse: (String) -> T): T {
        val response = http.newCall(request).execute()
        response.use {
            val body = it.body?.string().orEmpty()
            if (!it.isSuccessful) throw IOException("worker_${it.code}: ${body.take(200)}")
            return parse(body)
        }
    }
}

/**
 * The relay holds a different index version than the one this write was based on, which means
 * another phone published first. [serverVersion] is the version the relay holds now, or -1 when
 * it did not say.
 */
class IndexConflictException(val serverVersion: Long) : IOException("index_conflict_$serverVersion")
