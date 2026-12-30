package com.kanz.app.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecoveryPhraseTest {
    private val wordlist: List<String> by lazy {
        val stream = javaClass.classLoader!!.getResourceAsStream("bip39-english.txt")
            ?: error("bip39-english.txt missing from test resources")
        RecoveryPhrase.loadWordlist(stream.bufferedReader().readText())
    }

    private fun randomKey() = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }

    @Test
    fun `all zero entropy encodes to the standard phrase`() {
        val words = RecoveryPhrase.encode(ByteArray(32), wordlist)
        assertEquals(24, words.size)
        // BIP39 test vector: 256 bits of zero, checksum 0x66.
        assertEquals("abandon", words.first())
        assertEquals("art", words.last())
    }

    @Test
    fun `a random key round trips`() {
        val master = randomKey()
        val words = RecoveryPhrase.encode(master, wordlist)
        val decoded = RecoveryPhrase.decode(words, wordlist)
        assertArrayEquals(master, decoded)
    }

    @Test
    fun `a swapped word is rejected`() {
        val master = randomKey()
        val words = RecoveryPhrase.encode(master, wordlist).toMutableList()
        words[5] = if (words[5] == "zoo") "zone" else "zoo"
        assertNull(RecoveryPhrase.decode(words, wordlist))
    }

    @Test
    fun `a wrong word count is rejected`() {
        val master = randomKey()
        val words = RecoveryPhrase.encode(master, wordlist).dropLast(1)
        assertNull(RecoveryPhrase.decode(words, wordlist))
    }
}
