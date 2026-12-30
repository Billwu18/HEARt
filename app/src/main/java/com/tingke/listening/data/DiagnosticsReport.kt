package com.tingke.listening.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.tingke.listening.service.TrackingRuntime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Builds the plain-text report saved/shared by the user from Settings. No network is involved. */
object DiagnosticsReport {

    fun build(context: Context): String {
        val state = TingkeStore.state.value
        val pm = context.getSystemService(PowerManager::class.java)
        val am = context.getSystemService(ActivityManager::class.java)
        val notifications = try {
            NotificationManagerCompat.from(context).areNotificationsEnabled().toString()
        } catch (_: Exception) {
            "unknown"
        }
        val batteryUnrestricted = try {
            pm?.isIgnoringBatteryOptimizations(context.packageName).toString()
        } catch (_: Exception) {
            "unknown"
        }
        val powerSave = try {
            pm?.isPowerSaveMode.toString()
        } catch (_: Exception) {
            "unknown"
        }
        val backgroundRestricted = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) am?.isBackgroundRestricted.toString() else "n/a"
        } catch (_: Exception) {
            "unknown"
        }
        val pkg = try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: Exception) {
            null
        }
        val versionCode = when {
            pkg == null -> "?"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> pkg.longVersionCode.toString()
            else -> @Suppress("DEPRECATION") pkg.versionCode.toString()
        }
        val stamp = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(Instant.now().atZone(ZoneId.systemDefault()))
        return buildString {
            appendLine("HEARt diagnostics report")
            appendLine("generatedAt=$stamp")
            appendLine("appVersion=${pkg?.versionName ?: "?"} ($versionCode)")
            appendLine("android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT} device=${Build.MANUFACTURER}/${Build.MODEL} build=${Build.DISPLAY}")
            appendLine("appLanguage=${I18n.language}")
            appendLine("notificationsEnabled=$notifications")
            appendLine("ignoringBatteryOptimizations=$batteryUnrestricted")
            appendLine("powerSaveMode=$powerSave")
            appendLine("backgroundRestricted=$backgroundRestricted")
            appendLine("trackingEnabled=${state.trackingEnabled} statsPaused=${state.statsPaused} captureDeviceNames=${state.captureDeviceNames}")
            appendLine("sessions=${state.sessions.size} openSessions=${state.sessions.count { it.endMs == null }} checkIns=${state.feelings.size} calibrations=${state.volumeCalibrations.size}")
            appendLine("trackingStatus=${TrackingRuntime.status.value?.name ?: "none"} invitePending=${TrackingRuntime.invitePending.value}")
            appendLine("--- events (oldest to newest; local time, epoch ms) ---")
            append(DiagnosticsLog.snapshot())
        }
    }
}
