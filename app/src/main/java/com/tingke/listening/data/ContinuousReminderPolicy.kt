package com.tingke.listening.data

/**
 * Presentation window for the continuous-listening threshold live update (v0.6.0).
 *
 * Crossing the threshold should be a one-time nudge, not a permanent badge. The service
 * remembers when the current continuous stretch first crossed the threshold and asks for
 * Live Updates only for [DISPLAY_WINDOW_MS]; afterwards (or when the user opens the app /
 * acknowledges) the notification falls back to the ordinary ongoing status. A new
 * continuous stretch (after a pause/interruption) can trigger again when it crosses the
 * threshold. Pure policy; clocks are supplied by the caller.
 */
object ContinuousReminderPolicy {
    const val DISPLAY_WINDOW_MS = 120_000L

    /**
     * Per-counted-round reminder memory. A short media pause that is still held inside the
     * same 10-second pause-grace round (PauseGracePolicy) must NOT re-arm the threshold
     * reminder when playback resumes: the same continuous stretch may remind only once.
     * Memory is reset only when the round actually closes (after the grace expires) or its
     * counted time falls below the threshold again.
     */
    data class RoundMemory(val startedAtMono: Long?, val acknowledged: Boolean)

    fun nextRoundMemory(
        roundStillOpen: Boolean,
        thresholdReachedForRound: Boolean,
        countingNow: Boolean,
        startedAtMono: Long?,
        acknowledged: Boolean,
        nowMono: Long,
    ): RoundMemory {
        if (!roundStillOpen || !thresholdReachedForRound) return RoundMemory(null, false)
        if (!countingNow) {
            // A pause inside a still-open (grace-held) round counts as handled: do not pop
            // the same threshold reminder again if playback resumes into this same round.
            return RoundMemory(startedAtMono, true)
        }
        if (acknowledged) return RoundMemory(startedAtMono, true)
        return RoundMemory(startedAtMono ?: nowMono, false)
    }

    fun shouldShow(
        thresholdReached: Boolean,
        startedAtMono: Long?,
        acknowledged: Boolean,
        nowMono: Long,
    ): Boolean {
        if (!thresholdReached || acknowledged || startedAtMono == null) return false
        val elapsed = nowMono - startedAtMono
        return elapsed in 0L until DISPLAY_WINDOW_MS
    }
}
