package com.kanz.app.data

import com.kanz.app.net.IndexConflictException

/**
 * Publishes the library index to the relay with the version it was built on.
 *
 * The same Google account can be open on more than one phone, and each phone holds its own
 * copy of the index. A plain overwrite drops the other phone's entries: its chunks stay in
 * storage, paid for and unreachable, and nothing notices. The relay therefore keeps a counter
 * beside the index and rejects a write whose version is stale. On that rejection this class
 * reloads the relay copy, adds every local entry on top of it (IndexCodec.add replaces by
 * fileId) and retries once. A second rejection is reported as a failure rather than hidden.
 */
class IndexSync(
    private val encode: (VaultIndex) -> ByteArray,
    private val decode: (ByteArray) -> VaultIndex,
    private val remote: Remote,
) {

    /** What the relay offers: the stored bytes and the version a write must match. */
    interface Remote {
        suspend fun fetch(): RemoteIndex?
        /** Publishes over [version] and returns the new version, or throws [IndexConflictException]. */
        suspend fun publish(blob: ByteArray, version: Long): Long
    }

    data class RemoteIndex(val blob: ByteArray, val version: Long)

    /** [index] is the copy now stored on the relay; [merged] says another phone's entries were kept. */
    data class Published(val index: VaultIndex, val version: Long, val merged: Boolean)

    suspend fun publish(local: VaultIndex, baseVersion: Long): Result<Published> {
        var index = local
        var version = baseVersion
        var merged = false
        while (true) {
            try {
                val published = remote.publish(encode(index), version)
                return Result.success(Published(index, published, merged))
            } catch (conflict: IndexConflictException) {
                if (merged) return Result.failure(conflict)
                merged = true
                val stored = remote.fetch()
                index = if (stored == null) index else merge(decode(stored.blob), index)
                version = stored?.version ?: 0L
            }
        }
    }

    private fun merge(stored: VaultIndex, local: VaultIndex): VaultIndex =
        local.entries.fold(stored) { index, entry -> IndexCodec.add(index, entry) }
}
