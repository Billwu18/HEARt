package com.tingke.listening

import com.tingke.listening.data.AutoStartPolicy
import com.tingke.listening.data.PersistedState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoStartPolicyTest {

    private fun ready() = PersistedState(
        onboardingSeen = true,
        trackingEnabled = true,
        statsPaused = false,
        autoResumeOnBoot = true,
    )

    @Test
    fun onlyStartsAfterOnboardingAndWhenNotPaused() {
        assertTrue(AutoStartPolicy.shouldAutoStart(ready(), notificationsVisible = true))
        assertFalse(AutoStartPolicy.shouldAutoStart(ready().copy(onboardingSeen = false), true))
        assertFalse(AutoStartPolicy.shouldAutoStart(ready().copy(trackingEnabled = false), true))
        assertFalse(AutoStartPolicy.shouldAutoStart(ready().copy(statsPaused = true), true))
    }

    @Test
    fun needsVisibleOngoingNotification() {
        assertFalse(AutoStartPolicy.shouldAutoStart(ready(), notificationsVisible = false))
    }

    @Test
    fun respectsUserSwitch() {
        assertFalse(AutoStartPolicy.shouldAutoStart(ready().copy(autoResumeOnBoot = false), true))
        assertTrue(AutoStartPolicy.shouldAutoStart(ready(), true))
    }
}
