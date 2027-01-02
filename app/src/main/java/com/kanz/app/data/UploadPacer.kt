package com.kanz.app.data

/**
 * Keeps chunk uploads inside Telegram's per-chat pace.
 *
 * The Bot API FAQ asks for no more than one message per second in a single chat and answers 429
 * when that is passed. Every chunk is one document in the vault chat, so a 500 MB video is 32
 * documents and a hundred-photo batch is a hundred: sent back to back, the burst is refused, the
 * item stops, and the chunks already sent stay in Telegram while the photo stays on the phone.
 *
 * One pacer covers a whole upload batch, because the limit is per chat, not per photo.
 */
class UploadPacer(
    private val intervalMillis: Long = DEFAULT_INTERVAL_MILLIS,
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
    private val sleep: (Long) -> Unit = { Thread.sleep(it) },
) {
    private var lastSentAt: Long? = null

    /** Blocks until the next document may go out. The first one goes out at once. */
    fun awaitSlot() {
        val previous = lastSentAt
        if (previous != null) {
            val wait = intervalMillis - (now() - previous)
            if (wait > 0) sleep(wait)
        }
        lastSentAt = now()
    }

    companion object {
        /** One message per second per chat, from the Bot API FAQ. */
        const val DEFAULT_INTERVAL_MILLIS = 1_000L
    }
}
