package com.kanz.app.data

import com.kanz.app.crypto.VaultCrypto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One uploaded item as the phone remembers it. Everything here is encrypted before upload. */
@Serializable
data class IndexEntry(
    val fileId: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val takenAt: Long,
    val salt: String,
    val chunks: List<String>,
    val uploadedAt: Long,
)

@Serializable
data class VaultIndex(
    val version: Int = 1,
    val entries: List<IndexEntry> = emptyList(),
)

object IndexCodec {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private const val AAD = "kanz-index-v1"

    fun encode(index: VaultIndex, masterKey: ByteArray): ByteArray {
        val plaintext = json.encodeToString(VaultIndex.serializer(), index).toByteArray()
        val sealed = VaultCrypto.seal(VaultCrypto.indexKey(masterKey), plaintext, AAD.toByteArray())
        return sealed
    }

    fun decode(blob: ByteArray, masterKey: ByteArray): VaultIndex {
        val plaintext = VaultCrypto.open(VaultCrypto.indexKey(masterKey), blob, AAD.toByteArray())
        return json.decodeFromString(VaultIndex.serializer(), plaintext.decodeToString())
    }

    fun add(index: VaultIndex, entry: IndexEntry): VaultIndex =
        index.copy(entries = index.entries.filterNot { it.fileId == entry.fileId } + entry)
}
