package com.tingke.listening

import com.tingke.listening.data.HeadsetPromptPolicy
import com.tingke.listening.data.ExportCodec
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.StateJson
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadsetPromptPolicyTest {

    private val base = PersistedState(trackingEnabled = true, statsPaused = true, headsetPromptEnabled = true)

    @Test
    fun pausedTrackingPromptsOnlyWithPermissionNotificationAndConnectedHeadset() {
        assertTrue(HeadsetPromptPolicy.shouldPrompt(base, notificationsVisible = true, bluetoothPermissionGranted = true, headsetConnected = true))
        assertFalse(HeadsetPromptPolicy.shouldPrompt(base, notificationsVisible = false, bluetoothPermissionGranted = true, headsetConnected = true))
        assertFalse(HeadsetPromptPolicy.shouldPrompt(base, notificationsVisible = true, bluetoothPermissionGranted = false, headsetConnected = true))
        assertFalse(HeadsetPromptPolicy.shouldPrompt(base, notificationsVisible = true, bluetoothPermissionGranted = true, headsetConnected = false))
        assertFalse(HeadsetPromptPolicy.shouldPrompt(base.copy(headsetPromptEnabled = false), notificationsVisible = true, bluetoothPermissionGranted = true, headsetConnected = true))
        assertFalse(HeadsetPromptPolicy.shouldPrompt(base.copy(trackingEnabled = false), notificationsVisible = true, bluetoothPermissionGranted = true, headsetConnected = true))
    }

    @Test
    fun pausedTrackingIsNeverSilentlyResumed() {
        assertFalse(HeadsetPromptPolicy.canSilentlyResume(base, notificationsVisible = true, bluetoothPermissionGranted = true))
    }

    @Test
    fun activeTrackingMaySilentlyRecoverButNeedsNotificationAndPermission() {
        val active = base.copy(statsPaused = false, headsetPromptEnabled = false)
        assertTrue(HeadsetPromptPolicy.canSilentlyResume(active, notificationsVisible = true, bluetoothPermissionGranted = true))
        assertFalse(HeadsetPromptPolicy.canSilentlyResume(active, notificationsVisible = false, bluetoothPermissionGranted = true))
        assertFalse(HeadsetPromptPolicy.canSilentlyResume(active, notificationsVisible = true, bluetoothPermissionGranted = false))
        assertFalse(HeadsetPromptPolicy.canSilentlyResume(active.copy(trackingEnabled = false), notificationsVisible = true, bluetoothPermissionGranted = true))
        assertFalse(HeadsetPromptPolicy.shouldPrompt(active, notificationsVisible = true, bluetoothPermissionGranted = true, headsetConnected = true))
    }

    @Test
    fun headsetPromptPreferenceSurvivesStateBackupAndImport() {
        val state = PersistedState(trackingEnabled = true, statsPaused = true, headsetPromptEnabled = true)
        assertTrue(StateJson.decode(StateJson.encode(state))!!.headsetPromptEnabled)
        val payload = ExportCodec.parse(ExportCodec.build(state, 1798000000000L))!!
        assertTrue(payload.headsetPromptEnabled)
        assertTrue(ExportCodec.applyImport(PersistedState(), payload).headsetPromptEnabled)
        val old = PersistedState()
        assertFalse(StateJson.decode(StateJson.encode(old))!!.headsetPromptEnabled)
    }
}
