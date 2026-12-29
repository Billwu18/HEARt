package com.tingke.listening.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tingke.listening.data.AutoStartPolicy
import com.tingke.listening.data.DiagnosticsLog
import com.tingke.listening.data.TingkeStore

/**
 * Optional auto-resume after a reboot or an app update.
 *
 * Android 12+ allows a foreground service to be started from BOOT_COMPLETED /
 * MY_PACKAGE_REPLACED. Android 15 only blocks certain FGS types from BOOT_COMPLETED
 * (dataSync, camera, mediaPlayback, phoneCall, mediaProjection, microphone); the
 * specialUse type used by Tingke is not on that list.
 *
 * This receiver never overrides an explicit pause and never starts without a visible
 * ongoing notification. Any ForegroundServiceStartNotAllowedException is swallowed
 * and only logged; the app then honestly shows "统计中断" when opened.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        DiagnosticsLog.event("boot", "received", action.substringAfterLast('.'))
        val app = context.applicationContext
        TingkeStore.init(app)
        val state = TingkeStore.state.value
        // Re-arm the optional weekly-letter reminder after reboot / app update.
        WeeklyReminder.ensureChannel(app)
        WeeklyReminder.schedule(app, state)

        val notificationsVisible = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED && NotificationManagerCompat.from(app).areNotificationsEnabled()
        if (!AutoStartPolicy.shouldAutoStart(state, notificationsVisible)) {
            DiagnosticsLog.event(
                "boot",
                "auto_start_skipped",
                "tracking=${state.trackingEnabled} paused=${state.statsPaused} notifications=$notificationsVisible",
            )
            return
        }

        try {
            TrackingService.resumeIfAllowed(app, requireBootOptIn = true)
            DiagnosticsLog.event("boot", "auto_start_requested", "requireBootOptIn=true")
            Log.i(TAG, "auto-resume requested after $action")
        } catch (e: Exception) {
            // Typical case: background FGS start not allowed on this OEM/ROM build.
            DiagnosticsLog.event("boot", "auto_start_failed", e.javaClass.simpleName)
            Log.w(TAG, "auto-resume not allowed: ${e.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "TingkeBoot"
    }
}
