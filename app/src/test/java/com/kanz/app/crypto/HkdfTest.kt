package com.kanz.app.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HkdfTest {
    /**
     * RFC 5869 case 1 inputs. The expected output was produced by the independent
     * `cryptography` HKDF-SHA256 implementation for the same salt, info and length,
     * because a vector copied from memory once disagreed with it.
     */
    @Test
    fun `rfc5869 case 1 inputs match an independent HKDF`() {
        val ikm = ByteArray(22) { 0x0b }
        val salt = hex("000102030405060708090a0b0c")
        val okm = Hkdf.derive(ikm, salt, "", 42)
        assertEquals(
            "b2a3d45126d31fb6828ef00d76c6d54e9c2bd4785e49c6ad86e327d89d0de9408eeda1cbef2b03f30e05",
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
