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
        val master = randomKey()
        val salt = ByteArray(16) { 7 }
        assertFalse(Hkdf.derive(master, salt, "kanz-file-v1").contentEquals(Hkdf.derive(master, ByteArray(0), "kanz-meta-v1")))
    }

    @Test
    fun `same salt and purpose reproduce the same key`() {
        val master = randomKey()
        val salt = ByteArray(16) { 3 }
        assertArrayEquals(Hkdf.derive(master, salt, "kanz-file-v1"), Hkdf.derive(master, salt, "kanz-file-v1"))
    }

    private fun randomKey() = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }

    private fun hex(value: String) = ByteArray(value.length / 2) { index ->
        value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}
