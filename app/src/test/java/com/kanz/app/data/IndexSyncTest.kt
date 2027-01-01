package com.kanz.app.data

import com.kanz.app.net.IndexConflictException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Two phones on one Google account publish the same index. When the second write is based on
 * a stale version the relay answers 409; the sync must keep both phones' entries, not replace.
 */
class IndexSyncTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val encode: (VaultIndex) -> ByteArray = { json.encodeToString(VaultIndex.serializer(), it).toByteArray() }
    private val decode: (ByteArray) -> VaultIndex = { json.decodeFromString(VaultIndex.serializer(), it.decodeToString()) }

    /** The relay as the Worker keeps it: one blob and one version, with an optional rival write. */
    private class FakeRelay(
        private val codec: (VaultIndex) -> ByteArray,
        stored: VaultIndex? = null,
        storedVersion: Long = 0L,
        private val rival: VaultIndex? = null,
    ) : IndexSync.Remote {
        private var value: ByteArray? = stored?.let(codec)
        private var version: Long = storedVersion
        var puts = 0
            private set
        val putVersions = mutableListOf<Long>()

        override suspend fun fetch(): IndexSync.RemoteIndex? =
            value?.let { IndexSync.RemoteIndex(it, version) }

        override suspend fun publish(blob: ByteArray, version: Long): Long {
            puts++
            putVersions += version
            // Another phone publishes between this phone's read and its write.
            if (rival != null && puts == 1) {
                value = codec(rival)
                this.version += 1
            }
            if (version != this.version) throw IndexConflictException(this.version)
            value = blob
            this.version += 1
            return this.version
        }
    }

    @Test
    fun `a write with the current version is published as is`() = runBlocking {
        val local = VaultIndex(entries = listOf(entry("a")))
        val relay = FakeRelay(encode, stored = VaultIndex(), storedVersion = 0)
        val published = IndexSync(encode, decode, relay).publish(local, baseVersion = 0).getOrThrow()

        assertEquals(1L, published.version)
        assertEquals(listOf(0L), relay.putVersions)
        assertEquals(listOf("a"), published.index.entries.map { it.fileId })
        assertTrue(!published.merged)
    }

    @Test
    fun `a 409 keeps the other phone's entry and retries once`() = runBlocking {
        val local = VaultIndex(entries = listOf(entry("mine")))
        val otherPhone = VaultIndex(entries = listOf(entry("theirs")))
        val relay = FakeRelay(encode, stored = VaultIndex(), storedVersion = 0, rival = otherPhone)

        val published = IndexSync(encode, decode, relay).publish(local, baseVersion = 0).getOrThrow()

        assertEquals(2, relay.puts)
        assertEquals(listOf(0L, 1L), relay.putVersions)
        assertEquals(setOf("mine", "theirs"), published.index.entries.map { it.fileId }.toSet())
        assertEquals(2L, published.version)
        assertTrue(published.merged)
    }

    @Test
    fun `merging replaces an entry by fileId instead of duplicating it`() = runBlocking {
        val local = VaultIndex(entries = listOf(entry("same", name = "renamed.jpg")))
        val otherPhone = VaultIndex(entries = listOf(entry("same", name = "old.jpg"), entry("theirs")))
        val relay = FakeRelay(encode, stored = VaultIndex(), storedVersion = 0, rival = otherPhone)

        val published = IndexSync(encode, decode, relay).publish(local, baseVersion = 0).getOrThrow()

        val byId = published.index.entries.associateBy { it.fileId }
        assertEquals(2, published.index.entries.size)
        assertEquals("renamed.jpg", byId.getValue("same").displayName)
    }

    @Test
    fun `a second conflict is reported and nothing is published`() = runBlocking {
        val local = VaultIndex(entries = listOf(entry("mine")))
        val otherPhone = VaultIndex(entries = listOf(entry("theirs")))
        val relay = object : IndexSync.Remote {
            var puts = 0
            override suspend fun fetch(): IndexSync.RemoteIndex =
                IndexSync.RemoteIndex(encode(otherPhone), 7L)
            override suspend fun publish(blob: ByteArray, version: Long): Long {
                puts++
                throw IndexConflictException(7L)
            }
        }

        val result = IndexSync(encode, decode, relay).publish(local, baseVersion = 0)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IndexConflictException)
        assertEquals(2, relay.puts)
    }

    @Test
    fun `an index that vanished on the relay is written again from this phone`() = runBlocking {
        val local = VaultIndex(entries = listOf(entry("mine")))
        val relay = object : IndexSync.Remote {
            var puts = 0
            override suspend fun fetch(): IndexSync.RemoteIndex? = null
            override suspend fun publish(blob: ByteArray, version: Long): Long {
                puts++
                if (puts == 1) throw IndexConflictException(0L)
                assertEquals(0L, version)
                return 1L
            }
        }

        val published = IndexSync(encode, decode, relay).publish(local, baseVersion = 3).getOrThrow()

        assertEquals(listOf("mine"), published.index.entries.map { it.fileId })
        assertEquals(1L, published.version)
        assertTrue(published.merged)
    }

    private fun entry(fileId: String, name: String = "$fileId.jpg") = IndexEntry(
        fileId = fileId,
        displayName = name,
        mimeType = "image/jpeg",
        sizeBytes = 1024,
        takenAt = 1_700_000_000_000,
        salt = "c2FsdA==",
        chunks = listOf("tg-$fileId-0"),
        uploadedAt = 1_700_000_000_001,
    )
}
