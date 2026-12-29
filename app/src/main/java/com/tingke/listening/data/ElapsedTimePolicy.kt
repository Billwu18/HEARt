package com.tingke.listening.data

/**
 * Converts monotonic clock samples into a bounded elapsed interval.
 *
 * Wall-clock timestamps are intentionally not accepted here: changing the device
 * clock or timezone must not create or erase elapsed listening time.
 */
object ElapsedTimePolicy {
    fun deltaOrZero(previousElapsedMs: Long, currentElapsedMs: Long, maxDeltaMs: Long): Long {
        require(maxDeltaMs >= 0L)
        if (currentElapsedMs <= previousElapsedMs) return 0L
        val delta = currentElapsedMs - previousElapsedMs
        return if (delta in 1L..maxDeltaMs) delta else 0L
    }
}
