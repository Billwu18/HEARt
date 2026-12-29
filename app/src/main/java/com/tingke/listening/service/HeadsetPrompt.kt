package com.tingke.listening.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tingke.listening.MainActivity
import com.tingke.listening.R
import com.tingke.listening.data.HeadsetPromptPolicy
import com.tingke.listening.data.I18n
import com.tingke.listening.data.LiveUpdatePolicy
import com.tingke.listening.data.LiveUpdateArbiter
import com.tingke.listening.data.TingkeStore

/**
 * v0.12.0: optional one-tap "headphones connected — start counting?" prompt.
 *
 * Android delivers Bluetooth A2DP / HFP connection broadcasts to manifest receivers even when
 * the app is not running (and Android 12+ exempts apps receiving a Bluetooth broadcast that
 * needs BLUETOOTH_CONNECT from the background FGS start restriction). Wired-headset plug
 * broadcasts cannot be received by a manifest receiver, so they are intentionally not covered
 * here. The receiver never stores a device address/MAC and never starts counting by itself
 * when the user had paused tracking: it only posts a prompt that the user can accept/decline.
 */
class HeadsetConnectReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED &&
            action != BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED
        ) return

        val newState = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
        val app = context.applicationContext
        if (newState == BluetoothProfile.STATE_DISCONNECTED) {
            HeadsetPromptGate.onDisconnected(app)
            return
        }
        if (newState != BluetoothProfile.STATE_CONNECTED) return

        // Without BLUETOOTH_CONNECT the broadcast may not carry usable state and the
        // background-start exemption does not apply; the settings switch requests it first.
        val canReadBluetooth = ContextCompat.checkSelfPermission(app, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        if (!canReadBluetooth) return

        TingkeStore.init(app)
        val snapshot = TingkeStore.state.value
        val notifications = HeadsetPromptNotifier.notificationsVisible(app)

        // If tracking was supposed to be running (not explicitly paused), a connection event
        // is a chance to recover a service the system killed — no user prompt needed. If the
        // system still refuses the FGS start, fall back to the one-tap prompt when enabled.
        if (HeadsetPromptPolicy.canSilentlyResume(snapshot, notifications, canReadBluetooth)) {
            if (TrackingRuntime.status.value == null) {
                try {
                    TrackingService.resumeIfAllowed(app)
                } catch (e: Exception) {
                    Log.w(TAG, "silent resume not allowed: ${e.javaClass.simpleName}")
                    if (snapshot.headsetPromptEnabled && HeadsetPromptGate.claimPromptSlot(app)) {
                        if (!HeadsetPromptNotifier.showPrompt(app)) HeadsetPromptGate.releasePromptSlot(app)
                    }
                }
            }
            return
        }

        if (!HeadsetPromptPolicy.shouldPrompt(
                state = snapshot,
                notificationsVisible = notifications,
                bluetoothPermissionGranted = canReadBluetooth,
                headsetConnected = true,
            )
        ) return
        if (!HeadsetPromptGate.claimPromptSlot(app)) return
        if (!HeadsetPromptNotifier.showPrompt(app)) HeadsetPromptGate.releasePromptSlot(app)
    }

    private companion object {
        const val TAG = "TingkeHeadset"
    }
}

/** Small no-MAC gate persisted in a private SharedPreferences file to dedupe A2DP/HFP broadcasts. */
object HeadsetPromptGate {
    private const val PREFS = "tingke_headset_prompt"
    private const val KEY_LAST_PROMPT_AT = "lastPromptAtMs"
    private const val KEY_SUPPRESSED = "suppressedUntilDisconnect"
    private const val THROTTLE_MS = 60_000L

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Atomic enough for the main thread; returns false while suppressed or just prompted. */
    @Synchronized
    fun claimPromptSlot(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val p = prefs(context)
        if (p.getBoolean(KEY_SUPPRESSED, false)) return false
        val last = p.getLong(KEY_LAST_PROMPT_AT, 0L)
        if (last > 0L && nowMs - last in 0..THROTTLE_MS) return false
        // Remember that this connection has already been prompted (A2DP and HFP often deliver
        // two separate broadcasts). Cleared on disconnect / notification shown failed.
        p.edit().putLong(KEY_LAST_PROMPT_AT, nowMs).putBoolean(KEY_SUPPRESSED, true).apply()
        return true
    }

