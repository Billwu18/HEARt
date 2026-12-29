package com.tingke.listening

import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.TrackingResumePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingResumePolicyTest {
    private val active = PersistedState(trackingEnabled = true, statsPaused = false)

    @Test fun onlyPreviouslyActiveUnpausedTrackingCanRecover() {
        assertTrue(TrackingResumePolicy.canResume(active, notificationsVisible = true))
        assertFalse(TrackingResumePolicy.canResume(active.copy(statsPaused = true), true))
        assertFalse(TrackingResumePolicy.canResume(active.copy(trackingEnabled = false), true))
        assertFalse(TrackingResumePolicy.canResume(active, notificationsVisible = false))
        assertFalse(TrackingResumePolicy.canResume(active.copy(autoResumeOnBoot = false, onboardingSeen = true), true, requireBootOptIn = true))
        assertTrue(TrackingResumePolicy.canResume(active.copy(onboardingSeen = true), true, requireBootOptIn = true))
        assertFalse(TrackingResumePolicy.canResume(active.copy(onboardingSeen = false), true, requireBootOptIn = true))
    }

    @Test fun delayedSystemRecoveryCannotOverrideManualPause() {
        val pausedAfterReceiverCheck = active.copy(statsPaused = true)
        assertFalse(TrackingResumePolicy.canResume(pausedAfterReceiverCheck, notificationsVisible = true))
    }
}
