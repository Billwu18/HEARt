package com.tingke.listening.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioManager.AudioPlaybackCallback
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.SdkSuppress
import androidx.test.rule.GrantPermissionRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.core.app.NotificationManagerCompat
import com.tingke.listening.data.TingkeStore
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class TrackingServiceLifecycleTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @get:Rule
    val notificationPermission: GrantPermissionRule =
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @Test
    fun audioManagerCallbacksCanBeRegisteredAndRemovedRepeatedly() {
        val manager = context.getSystemService(AudioManager::class.java)
        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = Unit
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = Unit
        }
        val playbackCallback = object : AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) = Unit
        }
        val handler = Handler(Looper.getMainLooper())
        manager.registerAudioDeviceCallback(deviceCallback, handler)
        manager.registerAudioPlaybackCallback(playbackCallback, handler)
        try {
            assertNotNull(manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
            assertNotNull(manager.activePlaybackConfigurations)
        } finally {
            manager.unregisterAudioDeviceCallback(deviceCallback)
            manager.unregisterAudioPlaybackCallback(playbackCallback)
        }
    }

    @Test
    fun delayedSystemResumeCannotClearManualPause() {
        TingkeStore.init(context)
        val before = TingkeStore.state.value
        try {
            TingkeStore.update { it.copy(trackingEnabled = true, statsPaused = true) }
            assertTrue(TingkeStore.flush(2_000L))
            context.startForegroundService(Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_SYSTEM_RESUME))
            waitUntil(3_000L) { TrackingRuntime.status.value == null }
            assertTrue(TingkeStore.state.value.statsPaused)
        } finally {
            TingkeStore.update { before }
            TingkeStore.flush(2_000L)
        }
    }

    @Test
    fun explicitPauseStopsForegroundTrackerAndPreservesSingleSessionInvariant() {
        assumeTrue(NotificationManagerCompat.from(context).areNotificationsEnabled())
        TingkeStore.init(context)
        val before = TingkeStore.state.value
        try {
            TingkeStore.update { it.copy(trackingEnabled = true, statsPaused = false) }
            assertTrue(TingkeStore.flush(2_000L))
            TrackingService.start(context)
            waitUntil(5_000L) { TrackingRuntime.status.value != null }

            context.startService(
                Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_PAUSE),
            )
            waitUntil(5_000L) { TingkeStore.state.value.statsPaused && TrackingRuntime.status.value == null }
            assertTrue(TingkeStore.state.value.sessions.count { it.endMs == null } <= 1)
        } finally {
            context.startService(
                Intent(context, TrackingService::class.java).setAction(TrackingService.ACTION_PAUSE),
            )
            waitUntil(3_000L) { TrackingRuntime.status.value == null }
            TingkeStore.update { before }
            TingkeStore.flush(2_000L)
        }
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return
            SystemClock.sleep(50L)
        }
        org.junit.Assert.assertTrue("Condition was not met within ${timeoutMs}ms", condition())
    }
}
