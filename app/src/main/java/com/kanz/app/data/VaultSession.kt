package com.kanz.app.data

import android.content.Context
import com.kanz.app.crypto.DeviceKeyStore
import com.kanz.app.crypto.KeyWrappers
import com.kanz.app.crypto.RecoveryPhrase
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.net.WorkerClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Holds the unlocked master key for this run, seals it on disk between runs, and publishes
 * the two wrapped copies to the Worker so a new phone can recover it.
 */
class VaultSession(private val context: Context) {
    private val deviceKeyStore = DeviceKeyStore()
    private val masterKeyFile = File(context.filesDir, "master.bin")
    private val indexFile = File(context.filesDir, "index.bin")
    private val indexVersionFile = File(context.filesDir, "index.version")

    @Volatile
    var masterKey: ByteArray? = null
        private set

    /** The encrypted library index, decrypted in memory while the vault is open. */
    @Volatile
    var index: VaultIndex = VaultIndex()
        private set

    /** The version of [index] on the relay, so a write never lands on top of another phone's. */
    @Volatile
    var indexVersion: Long = 0L
        private set

    @Volatile
    var uploadedBytes: Long = 0L
        private set

    val isUnlocked: Boolean get() = masterKey != null

    fun wordlist(): List<String> {
        val text = context.assets.open("bip39-english.txt").bufferedReader().use { it.readText() }
        return RecoveryPhrase.loadWordlist(text)
    }

    /** Creates the master key, wraps it with both secrets, uploads the wrappers, seals it locally. */
    suspend fun createVault(
        master: ByteArray,
        passphrase: CharArray,
        recoveryWords: List<String>,
        client: WorkerClient,
    ): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            val wrapped = KeyWrappers.create(master, passphrase, recoveryWords)
            client.putWrappedKey(KeyWrappers.encode(wrapped))
            val sealed = deviceKeyStore.seal(master)
            withContext(Dispatchers.IO) { masterKeyFile.writeBytes(sealed) }
            masterKey = master
        }
    }

    /** Rebuilds the master key from the Worker copy using the passphrase. */
    suspend fun unlockWithPassphrase(passphrase: CharArray, client: WorkerClient): Result<Unit> =
        withContext(Dispatchers.Default) {
            runCatching {
                val blob = client.getWrappedKey() ?: error("no_wrapped_key")
                val wrapped = KeyWrappers.decode(blob)
                val master = KeyWrappers.openWithPassphrase(wrapped, passphrase) ?: error("wrong_passphrase")
                val sealed = deviceKeyStore.seal(master)
                withContext(Dispatchers.IO) { masterKeyFile.writeBytes(sealed) }
                masterKey = master
            }
        }

    /** Restores from the recovery phrase when the passphrase is gone. */
    suspend fun unlockWithRecovery(words: List<String>, client: WorkerClient): Result<Unit> =
        withContext(Dispatchers.Default) {
            runCatching {
                val blob = client.getWrappedKey() ?: error("no_wrapped_key")
                val wrapped = KeyWrappers.decode(blob)
                val master = KeyWrappers.openWithRecovery(wrapped, words) ?: error("wrong_phrase")
                val sealed = deviceKeyStore.seal(master)
                withContext(Dispatchers.IO) { masterKeyFile.writeBytes(sealed) }
                masterKey = master
            }
        }

    /** Reads the master key sealed on this device, for the next app start. */
    fun unlockFromDevice(): Boolean {
        if (!masterKeyFile.exists()) return false
        return runCatching {
            masterKey = deviceKeyStore.open(masterKeyFile.readBytes())
            true
        }.getOrDefault(false)
    }

    /** Reads the index sealed on this phone, so the library knows what is in the vault offline. */
    fun loadIndexFromDisk(): Boolean = runCatching {
        val master = masterKey ?: return false
        if (!indexFile.exists()) return false
        index = IndexCodec.decode(deviceKeyStore.open(indexFile.readBytes()), master)
        indexVersion = if (indexVersionFile.exists()) indexVersionFile.readText().toLongOrNull() ?: 0L else 0L
        uploadedBytes = index.entries.sumOf { it.sizeBytes }
        true
    }.getOrDefault(false)

    private fun saveIndexLocally() {
        val master = masterKey ?: return
        runCatching {
            indexFile.writeBytes(deviceKeyStore.seal(IndexCodec.encode(index, master)))
            indexVersionFile.writeText(indexVersion.toString())
        }
    }

    suspend fun loadIndex(client: WorkerClient): Result<Unit> = runCatching {
        val master = masterKey ?: error("locked")
        val blob = client.getIndex()
        index = if (blob == null) VaultIndex() else IndexCodec.decode(blob.bytes, master)
        indexVersion = blob?.version ?: 0L
        uploadedBytes = index.entries.sumOf { it.sizeBytes }
        saveIndexLocally()
    }

    /**
     * Publishes the index with the version it was built on. When another phone published first
     * the relay answers 409, so this reloads that copy, merges this phone's entries into it and
     * retries once; a second conflict fails the save instead of dropping the other phone's entry.
     */
    suspend fun saveIndex(client: WorkerClient): Result<Unit> = runCatching {
        val master = masterKey ?: error("locked")
        val published = indexSync(client, master).publish(index, indexVersion).getOrThrow()
        index = published.index
        indexVersion = published.version
        saveIndexLocally()
    }

    private fun indexSync(client: WorkerClient, master: ByteArray): IndexSync = IndexSync(
        encode = { value -> IndexCodec.encode(value, master) },
        decode = { blob -> IndexCodec.decode(blob, master) },
        remote = object : IndexSync.Remote {
            override suspend fun fetch(): IndexSync.RemoteIndex? =
                client.getIndex()?.let { IndexSync.RemoteIndex(it.bytes, it.version) }

            override suspend fun publish(blob: ByteArray, version: Long): Long = client.putIndex(blob, version)
        },
    )

    /** Encrypts and uploads every item, then publishes the index once at the end. */
    suspend fun uploadAll(
        photos: List<PhotoItem>,
        client: WorkerClient,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<Int> = runCatching {
        val master = masterKey ?: error("locked")
        val uploader = Uploader(context)
        var done = 0
        withContext(Dispatchers.IO) {
            for (photo in photos) {
                val result = uploader.upload(photo, master, client)
                result.getOrNull()?.let { entry ->
                    index = IndexCodec.add(index, entry)
                    uploadedBytes += entry.sizeBytes
                    done++
                    onProgress(done, photos.size)
                }
            }
            saveIndex(client).getOrThrow()
        }
        done
    }

    /** Downloads and decrypts everything the index knows about. */
    suspend fun restoreAll(
        client: WorkerClient,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Result<Int> = runCatching {
        val master = masterKey ?: error("locked")
        val restorer = Restorer(context)
        var done = 0
        withContext(Dispatchers.IO) {
            for (entry in index.entries) {
                if (restorer.restore(entry, master, client).getOrDefault(false)) done++
                onProgress(done, index.entries.size)
            }
        }
        done
    }

    fun forgetDeviceCopy() {
        masterKeyFile.delete()
        deviceKeyStore.clear()
        masterKey = null
    }
}
