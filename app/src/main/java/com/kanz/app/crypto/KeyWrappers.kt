package com.kanz.app.crypto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the Worker stores: the master key wrapped twice, never the key itself. */
@Serializable
data class WrappedMasterKey(
    val version: Int = 1,
    val passphraseSalt: String,
    val passphraseBlob: String,
    val recoverySalt: String,
    val recoveryBlob: String,
    val createdAt: Long,
)

object KeyWrappers {
    private const val PASSPHRASE_AAD = "kanz-master-passphrase-v1"
    private const val RECOVERY_AAD = "kanz-master-recovery-v1"
    private val json = Json { ignoreUnknownKeys = true }

    fun create(masterKey: ByteArray, passphrase: CharArray, recoveryWords: List<String>): WrappedMasterKey {
        val passphraseSalt = VaultCrypto.newSalt()
        val passphraseKey = VaultCrypto.deriveFromSecret(passphrase, passphraseSalt)
        val passphraseBlob = VaultCrypto.seal(passphraseKey, masterKey, PASSPHRASE_AAD.toByteArray())
        VaultCrypto.wipe(passphraseKey)

        val recoverySalt = VaultCrypto.newSalt()
        val recoveryKey = VaultCrypto.deriveFromSecret(recoveryWords.joinToString(" ").toCharArray(), recoverySalt)
        val recoveryBlob = VaultCrypto.seal(recoveryKey, masterKey, RECOVERY_AAD.toByteArray())
        VaultCrypto.wipe(recoveryKey)

        return WrappedMasterKey(
            passphraseSalt = passphraseSalt.base64(),
            passphraseBlob = passphraseBlob.base64(),
            recoverySalt = recoverySalt.base64(),
            recoveryBlob = recoveryBlob.base64(),
            createdAt = System.currentTimeMillis(),
        )
    }

    fun openWithPassphrase(wrapped: WrappedMasterKey, passphrase: CharArray): ByteArray? = runCatching {
        val salt = wrapped.passphraseSalt.fromBase64()
        val key = VaultCrypto.deriveFromSecret(passphrase, salt)
        val master = VaultCrypto.open(key, wrapped.passphraseBlob.fromBase64(), PASSPHRASE_AAD.toByteArray())
        VaultCrypto.wipe(key)
        master
    }.getOrNull()

    fun openWithRecovery(wrapped: WrappedMasterKey, recoveryWords: List<String>): ByteArray? = runCatching {
        val salt = wrapped.recoverySalt.fromBase64()
        val key = VaultCrypto.deriveFromSecret(recoveryWords.joinToString(" ").toCharArray(), salt)
        val master = VaultCrypto.open(key, wrapped.recoveryBlob.fromBase64(), RECOVERY_AAD.toByteArray())
        VaultCrypto.wipe(key)
        master
    }.getOrNull()

    fun encode(wrapped: WrappedMasterKey): ByteArray = json.encodeToString(WrappedMasterKey.serializer(), wrapped).toByteArray()

    fun decode(bytes: ByteArray): WrappedMasterKey = json.decodeFromString(WrappedMasterKey.serializer(), bytes.decodeToString())

    private fun ByteArray.base64(): String = java.util.Base64.getEncoder().encodeToString(this)
    private fun String.fromBase64(): ByteArray = java.util.Base64.getDecoder().decode(this)
}
