package com.kanz.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uploads keep to one document per second per chat instead of firing a whole batch at once. */
class UploadPacerTest {

    private var clock = 0L
    private val sleeps = mutableListOf<Long>()
    private val pacer = UploadPacer(
        intervalMillis = 1_000,
        now = { clock },
        sleep = { wait ->
            sleeps += wait
            clock += wait
        },
    )

    @Test
    fun `the first document goes out immediately`() {
        pacer.awaitSlot()
        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `a fast upload waits out the rest of the second`() {
        pacer.awaitSlot()
        clock += 250
        pacer.awaitSlot()

        assertEquals(listOf(750L), sleeps)
        assertEquals(1_000L, clock)
    }

    @Test
    fun `an upload slower than the interval never waits`() {
        pacer.awaitSlot()
        clock += 4_000
        pacer.awaitSlot()
        clock += 1_200
        pacer.awaitSlot()

        assertTrue(sleeps.isEmpty())
    }

    @Test
    fun `a whole batch is paced, not each photo separately`() {
        // Three single-chunk photos back to back: three documents, two of them held back.
        repeat(3) {
            pacer.awaitSlot()
            clock += 40
        }
        assertEquals(listOf(960L, 960L), sleeps)
        assertEquals(2_040L, clock)
    }
}
