package com.tingke.listening.data

/**
 * v0.17.1 notification arbitration.
 *
 * The tracking service owns exactly one notification slot at a time. Different triggers can
 * overlap in time (for example an armed break while the continuous reminder is still within
 * its window, or a pause invitation after a brief pause). This pure resolver picks a single
 * content kind with an explicit fixed priority so title, actions and Live Update request can
 * never come from two different triggers:
 *
 *   BREAK_ACTIVE > BREAK_ARMED > CONTINUOUS_THRESHOLD > PAUSE_BREAK_INVITE > NONE
 *
 * Promotion is requested only when the system supports Live Updates, the user/system allows
 * promotion, and the current episode has not been dismissed/demoted. When promotion is not
 * allowed the same content is posted as the ordinary ongoing notification (not lost).
 */
enum class LiveUpdateKind { NONE, CONTINUOUS_THRESHOLD, BREAK_ARMED, PAUSE_BREAK_INVITE, BREAK_ACTIVE }

object LiveUpdateArbiter {

    fun resolve(
        breakActive: Boolean,
        armedActive: Boolean,
        continuousActive: Boolean,
        inviteActive: Boolean,
    ): LiveUpdateKind = when {
        breakActive -> LiveUpdateKind.BREAK_ACTIVE
        armedActive -> LiveUpdateKind.BREAK_ARMED
        continuousActive -> LiveUpdateKind.CONTINUOUS_THRESHOLD
        inviteActive -> LiveUpdateKind.PAUSE_BREAK_INVITE
        else -> LiveUpdateKind.NONE
    }

    fun shouldRequestPromotion(
        kind: LiveUpdateKind,
        supportedApi: Boolean,
        allowedByUser: Boolean,
        promotionSuppressed: Boolean = false,
    ): Boolean = kind != LiveUpdateKind.NONE &&
        supportedApi &&
        allowedByUser &&
        !promotionSuppressed

    /**
     * The optional Bluetooth-headset prompt must never compete with the tracking service's
     * own Live Update. Only one promoted notification per app should be requested at a time.
     */
    fun shouldPromoteHeadsetPrompt(
        trackingRunning: Boolean,
        supportedApi: Boolean,
        allowedByUser: Boolean,
    ): Boolean = !trackingRunning && supportedApi && allowedByUser
}
