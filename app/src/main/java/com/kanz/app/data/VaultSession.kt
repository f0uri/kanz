package com.kanz.app.data

import android.content.Context
import com.kanz.app.crypto.DeviceKeyStore
import com.kanz.app.crypto.KeyWrappers
import com.kanz.app.crypto.RecoveryPhrase
import com.kanz.app.crypto.VaultCrypto
import com.kanz.app.net.WorkerClient
import java.io.File

/**
 * Holds the unlocked master key for this run, seals it on disk between runs, and publishes
 * the two wrapped copies to the Worker so a new phone can recover it.
 */
class VaultSession(private val context: Context) {
    private val deviceKeyStore = DeviceKeyStore()
    private val masterKeyFile = File(context.filesDir, "master.bin")

    @Volatile
    var masterKey: ByteArray? = null
        private set

    val isUnlocked: Boolean get() = masterKey != null

    fun wordlist(): List<String> {
        val text = context.assets.open("bip39-english.txt").bufferedReader().use { it.readText() }
        return RecoveryPhrase.loadWordlist(text)
    }

    /** Creates the master key, wraps it with both secrets, uploads the wrappers, seals it locally. */
    suspend fun createVault(
        passphrase: CharArray,
        recoveryWords: List<String>,
        client: WorkerClient,
    ): Result<Unit> = runCatching {
        val master = VaultCrypto.newMasterKey()
        val wrapped = KeyWrappers.create(master, passphrase, recoveryWords)
        client.putWrappedKey(KeyWrappers.encode(wrapped))
        masterKeyFile.writeBytes(deviceKeyStore.seal(master))
        masterKey = master
    }

    /** Rebuilds the master key from the Worker copy using the passphrase. */
    suspend fun unlockWithPassphrase(passphrase: CharArray, client: WorkerClient): Result<Unit> = runCatching {
        val blob = client.getWrappedKey() ?: error("no_wrapped_key")
        val wrapped = KeyWrappers.decode(blob)
        val master = KeyWrappers.openWithPassphrase(wrapped, passphrase) ?: error("wrong_passphrase")
        masterKeyFile.writeBytes(deviceKeyStore.seal(master))
        masterKey = master
    }

    /** Restores from the recovery phrase when the passphrase is gone. */
    suspend fun unlockWithRecovery(words: List<String>, client: WorkerClient): Result<Unit> = runCatching {
        val blob = client.getWrappedKey() ?: error("no_wrapped_key")
        val wrapped = KeyWrappers.decode(blob)
        val master = KeyWrappers.openWithRecovery(wrapped, words) ?: error("wrong_phrase")
        masterKeyFile.writeBytes(deviceKeyStore.seal(master))
        masterKey = master
    }

    /** Reads the master key sealed on this device, for the next app start. */
    fun unlockFromDevice(): Boolean {
        if (!masterKeyFile.exists()) return false
        return runCatching {
            masterKey = deviceKeyStore.open(masterKeyFile.readBytes())
            true
        }.getOrDefault(false)
    }

    fun forgetDeviceCopy() {
        masterKeyFile.delete()
        deviceKeyStore.clear()
        masterKey = null
    }
}
