package com.tingke.listening.data

/**
 * One observation of the only facts an ordinary Android app can read:
 * which output types exist, whether there is a competing external output,
 * whether the system reports media playback activity, and whether that
 * activity is backed by a confirmed media-usage playback configuration.
 *
 * This is deliberately NOT "wearing detection" and NOT a sound-pressure value.
 */
data class AudioObservation(
    val headphoneKinds: List<HeadphoneKind>,
    val hasCompetingExternalOutput: Boolean,
    val musicActive: Boolean,
    val mediaUsageConfirmed: Boolean,
    /**
     * Whether the system listed ANY playback configuration at this instant.
     * During a track/loop transition the list can briefly be empty while
     * isMusicActive is still true; that is not a negative playback reading.
     */
    val anyPlaybackConfig: Boolean = true,
    /** A call/voice-communication mode makes playback attribution unreliable. */
    val inCommunicationMode: Boolean = false,
    /**
     * Product name of the single headphone route, only when the user enabled name capture
     * (and, for Bluetooth, granted the Nearby devices / BLUETOOTH_CONNECT permission).
     * Never an address, MAC, app name or audio content. Not used by the estimator itself.
     */
    val headphoneName: String? = null,
) {
    val hasHeadphones: Boolean get() = headphoneKinds.isNotEmpty()
    val hasUniqueHeadphoneRoute: Boolean
        get() = headphoneKinds.size == 1 && !hasCompetingExternalOutput
}

/**
 * Pure, conservative status reducer.
 *
 * Rules that protect the "estimate, never overstate" promise:
 *  - Counting starts only after two consecutive positive observations. The first
 *    positive second is intentionally not back-filled.
 *  - Any negative reading (musicActive == false) immediately stops counting;
 *    leftover or late playback callbacks cannot extend a frozen stretch.
 *  - If playback is active but the route is not a single headphone candidate,
 *    it goes to the separate "unconfirmed" bucket, never the main number.
 *  - A user pause (`userPaused`) always wins.
 */
object Estimator {

    fun nextStatus(
        previous: EstimateStatus?,
        observation: AudioObservation,
        positiveStreak: Int,
        userPaused: Boolean = false,
        positiveSampleEligible: Boolean = true,
    ): Pair<EstimateStatus, Int> {
        if (userPaused) return EstimateStatus.USER_PAUSED to 0

        if (observation.inCommunicationMode) return EstimateStatus.AMBIGUOUS to 0

        if (observation.musicActive) {
            // If the system listed configurations, at least one must be media/game usage.
            // An empty list during a track transition is not negative: isMusicActive still leads.
            val mediaUsageOk = observation.mediaUsageConfirmed || !observation.anyPlaybackConfig
            return if (observation.hasUniqueHeadphoneRoute && mediaUsageOk) {
                // Callback-triggered observations may arrive back-to-back. They can
                // refresh the state immediately, but must not satisfy the two-sample
                // confirmation unless the caller confirms enough monotonic time elapsed.
                val streak = if (positiveSampleEligible) positiveStreak + 1 else positiveStreak
                val status = if (previous == EstimateStatus.COUNTING || streak >= 2) {
                    EstimateStatus.COUNTING
                } else {
                    // First positive sample: wait for one more before opening a counted stretch.
                    EstimateStatus.IDLE_HEADPHONES
                }
                status to streak
            } else {
                EstimateStatus.AMBIGUOUS to 0
            }
        }

        // Negative media reading: freeze immediately. If headphones remain after a
        // counted (or just-ambiguous) stretch of playback, record the media pause so
        // the opt-in 30-second invitation can appear once.
        val status = when {
            observation.hasHeadphones &&
                (previous == EstimateStatus.COUNTING ||
                    previous == EstimateStatus.MEDIA_PAUSED ||
                    previous == EstimateStatus.AMBIGUOUS) -> EstimateStatus.MEDIA_PAUSED

            observation.hasHeadphones -> EstimateStatus.IDLE_HEADPHONES
            else -> EstimateStatus.WAITING_FOR_HEADPHONES
        }
        return status to 0
    }
}