    @Synchronized
    fun releasePromptSlot(context: Context) {
        prefs(context).edit().remove(KEY_LAST_PROMPT_AT).putBoolean(KEY_SUPPRESSED, false).apply()
    }

    @Synchronized
    fun onNotNow(context: Context) {
        prefs(context).edit().putBoolean(KEY_SUPPRESSED, true).apply()
    }

    /** A new connection after a disconnect may prompt again, even if the user declined last time. */
    @Synchronized
    fun onDisconnected(context: Context) {
        prefs(context).edit().putBoolean(KEY_SUPPRESSED, false).remove(KEY_LAST_PROMPT_AT).apply()
        HeadsetPromptNotifier.cancel(context)
    }
}

/** Notification-only prompt; no FGS is required just to ask the question. */
object HeadsetPromptNotifier {
    private const val CHANNEL_ID = "tingke_headset_prompt"
    private const val NOTIFICATION_ID = 1002
    private const val ACTION_NOT_NOW = "com.tingke.listening.action.HEADSET_PROMPT_NOT_NOW"
    private const val PROMPT_TIMEOUT_MS = 60_000L

    fun notificationsVisible(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun ensureChannel(context: Context) {
        I18n.setLanguageFromConfiguration(context.resources.configuration)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            I18n.translate("耳机连接提示"),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = I18n.translate("蓝牙耳机连接时询问是否开始统计；可一键开始或暂不。")
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun showPrompt(context: Context): Boolean {
        I18n.setLanguageFromConfiguration(context.resources.configuration)
        if (!notificationsVisible(context)) return false
        // v0.17.1: one app must not show a "start tracking?" prompt while the tracking service
        // is already running (it may already own the promoted Live Update slot).
        if (TrackingRuntime.status.value != null) return false
        ensureChannel(context)
        val app = context.applicationContext
        val openApp = PendingIntent.getActivity(
            app, 40,
            Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val start = PendingIntent.getForegroundService(
            app, 41,
            Intent(app, TrackingService::class.java).setAction(TrackingService.ACTION_START),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notNow = PendingIntent.getBroadcast(
            app, 42,
            Intent(app, HeadsetPromptActionReceiver::class.java).setAction(ACTION_NOT_NOW),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = I18n.translate("耳机已连接")
        val text = I18n.translate("是否开始本次聆听统计？点按“开始统计”或“暂不”。")
        val builder = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setTimeoutAfter(PROMPT_TIMEOUT_MS)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, I18n.translate("开始统计"), start)
            .addAction(0, I18n.translate("暂不"), notNow)
        val supported = LiveUpdatePolicy.isSupportedApi(Build.VERSION.SDK_INT)
        val allowed = supported && try {
            NotificationManagerCompat.from(app).canPostPromotedNotifications()
        } catch (_: Exception) {
            false
        }
        if (LiveUpdateArbiter.shouldPromoteHeadsetPrompt(
                trackingRunning = TrackingRuntime.status.value != null,
                supportedApi = supported,
                allowedByUser = allowed,
            )
        ) {
            // Best effort only: Android decides whether this qualifies as a Live Update / chip
            // (or an OEM's island/fluid-cloud surface). It still works as a normal notification.
            builder.setRequestPromotedOngoing(true)
            builder.setShortCriticalText(I18n.translate("开始统计？"))
        }
        return try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, builder.build())
            true
        } catch (e: SecurityException) {
            Log.w("TingkeHeadset", "prompt notification not allowed: ${e.javaClass.simpleName}")
            false
        }
    }

    fun cancel(context: Context) {
        try {
            NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }
}

/** Handles the non-start actions; "开始统计" goes straight to TrackingService via a foreground-service PendingIntent. */
class HeadsetPromptActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != "com.tingke.listening.action.HEADSET_PROMPT_NOT_NOW") return
        val app = context.applicationContext
        HeadsetPromptGate.onNotNow(app)
        HeadsetPromptNotifier.cancel(app)
    }
}
