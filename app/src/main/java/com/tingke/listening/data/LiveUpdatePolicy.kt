package com.tingke.listening.data

/**
 * Pure-JVM policy for the experimental Android 16+ Live Updates promotion.
 *
 * Only an active, counted listening stretch that has continuously reached the user's
 * reminder threshold is eligible: the notification then asks the system to promote an
 * "already listened for N minutes" reminder. Below the threshold, and in waiting / paused /
 * ambiguous / invite states, it stays an ordinary ongoing notification. Weekly reminders
 * and every passive background state never request promotion.
 */
object LiveUpdatePolicy {

    fun thresholdMs(thresholdMinutes: Int): Long =
        thresholdMinutes.coerceIn(MIN_LIVE_UPDATE_THRESHOLD_MINUTES, MAX_LIVE_UPDATE_THRESHOLD_MINUTES).toLong() * MINUTE_MS

    fun shouldRequestPromotion(
        liveUpdateEnabled: Boolean,
        status: EstimateStatus?,
        continuousMs: Long,
        thresholdMinutes: Int,
    ): Boolean = liveUpdateEnabled &&
        status == EstimateStatus.COUNTING &&
        continuousMs >= thresholdMs(thresholdMinutes)

    /** Live Updates / POST_PROMOTED_NOTIFICATIONS are public API starting with Android 16 (API 36). */
    fun isSupportedApi(sdkInt: Int): Boolean = sdkInt >= 36

    /**
     * Remaining seconds shown by the 30-second self-reported break countdown.
     * Rounds up (so 29.1 s left reads "30"), clamps at zero, and returns null when no
     * break is active. Used by both the live-update capsule text and the progress bar.
     */
    fun breakRemainingSeconds(nowMono: Long, startedMono: Long?): Int? {
        if (startedMono == null) return null
        val elapsed = (nowMono - startedMono).coerceAtLeast(0L)
        val remainingMs = BREAK_SECONDS * 1_000L - elapsed
        if (remainingMs <= 0L) return 0
        return ((remainingMs + 999L) / 1_000L).toInt().coerceAtMost(BREAK_SECONDS)
    }

    /** v0.15.0: whole minutes left inside the silent 5-minute pre-warning window, else null. */
    const val PREWARN_WINDOW_MS = 5 * 60_000L

    fun prewarningMinutesRemaining(continuousMs: Long, thresholdMinutes: Int): Int? {
        if (continuousMs <= 0L) return null
        val remaining = thresholdMs(thresholdMinutes) - continuousMs
        if (remaining !in 1L..PREWARN_WINDOW_MS) return null
        return (((remaining + 59_999L) / 60_000L).toInt()).coerceAtLeast(1)
    }
}
