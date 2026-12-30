package com.kanz.app.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HkdfTest {
    @Test
    fun `rfc5869 test case 1`() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val okm = Hkdf.derive(ikm, salt, "", 42)
        assertEquals(
            "3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf34007208d5b887185865",
            okm.joinToString("") { "%02x".format(it) },
        )
    }

    @Test
    fun `purpose separation gives different keys`() {
        val master = VaultCrypto.newMasterKey()
        val file = VaultCrypto.fileKey(master, VaultCrypto.newSalt())
        val meta = VaultCrypto.metadataKey(master)
        assertFalse(file.contentEquals(meta))
    }

    @Test
    fun `same salt and purpose reproduce the same key`() {
        val master = VaultCrypto.newMasterKey()
        val salt = VaultCrypto.newSalt()
        assertArrayEquals(VaultCrypto.fileKey(master, salt), VaultCrypto.fileKey(master, salt))
    }

    private fun hex(value: String) = ByteArray(value.length / 2) { index ->
        value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}
