package com.kanz.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** Reads the latest GitHub release so the app can offer the update instead of hiding it. */
class Updater(private val currentVersion: String) {

    @Serializable
    data class Release(val tag_name: String, val assets: List<Asset> = emptyList())
    @Serializable
    data class Asset(val name: String, val browser_download_url: String)

    data class Update(val version: String, val downloadUrl: String)

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(): Update? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = URL("https://api.github.com/repos/f0uri/kanz/releases/latest").openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()
            val release = json.decodeFromString(Release.serializer(), body)
            val version = release.tag_name.removePrefix("apk-v")
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@runCatching null
            if (version != currentVersion) Update(version, apk.browser_download_url) else null
        }.getOrNull()
    }
}
