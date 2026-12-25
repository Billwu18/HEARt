package com.tingke.listening.data

/**
 * Short-pause continuity rule for listening rounds.
 *
 * When a counted stretch goes from COUNTING to MEDIA_PAUSED, its open
 * [ListeningSession] is held instead of being closed immediately. If playback
 * reaches COUNTING again before the grace expires, the same session continues
 * (the paused seconds are never added to countedMs because attribution only
 * happens for COUNTING intervals). If the pause lasts at least [GRACE_MS], the
 * held session is closed at its pause start and a later COUNTING opens a new one.
 *
 * MEDIA_PAUSED → IDLE_HEADPHONES is the estimator's one-sample resume
 * confirmation path (two positive observations are required before COUNTING);
 * IDLE_HEADPHONES is therefore kept while the hold is still within the grace.
 */
object PauseGracePolicy {
    const val GRACE_MS: Long = 10_000L

    /** A pause grace starts only on a real COUNTING → MEDIA_PAUSED boundary. */
    fun startsHold(previous: EstimateStatus?, newStatus: EstimateStatus): Boolean =
        previous == EstimateStatus.COUNTING && newStatus == EstimateStatus.MEDIA_PAUSED

    /**
     * Whether the already-open session must stay open for this observation.
     *
     * @param holdActive true while a COUNTING→MEDIA_PAUSED hold has not been
     *   ended by confirmation, expiry, or another non-pause status.
     * @param startedMono monotonic time the pause was first observed.
     * @param nowMono current monotonic observation time.
     * @param previous status at the previous observation.
     * @param newStatus newly classified status.
     */
    fun shouldHoldSession(
        holdActive: Boolean,
        startedMono: Long,
        nowMono: Long,
        previous: EstimateStatus?,
        newStatus: EstimateStatus,
    ): Boolean {
        if (!holdActive || startedMono <= 0L) return false
        if (newStatus == EstimateStatus.COUNTING) return true
        val elapsedMs = (nowMono - startedMono).coerceAtLeast(0L)
        if (elapsedMs >= GRACE_MS) return false
        // A resumed playback can briefly be IDLE_HEADPHONES while waiting for
        // the second positive observation; it still belongs to the same round.
        return newStatus == EstimateStatus.MEDIA_PAUSED || newStatus == EstimateStatus.IDLE_HEADPHONES
    }
}
