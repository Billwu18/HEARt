package com.tingke.listening.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tingke.listening.MainActivity
import com.tingke.listening.R
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.I18n
import com.tingke.listening.data.WeeklyReminderTime
import java.time.ZoneId

/**
 * Optional local weekly-letter reminder. Uses an inexact weekly AlarmManager alarm
 * (no SCHEDULE_EXACT_ALARM permission) and a silent, low-priority notification channel.
 * No server, no push. It never runs any tracking by itself.
 *
 * The alarm is rescheduled by BootReceiver after reboot / app update.
 */
object WeeklyReminder {

    const val ACTION_REMINDER = "com.tingke.listening.action.WEEKLY_REMINDER"
    private const val REQUEST_CODE = 2101
    private const val CHANNEL_ID = "tingke_weekly"
    private const val NOTIFICATION_ID = 2102

    fun ensureChannel(context: Context) {
        I18n.setLanguageFromConfiguration(context.resources.configuration)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            I18n.translate("周信提醒"),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = I18n.translate("可选：每周提醒一次，回看“给这一周的一封信”。不响铃、不振动、不显示角标。")
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    fun schedule(context: Context, state: PersistedState) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(app)
        if (!state.weeklyReminderEnabled) {
            manager.cancel(pending)
            return
        }
        val trigger = WeeklyReminderTime.nextTriggerMs(
            System.currentTimeMillis(),
            state.weeklyReminderDay,
            state.weeklyReminderHour,
            ZoneId.systemDefault(),
        )
        try {
            manager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                trigger,
                AlarmManager.INTERVAL_DAY * 7L,
                pending,
            )
        } catch (_: Exception) {
            // Some OEM ROMs may reject; the switch still reflects user intent and can be retried.
        }
    }

    fun cancel(context: Context) {
        val app = context.applicationContext
        try {
            app.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(app))
        } catch (_: Exception) {
        }
    }

    /** Called by [WeeklyReminderReceiver] when the alarm fires. */
    fun show(context: Context) {
        val app = context.applicationContext
        I18n.setLanguageFromConfiguration(app.resources.configuration)
        val state = TingkeStore.state.value
        if (!state.weeklyReminderEnabled) return
        val canNotify = ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED && NotificationManagerCompat.from(app).areNotificationsEnabled()
        if (!canNotify) return
        ensureChannel(app)

        val openApp = PendingIntent.getActivity(
            app,
            0,
            Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = I18n.translate("“给这一周的一封信”已生成，点按即可回看。")
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(I18n.translate("听刻 · 周信"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, WeeklyReminderReceiver::class.java).setAction(ACTION_REMINDER),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class WeeklyReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != WeeklyReminder.ACTION_REMINDER) return
        TingkeStore.init(context.applicationContext)
        WeeklyReminder.show(context.applicationContext)
    }
}
