package com.tingke.listening

import android.media.AudioManager
import com.tingke.listening.data.PauseInvitePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseInvitePolicyTest {

    private fun offer(
        on: Boolean = true,
        dismissed: Boolean = false,
        blocked: Boolean = false,
        counted: Long = 10 * 60_000L,
        idle: Long = 30_000L,
        cooldown: Boolean = false,
    ) = PauseInvitePolicy.shouldOffer(on, dismissed, blocked, counted, idle, cooldown)

    @Test
    fun requiresMeaningfulStretchOfAtLeastTenMinutes() {
        assertFalse(offer(counted = 9 * 60_000L + 59_999L))
        assertTrue(offer(counted = 10 * 60_000L))
        assertTrue(offer(counted = 35 * 60_000L))
    }

    @Test
    fun waitsTenSecondsAfterPauseThenExpiresAfterNinetySeconds() {
        assertFalse(offer(idle = 0L))
        assertFalse(offer(idle = 9_999L))
        assertTrue(offer(idle = 10_000L))
        assertTrue(offer(idle = 30_000L))
        assertTrue(offer(idle = 89_999L))
        assertTrue(offer(idle = 90_000L))
        assertFalse(offer(idle = 90_001L))
        assertFalse(offer(idle = 6 * 3_600_000L))
    }

    @Test
    fun cooldownAndSwitchAndDismissalSuppress() {
        assertFalse(offer(on = false))
        assertFalse(offer(cooldown = true))
        assertFalse(offer(dismissed = true))
        assertTrue(offer())
    }

    @Test
    fun communicationModeSuppressesTheWholePause() {
        assertFalse(offer(blocked = true))
        assertFalse(offer(blocked = true, idle = 30_000L, cooldown = false))
    }

    @Test
    fun communicationModeIsRecognisedForSystemAudioModes() {
        assertTrue(PauseInvitePolicy.isInCommunicationMode(AudioManager.MODE_IN_CALL))
        assertTrue(PauseInvitePolicy.isInCommunicationMode(AudioManager.MODE_IN_COMMUNICATION))
        assertTrue(PauseInvitePolicy.isInCommunicationMode(AudioManager.MODE_CALL_SCREENING))
        assertFalse(PauseInvitePolicy.isInCommunicationMode(AudioManager.MODE_NORMAL))
        assertFalse(PauseInvitePolicy.isInCommunicationMode(AudioManager.MODE_RINGTONE))
    }
}
