package com.kanz.app.crypto

import java.security.MessageDigest

/**
 * The 24-word recovery phrase, BIP39 style: 256 bits of the master key plus an 8-bit
 * SHA-256 checksum, cut into 24 groups of 11 bits, each group an index into the
 * standard English wordlist. Decoding checks the checksum, so a mistyped word is caught
 * before anything is decrypted.
 */
object RecoveryPhrase {
    const val WORD_COUNT = 24

    fun encode(masterKey: ByteArray, wordlist: List<String>): List<String> {
        require(masterKey.size == 32) { "master key must be 32 bytes" }
        require(wordlist.size == 2048) { "wordlist must hold 2048 words" }
        val checksum = MessageDigest.getInstance("SHA-256").digest(masterKey).first().toInt() and 0xFF
        val bits = StringBuilder(264)
        masterKey.forEach { byte ->
            val value = byte.toInt() and 0xFF
            for (position in 7 downTo 0) bits.append((value shr position) and 1)
        }
        for (position in 7 downTo 0) bits.append((checksum shr position) and 1)
        return (0 until WORD_COUNT).map { word ->
            val start = word * 11
            var index = 0
            for (offset in 0 until 11) index = (index shl 1) or (bits[start + offset] - '0')
            wordlist[index]
        }
    }

    /** Returns the master key when the words and the checksum agree, otherwise null. */
    fun decode(words: List<String>, wordlist: List<String>): ByteArray? {
        if (words.size != WORD_COUNT) return null
        val positions = words.map { word ->
            val index = wordlist.indexOf(word.lowercase())
            if (index < 0) return null
            index
        }
        val bits = StringBuilder(264)
        positions.forEach { index ->
            for (position in 10 downTo 0) bits.append((index shr position) and 1)
        }
        val masterKey = ByteArray(32)
        for (byte in 0 until 32) {
            var value = 0
            for (offset in 0 until 8) value = (value shl 1) or (bits[byte * 8 + offset] - '0')
            masterKey[byte] = value.toByte()
        }
        var checksum = 0
        for (offset in 0 until 8) checksum = (checksum shl 1) or (bits[256 + offset] - '0')
        val expected = MessageDigest.getInstance("SHA-256").digest(masterKey).first().toInt() and 0xFF
        return if (checksum == expected) masterKey else null
    }

    fun loadWordlist(text: String): List<String> {
        val words = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        require(words.size == 2048) { "wordlist must hold 2048 words" }
        return words
    }
}
