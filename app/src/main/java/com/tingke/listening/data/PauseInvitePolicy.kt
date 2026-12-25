package com.tingke.listening.data

import android.media.AudioManager

/**
 * Cadence for the optional 30-second pause invitation (v0.6.0, "strict" tier).
 *
 * The invitation is only useful after a meaningful listening stretch, must not chase the
 * user after they have moved on, and must stay quiet while a call / voice chat is active:
 *  - the just-ended counted stretch must be at least 10 minutes;
 *  - v0.14.0: do NOT pop immediately when the music pauses. Wait at least 10 seconds
 *    (brief accidental pauses usually end before that); the offer is then valid until
 *    the pause reaches 90 seconds;
 *  - two offers must be at least 30 minutes apart;
 *  - in a call / voice communication the invitation is suppressed for the whole pause
 *    (no delayed catch-up when the call ends);
 *  - explicitly dismissing it suppresses it for that pause.
 *
 * Pure policy; the service owns the monotonic clocks. This class does not send notifications
 * by itself and does not know anything about the media app.
 */
object PauseInvitePolicy {
    const val MIN_COUNTED_MS = 10 * 60_000L
    const val MIN_PAUSE_WAIT_MS = 10_000L
    const val OFFER_WINDOW_MS = 90_000L
    const val COOLDOWN_MS = 30 * 60_000L

    fun isInCommunicationMode(mode: Int): Boolean =
        mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_CALL_SCREENING

    /**
     * @param pauseInviteOn the user's "暂停后邀请留出 30 秒" switch
     * @param dismissedForPause user tapped "暂不使用" for this pause
     * @param blockedByCommunication a call/voice mode was active at any time during this pause
     * @param countedMsAtPause final counted time of the stretch that ended at this pause
     * @param idleSincePauseMs monotonic time since entering MEDIA_PAUSED
     * @param inCooldown whether another invitation was offered less than 30 minutes ago
     */
    fun shouldOffer(
        pauseInviteOn: Boolean,
        dismissedForPause: Boolean,
        blockedByCommunication: Boolean,
        countedMsAtPause: Long,
        idleSincePauseMs: Long,
        inCooldown: Boolean,
    ): Boolean = pauseInviteOn &&
        !dismissedForPause &&
        !blockedByCommunication &&
        countedMsAtPause >= MIN_COUNTED_MS &&
        idleSincePauseMs in MIN_PAUSE_WAIT_MS..OFFER_WINDOW_MS &&
        !inCooldown
}
