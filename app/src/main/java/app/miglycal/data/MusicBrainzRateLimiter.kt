package app.miglycal.data

/**
 * Serialises MusicBrainz requests and spaces their start times by at least 1.1 seconds.
 * Call from Dispatchers.IO; sleeping must never happen on the UI thread.
 */
object MusicBrainzRateLimiter {
    private val lock = Any()
    private var lastRequestAtMs = 0L

    fun awaitSlot() {
        synchronized(lock) {
            val now = System.nanoTime() / 1_000_000L
            val waitMs = 1_100L - (now - lastRequestAtMs)
            if (waitMs > 0L) Thread.sleep(waitMs)
            lastRequestAtMs = System.nanoTime() / 1_000_000L
        }
    }
}
