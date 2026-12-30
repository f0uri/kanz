package com.kanz.app.crypto

import com.google.crypto.tink.Aead
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingKey
import com.google.crypto.tink.streamingaead.AesGcmHkdfStreamingParameters
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import com.google.crypto.tink.subtle.XChaCha20Poly1305
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2KtResult
import com.lambdapioneer.argon2kt.Argon2Mode
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom

/**
 * The vault's cryptography. Nothing here is home-made: media uses Tink's AES-256-GCM-HKDF
 * streaming AEAD (1 MiB segments, segment-bound against truncation and reordering), small
 * records use XChaCha20-Poly1305 with random 192-bit nonces, and the passphrase and the
 * recovery phrase become keys through Argon2id.
 *
 * Key hierarchy:
 *   master key (32 random bytes, born on the device)
 *     +-- per-file key      HKDF(master, salt = file salt, info = "kanz-file-v1")
 *     +-- metadata key      HKDF(master, salt = empty, info = "kanz-meta-v1")
 *     +-- index key         HKDF(master, salt = empty, info = "kanz-index-v1")
 *   master key is stored wrapped twice: by the passphrase key (Argon2id) and by the
 *   recovery-phrase key (Argon2id). Both wrappers live in the Worker, never the key itself.
 */
object VaultCrypto {
    const val ARGON2_ITERATIONS = 3
    const val ARGON2_MEMORY_KIB = 64 * 1024
    const val ARGON2_PARALLELISM = 1
    private const val ARGON2_HASH_LEN = 32
    private const val SALT_BYTES = 16
    const val MASTER_KEY_BYTES = 32
    private const val SEGMENT_BYTES = 1024 * 1024

    private val random = SecureRandom()

    init {
        AeadConfig.register()
        StreamingAeadConfig.register()
    }

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    fun newMasterKey(): ByteArray = randomBytes(MASTER_KEY_BYTES)

    /** Argon2id over a passphrase or a recovery phrase. Salt must be stored with the wrapper. */
    fun deriveFromSecret(secret: CharArray, salt: ByteArray): ByteArray {
        val result: Argon2KtResult = Argon2Kt().hash(
            mode = Argon2Mode.ARGON2_ID,
            password = secret.toUtf8(),
            salt = salt,
            tCostInIterations = ARGON2_ITERATIONS,
            mCostInKibibyte = ARGON2_MEMORY_KIB,
            parallelism = ARGON2_PARALLELISM,
            hashLengthInBytes = ARGON2_HASH_LEN,
        )
        return result.rawHashAsByteArray()
    }

    fun newSalt(): ByteArray = randomBytes(SALT_BYTES)

    fun fileKey(masterKey: ByteArray, fileSalt: ByteArray): ByteArray =
        Hkdf.derive(masterKey, fileSalt, "kanz-file-v1")

    fun metadataKey(masterKey: ByteArray): ByteArray =
        Hkdf.derive(masterKey, ByteArray(0), "kanz-meta-v1")

    fun indexKey(masterKey: ByteArray): ByteArray =
        Hkdf.derive(masterKey, ByteArray(0), "kanz-index-v1")

    fun smallAead(key: ByteArray): Aead = XChaCha20Poly1305(key)

    fun seal(key: ByteArray, plaintext: ByteArray, associatedData: ByteArray): ByteArray =
        smallAead(key).encrypt(plaintext, associatedData)

    fun open(key: ByteArray, ciphertext: ByteArray, associatedData: ByteArray): ByteArray =
        smallAead(key).decrypt(ciphertext, associatedData)

    /** Streaming AEAD for media: 1 MiB segments, no key prefix (the key is per file already). */
    fun streamingAead(fileKey: ByteArray): StreamingAead {
        val params = AesGcmHkdfStreamingParameters(
            AesGcmHkdfStreamingParameters.Variant.NO_PREFIX,
            32,
            32,
            SEGMENT_BYTES,
            AesGcmHkdfStreamingParameters.HashType.SHA256,
        )
        return AesGcmHkdfStreamingKey.create(params, fileKey).getPrimitive(StreamingAead::class.java)
    }

    fun encryptStream(fileKey: ByteArray, input: InputStream, output: OutputStream, associatedData: ByteArray) {
        streamingAead(fileKey).newEncryptingStream(output, associatedData).use { enc ->
            input.copyTo(enc, DEFAULT_BUFFER_SIZE * 8)
        }
    }

    fun decryptStream(fileKey: ByteArray, input: InputStream, output: OutputStream, associatedData: ByteArray) {
        streamingAead(fileKey).newDecryptingStream(input, associatedData).use { dec ->
            dec.copyTo(output, DEFAULT_BUFFER_SIZE * 8)
        }
    }

    fun wipe(bytes: ByteArray) = bytes.fill(0)

    private fun CharArray.toUtf8(): ByteArray = String(this).toByteArray(Charsets.UTF_8)
}
