package com.tingke.listening.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioManager.AudioPlaybackCallback
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tingke.listening.MainActivity
import com.tingke.listening.R
import com.tingke.listening.audio.CalibrationToneGate
import com.tingke.listening.data.AudioObservation
import com.tingke.listening.data.ArmedBreakPolicy
import com.tingke.listening.data.BREAK_SECONDS
import com.tingke.listening.data.ContinuousReminderPolicy
import com.tingke.listening.data.DayRecord
import com.tingke.listening.data.DiagnosticsLog
import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.Estimator
import com.tingke.listening.data.ElapsedTimePolicy
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.I18n
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.PauseGracePolicy
import com.tingke.listening.data.LiveUpdatePolicy
import com.tingke.listening.data.LiveUpdateArbiter
import com.tingke.listening.data.LiveUpdateKind
import com.tingke.listening.data.MAX_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.MAX_DEVICE_NAME
import com.tingke.listening.data.MIN_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.PauseInvitePolicy
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.AudioRouteClassifier
import com.tingke.listening.data.TrackingResumePolicy
import com.tingke.listening.data.TingkeTime
import java.time.ZoneId
import java.util.UUID

/**
 * Foreground "estimate" tracker.
 *
 * Observation layer notes (see docs/android-implementation-notes.md):
 *  - isMusicActive is the primary playback signal; AudioPlaybackCallback /
 *    AudioDeviceCallback are only triggers to RE-READ observations, never proof
 *    of playback or of the active route.
 *  - A media-usage playback configuration must also be present. The spike
 *    showed paused configurations can linger; a negative isMusicActive freezes
 *    the current stretch immediately and late callbacks never re-open it.
 *  - Counting starts only after two consecutive positive observations.
 *  - The service never plays/pauses media, records audio or touches the network.
 *  - The output product name is read only after the user opts in (and, for Bluetooth,
 *    only with the Nearby devices permission); no address or MAC is ever stored.
 */
class TrackingService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var audioManager: AudioManager

    private var begun = false
    /** v0.12.0: held only while COUNTING, released on any other state, teardown and destroy. */
    private var countingWakeLock: PowerManager.WakeLock? = null

    /** Monotonic anchor for duration; wall clock is only for timestamps/local days. */
    private var lastTickMono = 0L
    private var lastTickWall = 0L
    private var lastDayKey: String? = null
    private var lastStatus: EstimateStatus? = null
    private var positiveStreak = 0
    /** Last eligible positive sample; prevents callback bursts from faking two samples. */
    private var lastPositiveObservationMono = 0L

    private var inviteDismissedForPause = false
    private var lastPersistAt = 0L
    private var lastNotifyAt = 0L
    private var lastNotifiedInvite = false
    private var lastLiveUpdateKind = LiveUpdateKind.NONE
    /** v0.13.0: FGS notification id currently in use (plain 1001 or Live Update 1003). */
    private var currentNotificationId = NOTIFICATION_ID
    /** Monotonic time the current MEDIA_PAUSED stretch began; 0 when not paused. */
    private var pausedSinceMono = 0L
    /**
     * While a counted stretch is held through a short media pause, these anchor
     * the pause start: no new session is opened if playback resumes within 10 s;
     * after 10 s the held session is closed at [pauseHoldStartedWall].
     */
    private var pauseHoldStartedMono = 0L
    private var pauseHoldStartedWall = 0L
    private var pausedCountedMs = 0L
    private var inviteOfferedForPause = false
    private var pauseBlockedByCommunication = false
    private var lastInviteOfferedMono: Long? = null
    private var breakStartedMono: Long? = null
    private var armedBreak = false
    private var armedBreakSinceMono = 0L
    private var continuousReminderStartedMono: Long? = null
    private var continuousReminderAcknowledged = false
    /** v0.17.1: user dismissed/demoted the active-break Live Update; keep an ordinary countdown. */
    private var breakPromotionSuppressed = false
    /** Ignore delete callbacks caused by our own cancel() during a notification-slot switch. */
    private var ignoreDeleteIntentUntilMono = 0L

    private val tickRunnable = Runnable { tick() }

    private val deviceCallbackRegistration by lazy {
        IdempotentCallbackRegistration(
            registerAction = { audioManager.registerAudioDeviceCallback(deviceCallback, handler) },
            unregisterAction = { audioManager.unregisterAudioDeviceCallback(deviceCallback) },
        )
    }
    private val playbackCallbackRegistration by lazy {
        IdempotentCallbackRegistration(
            registerAction = { audioManager.registerAudioPlaybackCallback(playbackCallback, handler) },
            unregisterAction = { audioManager.unregisterAudioPlaybackCallback(playbackCallback) },
        )
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            DiagnosticsLog.event("audio", "devices_added", "count=${addedDevices?.size ?: 0}")
            nudge()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            DiagnosticsLog.event("audio", "devices_removed", "count=${removedDevices?.size ?: 0}")
            nudge()
        }
    }

    private val playbackCallback = object : AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            DiagnosticsLog.event("audio", "playback_changed", "count=${configs?.size ?: 0}")
            nudge()
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        TingkeStore.init(applicationContext)
        ensureChannel(this)
        DiagnosticsLog.event("service", "create")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        DiagnosticsLog.event("service", "command", action?.substringAfterLast('.') ?: "sticky")
        if (action == null) {
            // v0.12.0: START_STICKY delivery after the system killed the process. Resume only
            // if tracking was supposed to be active (never an explicit pause). A stale open
            // session is closed at the last persisted observation by begin(), never back-filled.
            if (!begun) {
                val allowed = canResumeAfterSystemKill()
                DiagnosticsLog.event("service", "sticky_restart", "allowed=$allowed")
                if (allowed) begin(clearManualPause = false) else { stopWithoutTracking(); return START_NOT_STICKY }
            }
            return if (begun) START_STICKY else START_NOT_STICKY
        }
        when (action) {
            ACTION_START -> {
                if (!begun) {
                    // Refuse to run without a visible ongoing notification.
                    if (!notificationsVisible()) {
                        DiagnosticsLog.event("service", "start_rejected", "notifications_hidden")
                        stopWithoutTracking()
                        return START_NOT_STICKY
                    }
                    begin(clearManualPause = true)
                }
            }

            ACTION_SYSTEM_RESUME -> {
                if (!begun) {
                    val allowed = canResumeAfterSystemKill(intent?.getBooleanExtra(EXTRA_REQUIRE_BOOT_OPT_IN, false) ?: false)
                    DiagnosticsLog.event("service", "system_resume", "allowed=$allowed")
                    if (allowed) begin(clearManualPause = false) else stopWithoutTracking()
                }
            }

            ACTION_PAUSE -> requestPause()
            ACTION_DISMISS_INVITE -> {
                if (begun) {
                    inviteDismissedForPause = true
                    TrackingRuntime.invitePending.value = false
                    if (lastStatus == EstimateStatus.MEDIA_PAUSED) {
                        refreshNotification(EstimateStatus.MEDIA_PAUSED, false)
                    }
                } else {
                    stopWithoutTracking()
                }
            }

            ACTION_START_BREAK -> handleStartBreak()
            ACTION_ARM_BREAK -> handleArmBreak()
            ACTION_CANCEL_BREAK -> handleCancelBreak()
            ACTION_ACK_REMINDER -> handleAcknowledgeReminder()
            ACTION_DISMISS_LIVE -> handleLiveUpdateDismissed()

            else -> stopWithoutTracking()
        }
        // v0.12.0: ask the system to restart a tracking service after process kill. Explicit
        // pause / missing notification paths call stopSelf and return !begun → NOT_STICKY.
        return if (begun) START_STICKY else START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the task is not treated as a stop request; if the system later
        // kills the process the surviving open session is closed at the last
        // persisted observation on the next explicit start (never back-filled).
        DiagnosticsLog.event("service", "task_removed", "begun=$begun")
        TingkeStore.persistCurrent()
        super.onTaskRemoved(rootIntent)
    }

    private fun nudge() {
        if (begun) tick()
    }

    private fun begin(clearManualPause: Boolean) {
        // Only explicit user start may clear manual pause. Automatic recovery preserves intent.
        DiagnosticsLog.event("tracking", "begin", "clearManualPause=$clearManualPause")
        if (clearManualPause) {
            TingkeStore.update(save = false) { if (it.statsPaused) it.copy(statsPaused = false) else it }
        }

        // Close any stale open session from a previous process generation at
        // the last persisted observation; never back-fill the unseen gap.
        val nowWall = System.currentTimeMillis()
        TingkeStore.update(save = false) { s ->
            if (s.sessions.none { it.endMs == null }) s
            else s.copy(sessions = s.sessions.map { it ->
                if (it.endMs == null) it.copy(endMs = maxOf(it.startMs, s.lastObservedAt ?: it.startMs)) else it
            })
        }

        registerCallbacks()
        begun = true
        lastStatus = null
        positiveStreak = 0
        lastPositiveObservationMono = 0L
        lastDayKey = null
        lastTickMono = SystemClock.elapsedRealtime()
        lastTickWall = nowWall
        lastPersistAt = 0L
        lastNotifyAt = 0L
        lastNotifiedInvite = false
        lastLiveUpdateKind = LiveUpdateKind.NONE
        pausedSinceMono = 0L
        pauseHoldStartedMono = 0L
        pauseHoldStartedWall = 0L
        pausedCountedMs = 0L
        inviteOfferedForPause = false
        pauseBlockedByCommunication = false
        lastInviteOfferedMono = null
        breakStartedMono = null
        armedBreak = false
        armedBreakSinceMono = 0L
        TrackingRuntime.breakArmed.value = false
        continuousReminderStartedMono = null
        continuousReminderAcknowledged = false
        breakPromotionSuppressed = false
        ignoreDeleteIntentUntilMono = 0L
        inviteDismissedForPause = false
        HeadsetPromptNotifier.cancel(this)
        TrackingRuntime.breakRemainingSec.value = null
        TrackingRuntime.breakCompleted.value = null

        promoteToForeground()
        tick()
    }

    /** A sticky restart is allowed only for an already-active, explicitly-enabled tracker. */
    private fun canResumeAfterSystemKill(requireBootOptIn: Boolean = false): Boolean {
        return TrackingResumePolicy.canResume(TingkeStore.state.value, notificationsVisible(), requireBootOptIn)
    }

    private fun promoteToForeground() {
        val notification = buildNotification(null, false)
        // Clear a stale live record from an earlier process generation before starting fresh.
        cancelTrackingNotifications(cancelForegroundNotification = false)
        startForegroundCompat(NOTIFICATION_ID, notification)
        DiagnosticsLog.event("service", "foreground_started")
        currentNotificationId = NOTIFICATION_ID
        lastLiveUpdateKind = LiveUpdateKind.NONE
    }

    private fun registerCallbacks() {
        val deviceOk = deviceCallbackRegistration.register()
        val playbackOk = playbackCallbackRegistration.register()
        DiagnosticsLog.event("audio", "callbacks_registered", "device=$deviceOk playback=$playbackOk")
        if (!deviceOk) Log.w(TAG, "audio device callback registration failed")
        if (!playbackOk) Log.w(TAG, "audio playback callback registration failed")
    }

    private fun unregisterCallbacks() {
        deviceCallbackRegistration.unregister()
        playbackCallbackRegistration.unregister()
        DiagnosticsLog.event("audio", "callbacks_unregistered")
    }

    /**
     * One serialized observation step. Callbacks and the one-second heartbeat
     * both land here on the main looper; every step re-reads the system instead
     * of trusting callback payloads.
     */
    private fun tick() {
        if (!begun) return
        handler.removeCallbacks(tickRunnable)

        val nowMono = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()

        val current = TingkeStore.state.value
        if (current.statsPaused) {
            finishAndStop(nowWall)
            return
        }
        if (!notificationsVisible()) {
            // Keep the promise: no visible ongoing notification -> no counting.
            TingkeStore.update(save = false) { it.copy(statsPaused = true) }
            finishAndStop(nowWall)
            return
        }

        val delta = ElapsedTimePolicy.deltaOrZero(lastTickMono, nowMono, MAX_DELTA_MS)
        val prevStatus = lastStatus
        val todayKey = TingkeTime.dayKey(nowWall, zone)
        val mediaVolumeSample = readMediaVolumeSample()
        val mediaVolumePct = mediaVolumeSample?.percent
        val volumeDeltaMs = if (mediaVolumePct != null) delta else 0L
        val volumeDeltaPctMs = if (mediaVolumePct != null) delta * mediaVolumePct.toLong() else 0L

        // 1) Attribute the interval that just ended to the previous observation.
        TingkeStore.update(save = false) { s ->
            var next = s.copy(lastObservedAt = nowWall)
            if (prevStatus != null && delta > 0L) {
                val key = TingkeTime.dayKey(lastTickWall, zone)
                val day = next.days[key] ?: DayRecord()
                next = next.copy(
                    days = next.days + (key to day.copy(
                        coverageStartMs = day.coverageStartMs ?: lastTickWall,
                        coverageLastMs = nowWall,
                        coveredMs = day.coveredMs + delta,
                        unconfirmedMs = day.unconfirmedMs + if (prevStatus == EstimateStatus.AMBIGUOUS) delta else 0L,
                    ))
                )
                // v0.10.1: the app's own calibration test tone must not be counted.
                // Skip the interval ending now while the tone is playing; keep the open session
                // intact so a genuinely playing track can resume after the tone ends.
                if (prevStatus == EstimateStatus.COUNTING && !CalibrationToneGate.active) {
                    val openId = next.sessions.lastOrNull { it.endMs == null }?.id
                    if (openId != null) {
                        next = next.copy(sessions = next.sessions.map {
                            if (it.id == openId) {
                                withVolumeStep(it, delta, mediaVolumeSample).copy(
                                    countedMs = it.countedMs + delta,
                                    volumeMs = it.volumeMs + volumeDeltaMs,
                                    volumePctMs = it.volumePctMs + volumeDeltaPctMs,
                                )
                            } else it
                        })
                    }
                }
            }
            // Midnight boundary: close the old day's open stretch; a new one opens below if still counting.
            if (lastDayKey != null && lastDayKey != todayKey) {
                next = closeOpen(next, nowWall)
            }
            next
        }

        // 2) Re-read observation and classify (event callbacks only trigger this).
        val observation = readObservation()
        val previousPositiveStreak = positiveStreak
        val positiveSampleEligible = lastPositiveObservationMono == 0L ||
            nowMono - lastPositiveObservationMono >= MIN_POSITIVE_SAMPLE_INTERVAL_MS
        val (newStatus, newStreak) = Estimator.nextStatus(
            prevStatus,
            observation,
            positiveStreak,
            userPaused = false,
            positiveSampleEligible = positiveSampleEligible,
        )
        positiveStreak = newStreak
        if (newStreak == 0) {
            lastPositiveObservationMono = 0L
        } else if (newStreak > previousPositiveStreak) {
            lastPositiveObservationMono = nowMono
        }

        // 3) Transition the ledger.
        // A counted round is held through a short media pause: if playback is back to
        // COUNTING in under 10 s the same open session continues; if the pause (or the
        // one-sample IDLE_HEADPHONES resume confirmation) is still not COUNTING at 10 s,
        // the held session closes at its pause start and a later COUNTING opens a new round.
        if (PauseGracePolicy.startsHold(prevStatus, newStatus)) {
            pauseHoldStartedMono = nowMono
            pauseHoldStartedWall = nowWall
        }
        val pauseHoldActive = pauseHoldStartedMono > 0L
        val pauseHoldKeepOpen = PauseGracePolicy.shouldHoldSession(
            holdActive = pauseHoldActive,
            startedMono = pauseHoldStartedMono,
            nowMono = nowMono,
            previous = prevStatus,
            newStatus = newStatus,
        )
        // If a held pause is being closed, end the round at the moment the pause began,
        // not 10 s later: the paused stretch was never counted.
        val holdCloseWall = if (pauseHoldActive) pauseHoldStartedWall else nowWall
        TingkeStore.update(save = false) { s ->
            var next = s
            if (prevStatus == EstimateStatus.COUNTING && newStatus != EstimateStatus.COUNTING && !pauseHoldKeepOpen) {
                next = closeOpen(next, holdCloseWall)
            }
            if (newStatus == EstimateStatus.COUNTING && next.sessions.none { it.endMs == null }) {
                next = next.copy(
                    sessions = next.sessions + ListeningSession(
                        id = UUID.randomUUID().toString(),
                        startMs = nowWall,
                        endMs = null,
                        countedMs = 0L,
                        kind = observation.headphoneKinds.firstOrNull() ?: HeadphoneKind.BLUETOOTH,
                        deviceName = observation.headphoneName,
                    )
                )
            }
            // Name capture may have been enabled (or permission granted) mid-session. Fill only
            // a missing name; never overwrite an already recorded one during the same session.
            if (newStatus == EstimateStatus.COUNTING && observation.headphoneName != null) {
                next = next.copy(sessions = next.sessions.map { s ->
                    if (s.endMs == null && s.deviceName == null) s.copy(deviceName = observation.headphoneName) else s
                })
            }
            if (newStatus != EstimateStatus.COUNTING && !pauseHoldKeepOpen && next.sessions.any { it.endMs == null }) {
                next = closeOpen(next, holdCloseWall)
            }
            next
        }
        if (pauseHoldActive && (newStatus == EstimateStatus.COUNTING || !pauseHoldKeepOpen)) {
            // Resumed into the same session, or the grace ended: stop holding.
            pauseHoldStartedMono = 0L
            pauseHoldStartedWall = 0L
        }

        val statusChanged = newStatus != prevStatus
        val inCommunication = PauseInvitePolicy.isInCommunicationMode(audioManager.mode)

        // 3b) Service-owned self-reported break. It is only started by an explicit user action
        // (in-app invite or notification action), counts with a monotonic clock, is cancelled
        // immediately when media resumes, and is written once when 30 seconds complete.
        if (breakStartedMono != null) {
            if (newStatus != EstimateStatus.MEDIA_PAUSED) {
                breakStartedMono = null
                TrackingRuntime.breakRemainingSec.value = null
            } else {
                val remainingMs = BREAK_TOTAL_MS - (nowMono - breakStartedMono!!)
                if (remainingMs <= 0L) {
                    val record = TingkeStore.addBreak(nowWall)
                    breakStartedMono = null
                    TrackingRuntime.breakRemainingSec.value = null
                    TrackingRuntime.breakCompleted.value = record
                    inviteDismissedForPause = true
                } else {
                    val remainingSec = ((remainingMs + 999L) / 1000L).toInt()
                    if (TrackingRuntime.breakRemainingSec.value != remainingSec) {
                        TrackingRuntime.breakRemainingSec.value = remainingSec
                    }
                }
            }
        }
        // 3c) v0.15.0 armed break ("到点一键，暂停即空拍"). The user explicitly tapped
        // "留出空拍" at the continuous reminder while media was still playing. We do NOT
        // start a fake countdown then: only a real MEDIA_PAUSED starts the 30 s self-report.
        // If the user never pauses within 2 minutes, silently restore the ongoing status.
        if (armedBreak && breakStartedMono == null) {
            when (ArmedBreakPolicy.onTick(armedBreakSinceMono, nowMono, newStatus, breakActive = false)) {
                ArmedBreakPolicy.TickAction.START_BREAK -> {
                    breakStartedMono = nowMono
                    TrackingRuntime.breakRemainingSec.value = BREAK_SECONDS
                    armedBreak = false
                    armedBreakSinceMono = 0L
                    TrackingRuntime.breakArmed.value = false
                }
                ArmedBreakPolicy.TickAction.DISARM -> {
                    armedBreak = false
                    armedBreakSinceMono = 0L
                    TrackingRuntime.breakArmed.value = false
                }
                ArmedBreakPolicy.TickAction.DISARM_ACK -> {
                    armedBreak = false
                    armedBreakSinceMono = 0L
                    TrackingRuntime.breakArmed.value = false
                    continuousReminderAcknowledged = true
                }
                ArmedBreakPolicy.TickAction.KEEP -> Unit
            }
        }
        val breakActive = breakStartedMono != null

        // 4) Invitation: only after a meaningful counted stretch (>=10 min), valid for the first
        // 90 seconds of a pause, at least 30 minutes apart, and quiet during calls / voice chats.
        var invitePendingNow = false
        if (newStatus == EstimateStatus.MEDIA_PAUSED) {
            if (prevStatus != EstimateStatus.MEDIA_PAUSED || pausedSinceMono == 0L) {
                pausedSinceMono = nowMono
                // Only a stretch that was actually COUNTING right before this pause qualifies;
                // entering MEDIA_PAUSED from idle/ambiguous must not reuse an older session.
                pausedCountedMs = if (prevStatus == EstimateStatus.COUNTING) {
                    // The open session is now intentionally held through a short pause,
                    // so read it before falling back to the last closed session.
                    TingkeStore.state.value.sessions.lastOrNull { it.endMs == null }?.countedMs
                        ?: TingkeStore.state.value.sessions.lastOrNull { it.endMs != null }?.countedMs
                        ?: 0L
                } else {
                    0L
                }
                inviteOfferedForPause = false
                pauseBlockedByCommunication = false
            }
            if (prevStatus != EstimateStatus.MEDIA_PAUSED) inviteDismissedForPause = false
            if (inCommunication) pauseBlockedByCommunication = true
            val idleSincePauseMs = (nowMono - pausedSinceMono).coerceAtLeast(0L)
            val inCooldown = lastInviteOfferedMono?.let { (nowMono - it) < PauseInvitePolicy.COOLDOWN_MS } ?: false
            invitePendingNow = !breakActive && PauseInvitePolicy.shouldOffer(
                pauseInviteOn = TingkeStore.state.value.pauseInviteOn,
                dismissedForPause = inviteDismissedForPause,
                blockedByCommunication = pauseBlockedByCommunication,
                countedMsAtPause = pausedCountedMs,
                idleSincePauseMs = idleSincePauseMs,
                inCooldown = inCooldown,
            )
            if (invitePendingNow && !inviteOfferedForPause) {
                lastInviteOfferedMono = nowMono
                inviteOfferedForPause = true
            }
        } else {
            pausedSinceMono = 0L
            pausedCountedMs = 0L
            pauseBlockedByCommunication = false
            inviteOfferedForPause = false
            if (prevStatus == EstimateStatus.MEDIA_PAUSED) inviteDismissedForPause = false
        }
        TrackingRuntime.invitePending.value = invitePendingNow
        TrackingRuntime.status.value = newStatus
        updateCountingWakeLock(newStatus == EstimateStatus.COUNTING)

        if (statusChanged) {
            // Low-sensitivity diagnostics only: state and signal classes, never device names or content.
            Log.i(
                TAG,
                "status $prevStatus -> $newStatus kinds=${observation.headphoneKinds.size} competing=${observation.hasCompetingExternalOutput} " +
                    "music=${observation.musicActive} usageConfirmed=${observation.mediaUsageConfirmed} " +
                    "anyConfig=${observation.anyPlaybackConfig} delta=${delta}ms",
            )
            DiagnosticsLog.event(
                "status",
                "${prevStatus?.name ?: "NONE"}->${newStatus.name}",
                "kinds=${observation.headphoneKinds.size} competing=${observation.hasCompetingExternalOutput} " +
                    "music=${observation.musicActive} usage=${observation.mediaUsageConfirmed} " +
                    "config=${observation.anyPlaybackConfig} delta=${delta}ms",
            )
        }
        lastStatus = newStatus
        lastTickMono = nowMono
        lastTickWall = nowWall
        lastDayKey = todayKey

        // 5) Notification and durable checkpoints (throttled; transitions force both).
        // v0.13.0: eligible public Live Updates requests are the one-shot continuous threshold
        // nudge (120s window, or acknowledged by opening app), the pause break invitation
        // (one-tap start, valid for the 90s invite window) and the user-started 30-second
        // self-reported break countdown.
        val notifyState = TingkeStore.state.value
        val openCountedMs = notifyState.openSessions.maxOfOrNull { it.countedMs } ?: 0L
        val thresholdReachedNow = LiveUpdatePolicy.shouldRequestPromotion(
            notifyState.liveUpdateEnabled,
            newStatus,
            openCountedMs,
            notifyState.liveUpdateThresholdMinutes,
        )
        // v0.17.1: a short pause held inside the same counted round (PauseGracePolicy) is not
        // a new continuous stretch. Remember acknowledgement/one-shot state for the whole open
        // round so the same threshold cannot be promoted again after a brief pause or an
        // interrupted armed break. Reset only when the round actually closes.
        val thresholdReachedForRound = notifyState.liveUpdateEnabled &&
            openCountedMs >= LiveUpdatePolicy.thresholdMs(notifyState.liveUpdateThresholdMinutes)
        val roundStillOpen = newStatus == EstimateStatus.COUNTING || pauseHoldKeepOpen
        val roundMemory = ContinuousReminderPolicy.nextRoundMemory(
            roundStillOpen = roundStillOpen,
            thresholdReachedForRound = thresholdReachedForRound,
            countingNow = newStatus == EstimateStatus.COUNTING,
            startedAtMono = continuousReminderStartedMono,
            acknowledged = continuousReminderAcknowledged,
            nowMono = nowMono,
        )
        continuousReminderStartedMono = roundMemory.startedAtMono
        continuousReminderAcknowledged = roundMemory.acknowledged
        val continuousActiveNow = ContinuousReminderPolicy.shouldShow(
            thresholdReached = thresholdReachedNow,
            startedAtMono = continuousReminderStartedMono,
            acknowledged = continuousReminderAcknowledged,
            nowMono = nowMono,
        )
        if (breakStartedMono == null) breakPromotionSuppressed = false
        val armedActiveNow = armedBreak && newStatus == EstimateStatus.COUNTING && breakStartedMono == null
        val liveKindNow = LiveUpdateArbiter.resolve(
            breakActive = breakActive,
            armedActive = armedActiveNow,
            continuousActive = continuousActiveNow,
            inviteActive = invitePendingNow && newStatus == EstimateStatus.MEDIA_PAUSED,
        )
        if (statusChanged || invitePendingNow != lastNotifiedInvite || liveKindNow != lastLiveUpdateKind ||
            nowWall - lastNotifyAt >= NOTIFY_REFRESH_MS || breakStartedMono != null
        ) {
            refreshNotification(newStatus, invitePendingNow)
        }
        if (statusChanged || nowWall - lastPersistAt >= PERSIST_EVERY_MS) {
            TingkeStore.persistCurrent()
            lastPersistAt = nowWall
        }

        handler.postDelayed(tickRunnable, TICK_MS)
    }

    private fun readObservation(): AudioObservation {
        val devices = try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
        } catch (_: Exception) { emptyList() }
        val route = AudioRouteClassifier.classify(devices.map { it.type })
        val singleHeadphoneName = route.uniqueHeadphoneType?.let { type ->
            val device = devices.firstOrNull { it.type == type }
            val kind = route.headphoneKinds.singleOrNull()
            if (device != null && kind != null) productNameFor(device, kind) else null
        }
        val musicActive = try { audioManager.isMusicActive } catch (_: Exception) { false }
        val inCommunicationMode = try {
            PauseInvitePolicy.isInCommunicationMode(audioManager.mode)
        } catch (_: Exception) { false }
        var mediaUsageConfirmed = false
        var anyPlaybackConfig = false
        try {
            val configs = audioManager.getActivePlaybackConfigurations()
            anyPlaybackConfig = configs.isNotEmpty()
            mediaUsageConfirmed = configs.any { cfg ->
                val usage = cfg.audioAttributes?.usage
                usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
            }
        } catch (_: Exception) {
            anyPlaybackConfig = false
            mediaUsageConfirmed = false
        }
        return CalibrationToneGate.effective(
            AudioObservation(
                headphoneKinds = route.headphoneKinds,
                hasCompetingExternalOutput = route.hasCompetingExternalOutput,
                musicActive = musicActive,
                mediaUsageConfirmed = mediaUsageConfirmed,
                anyPlaybackConfig = anyPlaybackConfig,
                inCommunicationMode = inCommunicationMode,
                headphoneName = singleHeadphoneName,
            )
        )
    }

    /**
     * One tick's STREAM_MUSIC snapshot used both by the legacy linear volume fields
     * and by the v0.10 per-step histogram. [percent] is the same 0..100 Android media
     * UI percentage as before; [deviceType] is non-null only for a single, unambiguous
     * headphone output route.
     */
    private data class MediaVolumeSample(
        val index: Int?,
        val max: Int,
        val percent: Int?,
        val deviceType: Int?,
    )

    private fun readMediaVolumeSample(): MediaVolumeSample? {
        val max: Int
        val current: Int
        try {
            max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (max <= 0) return null
            current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        } catch (_: Exception) {
            return null
        }
        val percent = ((current * 100 + max / 2) / max).coerceIn(0, 100)
        return MediaVolumeSample(
            index = current,
            max = max,
            percent = percent,
            deviceType = readUniqueHeadphoneDeviceType(),
        )
    }

    /** Exactly one headphone output and no competing external output, else null. */
    private fun readUniqueHeadphoneDeviceType(): Int? = try {
        AudioRouteClassifier.classify(
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type },
        ).uniqueHeadphoneType
    } catch (_: Exception) { null }

    /**
     * Add the counted interval to the open session's per-step histogram when the
     * snapshot is usable. A new histogram starts on the first valid sample; once
     * started it only grows while max index and device type stay the same, so a
     * route or step-count change leaves earlier coverage untouched (and the sum no
     * longer equals countedMs, making the energy estimate ineligible as designed).
     */
    private fun withVolumeStep(
        session: ListeningSession,
        deltaMs: Long,
        sample: MediaVolumeSample?,
    ): ListeningSession {
        if (deltaMs <= 0L || sample == null) return session
        val index = sample.index ?: return session
        val max = sample.max
        val deviceType = sample.deviceType ?: return session
        if (max !in 2..1000 || index !in 0..max) return session
        val existing = session.volumeStepMs
        if (existing.isEmpty()) {
            val steps = MutableList(max + 1) { 0L }
            steps[index] = deltaMs
            return session.copy(
                volumeStepMs = steps,
                volumeMaxIndex = max,
                volumeDeviceType = deviceType,
            )
        }
        if (session.volumeMaxIndex != max || session.volumeDeviceType != deviceType || index >= existing.size) {
            return session
        }
        val steps = existing.toMutableList()
        steps[index] = steps[index] + deltaMs
        return session.copy(volumeStepMs = steps)
    }

    /**
     * Product name only (never address/MAC). Returns null unless the user turned on
     * name capture; Bluetooth names additionally need BLUETOOTH_CONNECT (Nearby devices).
     */
    private fun productNameFor(device: AudioDeviceInfo, kind: HeadphoneKind): String? {
        if (!TingkeStore.state.value.captureDeviceNames) return null
        if (kind == HeadphoneKind.BLUETOOTH &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) return null
        return try {
            device.productName?.toString()?.trim()?.take(MAX_DEVICE_NAME)?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    /** Close the open session without adding any time beyond what was already counted. */
    private fun closeOpen(state: PersistedState, endWallMs: Long): PersistedState {
        if (state.sessions.none { it.endMs == null }) return state
        val closed = state.sessions.map { s ->
            if (s.endMs == null) s.copy(endMs = maxOf(s.startMs, endWallMs)) else s
        }
        return state.copy(sessions = closed.filter { it.countedMs > 0L })
    }

    /**
     * A rejected command may still have arrived through startForegroundService().
     * Android requires startForeground() for that start even when the service decides
     * to stop immediately; otherwise it kills the process with
     * ForegroundServiceDidNotStartInTimeException. Satisfy the contract with the
     * normal tracking notification, then remove it before stopping.
     */
    private fun stopWithoutTracking() {
        DiagnosticsLog.event("service", "stop_without_tracking")
        try {
            startForegroundCompat(NOTIFICATION_ID, buildNotification(null, false))
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
            Log.w(TAG, "foreground start contract fallback failed: ${e.javaClass.simpleName}")
        }
        TrackingRuntime.status.value = null
        TrackingRuntime.invitePending.value = false
        TrackingRuntime.breakRemainingSec.value = null
        TrackingRuntime.breakArmed.value = false
        cancelTrackingNotifications(cancelForegroundNotification = true)
        currentNotificationId = NOTIFICATION_ID
        stopSelf()
    }

    private fun finishAndStop(nowWall: Long) {
        DiagnosticsLog.event("service", "finish_stop")
        TingkeStore.update(save = false) { s -> closeOpen(s, nowWall) }
        flushBeforeTeardown()
        teardown()
        stopSelf()
    }

    private fun requestPause() {
        if (!begun) {
            DiagnosticsLog.event("service", "pause_ignored", "not_begun")
            stopWithoutTracking()
            return
        }
        DiagnosticsLog.event("service", "pause")
        val nowWall = System.currentTimeMillis()
        TingkeStore.update(save = false) { s -> closeOpen(s.copy(statsPaused = true), nowWall) }
        flushBeforeTeardown()
        teardown()
        stopSelf()
    }

    /** Bounded best-effort flush for both system-destroy and explicit pause paths. */
    private fun flushBeforeTeardown() {
        val flushed = TingkeStore.flush(timeoutMs = 500L)
        DiagnosticsLog.event("persist", "flush_before_teardown", "ok=$flushed")
        if (!flushed) {
            Log.w(TAG, "state flush did not complete before service teardown")
        }
    }

    private fun teardown() {
        DiagnosticsLog.event("service", "teardown", "begun=$begun")
        begun = false
        updateCountingWakeLock(false)
        handler.removeCallbacksAndMessages(null)
        unregisterCallbacks()
        TrackingRuntime.status.value = null
        TrackingRuntime.invitePending.value = false
        TrackingRuntime.breakRemainingSec.value = null
        breakStartedMono = null
        armedBreak = false
        armedBreakSinceMono = 0L
        TrackingRuntime.breakArmed.value = false
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        cancelTrackingNotifications(cancelForegroundNotification = false)
        currentNotificationId = NOTIFICATION_ID
        breakPromotionSuppressed = false
        ignoreDeleteIntentUntilMono = 0L
    }

    override fun onDestroy() {
        DiagnosticsLog.event("service", "destroy", "begun=$begun")
        updateCountingWakeLock(false)
        if (begun) {
            // The system is destroying us without an explicit pause. Settle only
            // what was already counted; the persisted pause flag is unchanged, so
            // the next app open shows "统计中断" rather than pretending to run.
            val nowWall = System.currentTimeMillis()
            TingkeStore.update(save = false) { s -> closeOpen(s, nowWall) }
            flushBeforeTeardown()
            begun = false
            handler.removeCallbacksAndMessages(null)
            unregisterCallbacks()
            TrackingRuntime.status.value = null
            TrackingRuntime.invitePending.value = false
            TrackingRuntime.breakRemainingSec.value = null
            breakStartedMono = null
            armedBreak = false
            armedBreakSinceMono = 0L
            TrackingRuntime.breakArmed.value = false
            cancelTrackingNotifications(cancelForegroundNotification = true)
            currentNotificationId = NOTIFICATION_ID
        }
        super.onDestroy()
    }

    /**
     * Remove both tracking notification ids. v0.17.1: used at every slot switch/teardown so a
     * leftover ordinary or promoted record can never sit beside the current one (the same
     * id-switch strategy that avoids ColorOS's stale promoted chip can otherwise leave a
     * ghost copy if cancel(previousId) is delayed or an earlier process left one behind).
     */
    private fun cancelTrackingNotifications(cancelForegroundNotification: Boolean) {
        try {
            if (cancelForegroundNotification) {
                try {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } catch (_: Exception) {
                }
            }
            val manager = NotificationManagerCompat.from(this)
            manager.cancel(NOTIFICATION_ID)
            manager.cancel(LIVE_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    /**
     * v0.12.0 keep-alive hardening: keep the CPU awake only while a COUNTING stretch is being
     * accumulated (helps screen-off playback and Doze tick gaps). No wake lock while paused,
     * idle, waiting for headphones, ambiguous, or after an explicit pause; released in
     * teardown/onDestroy. This does not prevent an OEM from force-stopping the app.
     */
    private fun updateCountingWakeLock(active: Boolean) {
        try {
            if (active) {
                val existing = countingWakeLock
                if (existing == null) {
                    val pm = getSystemService(PowerManager::class.java) ?: return
                    countingWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tingke:counting").apply {
                        setReferenceCounted(false)
                    }
                }
                countingWakeLock?.acquire(COUNTING_WAKELOCK_TIMEOUT_MS)
            } else {
                countingWakeLock?.let { if (it.isHeld) it.release() }
                countingWakeLock = null
            }
        } catch (e: Exception) {
            Log.w(TAG, "wake lock update failed: ${e.javaClass.simpleName}")
        }
    }

    /* ---------------- Notification ---------------- */

    private fun handleStartBreak() {
        if (!begun) {
            stopWithoutTracking()
            return
        }
        if (lastStatus != EstimateStatus.MEDIA_PAUSED ||
            breakStartedMono != null ||
            !TrackingRuntime.invitePending.value
        ) return
        breakStartedMono = SystemClock.elapsedRealtime()
        breakPromotionSuppressed = false
        TrackingRuntime.breakRemainingSec.value = BREAK_SECONDS
        TrackingRuntime.invitePending.value = false
        refreshNotification(lastStatus ?: EstimateStatus.MEDIA_PAUSED, false)
    }

    /**
     * v0.15.0 "到点一键，暂停即空拍": arm the break from the continuous-listening reminder.
     * No countdown starts yet; it starts only when the media actually becomes MEDIA_PAUSED.
     */
    private fun handleArmBreak() {
        if (!begun) {
            stopWithoutTracking()
            return
        }
        val snapshot = TingkeStore.state.value
        val continuousMs = snapshot.openSessions.maxOfOrNull { it.countedMs } ?: 0L
        if (!ArmedBreakPolicy.canArm(
                status = lastStatus,
                liveUpdateEnabled = snapshot.liveUpdateEnabled,
                continuousMs = continuousMs,
                thresholdMinutes = snapshot.liveUpdateThresholdMinutes,
                acknowledged = continuousReminderAcknowledged,
                armed = armedBreak,
                breakActive = breakStartedMono != null,
            )
        ) return
        armedBreak = true
        armedBreakSinceMono = SystemClock.elapsedRealtime()
        // The user responded to this threshold reminder: never re-promote the same continuous
        // stretch after a short pause or after an armed attempt that gets interrupted.
        continuousReminderAcknowledged = true
        TrackingRuntime.breakArmed.value = true
        refreshNotification(lastStatus ?: EstimateStatus.COUNTING, TrackingRuntime.invitePending.value)
    }

    private fun handleCancelBreak() {
        if (!begun) {
            stopWithoutTracking()
            return
        }
        if (breakStartedMono == null) return
        breakStartedMono = null
        breakPromotionSuppressed = false
        TrackingRuntime.breakRemainingSec.value = null
        inviteDismissedForPause = true
        if (lastStatus == EstimateStatus.MEDIA_PAUSED) {
            refreshNotification(lastStatus ?: EstimateStatus.MEDIA_PAUSED, false)
        }
    }

    private fun handleAcknowledgeReminder() {
        if (!begun) {
            stopWithoutTracking()
            return
        }
        if (lastStatus != EstimateStatus.COUNTING) return
        continuousReminderAcknowledged = true
        armedBreak = false
        armedBreakSinceMono = 0L
        TrackingRuntime.breakArmed.value = false
        refreshNotification(lastStatus ?: EstimateStatus.COUNTING, TrackingRuntime.invitePending.value)
    }

    /**
     * The user dismissed/demoted the promoted Live Update. Android asks apps not to repost the
     * same update; acknowledge this episode and let refreshNotification fall back to the
     * ordinary ongoing notification. A break already in progress keeps counting down normally.
     */
    private fun handleLiveUpdateDismissed() {
        if (!begun) return
        if (SystemClock.elapsedRealtime() < ignoreDeleteIntentUntilMono) return
        when (lastLiveUpdateKind) {
            LiveUpdateKind.CONTINUOUS_THRESHOLD -> {
                continuousReminderAcknowledged = true
            }
            LiveUpdateKind.BREAK_ARMED -> {
                armedBreak = false
                armedBreakSinceMono = 0L
                TrackingRuntime.breakArmed.value = false
                continuousReminderAcknowledged = true
            }
            LiveUpdateKind.PAUSE_BREAK_INVITE -> {
                inviteDismissedForPause = true
                TrackingRuntime.invitePending.value = false
            }
            LiveUpdateKind.BREAK_ACTIVE -> {
                breakPromotionSuppressed = true
            }
            LiveUpdateKind.NONE -> return
        }
        val status = lastStatus ?: return
        refreshNotification(status, TrackingRuntime.invitePending.value)
    }

    /** Runtime permission + app-level notification switch must both allow the ongoing status. */
    private fun notificationsVisible(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(this).areNotificationsEnabled()

    private fun refreshNotification(status: EstimateStatus, invitePending: Boolean) {
        lastNotifyAt = System.currentTimeMillis()
        lastNotifiedInvite = invitePending
        val snapshot = TingkeStore.state.value
        val nowMono = SystemClock.elapsedRealtime()
        val openCountedMs = snapshot.openSessions.maxOfOrNull { it.countedMs } ?: 0L
        val thresholdReached = LiveUpdatePolicy.shouldRequestPromotion(
            snapshot.liveUpdateEnabled,
            status,
            openCountedMs,
            snapshot.liveUpdateThresholdMinutes,
        )
        val continuous = status == EstimateStatus.COUNTING && ContinuousReminderPolicy.shouldShow(
            thresholdReached = thresholdReached,
            startedAtMono = continuousReminderStartedMono,
            acknowledged = continuousReminderAcknowledged,
            nowMono = nowMono,
        )
        val breakActive = status == EstimateStatus.MEDIA_PAUSED && breakStartedMono != null
        val armedActive = armedBreak && status == EstimateStatus.COUNTING && breakStartedMono == null
        val inviteActive = status == EstimateStatus.MEDIA_PAUSED && invitePending
        val kind = LiveUpdateArbiter.resolve(
            breakActive = breakActive,
            armedActive = armedActive,
            continuousActive = continuous,
            inviteActive = inviteActive,
        )
        lastLiveUpdateKind = kind
        if (!notificationsVisible()) return
        val manager = NotificationManagerCompat.from(this)
        try {
            val supported = LiveUpdatePolicy.isSupportedApi(Build.VERSION.SDK_INT)
            val allowed = supported && canPostPromotedNotifications()
            val requestPromotion = LiveUpdateArbiter.shouldRequestPromotion(
                kind = kind,
                supportedApi = supported,
                allowedByUser = allowed,
                promotionSuppressed = kind == LiveUpdateKind.BREAK_ACTIVE && breakPromotionSuppressed,
            )
            val notification = buildNotification(status, invitePending, kind, requestPromotion)
            // v0.13.0: live updates use a separate record so ColorOS can really finish the
            // promoted chip. v0.17.1: when promotion is not allowed (or was dismissed) the same
            // content stays on the ordinary ongoing slot and a stale promoted record is removed.
            val targetId = if (requestPromotion) LIVE_NOTIFICATION_ID else NOTIFICATION_ID
            if (targetId != currentNotificationId) {
                // Single-slot switch: start foreground on the target first, then clear the
                // other tracking id (it may be a leftover from a previous state). This keeps
                // the FGS notification gap minimal and prevents two records from the same app
                // competing for the same capsule/Live Update slot.
                ignoreDeleteIntentUntilMono = SystemClock.elapsedRealtime() + 1_500L
                startForegroundCompat(targetId, notification)
                currentNotificationId = targetId
                manager.cancel(if (targetId == NOTIFICATION_ID) LIVE_NOTIFICATION_ID else NOTIFICATION_ID)
            } else {
                manager.notify(targetId, notification)
            }
            // The optional Bluetooth-headset prompt is also promotable; never let it compete
            // with the tracking Live Update while the service is posting one.
            if (requestPromotion) HeadsetPromptNotifier.cancel(this)
        } catch (_: SecurityException) {
            // Permission can be revoked between the check and notify; next tick stops tracking.
        }
    }

    private fun canPostPromotedNotifications(): Boolean = try {
        NotificationManagerCompat.from(this).canPostPromotedNotifications()
    } catch (_: Exception) {
        false
    }

    private fun startForegroundCompat(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(id, notification)
        }
    }

    private fun buildNotification(
        status: EstimateStatus?,
        invitePending: Boolean,
        liveUpdateKind: LiveUpdateKind = LiveUpdateKind.NONE,
        requestPromotion: Boolean = false,
    ): Notification {
        I18n.setLanguageFromConfiguration(resources.configuration)
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val pauseIntent = PendingIntent.getService(
            this, 1,
            Intent(this, TrackingService::class.java).setAction(ACTION_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val startBreakIntent = PendingIntent.getService(
            this, 2,
            Intent(this, TrackingService::class.java).setAction(ACTION_START_BREAK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelBreakIntent = PendingIntent.getService(
            this, 3,
            Intent(this, TrackingService::class.java).setAction(ACTION_CANCEL_BREAK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val armBreakIntent = PendingIntent.getService(
            this, 4,
            Intent(this, TrackingService::class.java).setAction(ACTION_ARM_BREAK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val ackReminderIntent = PendingIntent.getService(
            this, 5,
            Intent(this, TrackingService::class.java).setAction(ACTION_ACK_REMINDER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismissLiveIntent = PendingIntent.getService(
            this, 6,
            Intent(this, TrackingService::class.java).setAction(ACTION_DISMISS_LIVE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val breakRemainingSec = LiveUpdatePolicy.breakRemainingSeconds(SystemClock.elapsedRealtime(), breakStartedMono)
        val primaryIntent = if (invitePending) startBreakIntent else openApp
        val liveThresholdMinutes = TingkeStore.state.value.liveUpdateThresholdMinutes.coerceIn(
            MIN_LIVE_UPDATE_THRESHOLD_MINUTES,
            MAX_LIVE_UPDATE_THRESHOLD_MINUTES,
        )

        var title: String
        var text: String
        when {
            status == null -> {
                title = "听刻"
                text = "正在初始化统计…"
            }
            invitePending -> {
                title = "听刻 · 已暂停"
                text = "点按直接开始 30 秒空拍；也可打开听刻再决定。"
            }
            status == EstimateStatus.COUNTING -> {
                title = "听刻 · 计时中 · 估算"
                text = "正在估算耳机播放，点按查看。"
            }
            status == EstimateStatus.IDLE_HEADPHONES -> {
                title = "听刻 · 已连接，等待播放"
                text = "检测到耳机已连接；开始播放后才会计时。"
            }
            status == EstimateStatus.WAITING_FOR_HEADPHONES -> {
                title = "听刻 · 等待耳机"
                text = "连接耳机并开始播放后才会计时。"
            }
            status == EstimateStatus.AMBIGUOUS -> {
                title = "听刻 · 检测到播放 · 未确认"
                text = "无法确认是否经耳机输出，该时段未计入主数字。"
            }
            status == EstimateStatus.MEDIA_PAUSED -> {
                title = "听刻 · 媒体已暂停"
                text = "该时段不计入；恢复播放后从该时刻重新计时。"
            }
            status == EstimateStatus.USER_PAUSED -> {
                title = "听刻 · 统计已暂停"
                text = "点按打开听刻继续统计。"
            }
            else -> {
                title = "听刻 · 统计中断"
                text = "点按打开听刻查看原因。"
            }
        }

        // v0.15.0 pre-warning: only the existing silent ongoing notification's wording changes
        // in the last 5 minutes before the personal line. No extra notification, sound or popup.
        if (status == EstimateStatus.COUNTING && liveUpdateKind == LiveUpdateKind.NONE) {
            val snap = TingkeStore.state.value
            if (snap.liveUpdateEnabled) {
                val contMs = snap.openSessions.maxOfOrNull { it.countedMs } ?: 0L
                val remainMin = LiveUpdatePolicy.prewarningMinutesRemaining(contMs, liveThresholdMinutes)
                if (remainMin != null) {
                    val contMin = (contMs / 60_000L).coerceAtLeast(1L)
                    text = "已连续聆听 $contMin 分钟，距 $liveThresholdMinutes 分钟提醒尚有 $remainMin 分钟；可准备留出 30 秒空拍。"
                }
            }
        }
        when (liveUpdateKind) {
            LiveUpdateKind.CONTINUOUS_THRESHOLD -> {
                title = "听刻 · 已连续听 $liveThresholdMinutes 分钟"
                text = "是否立即暂停并留出 30 秒空拍？点按「开始空拍」，暂停播放后自动开始。"
            }
            LiveUpdateKind.BREAK_ARMED -> {
                title = "听刻 · 空拍准备好了"
                text = "暂停播放后，30 秒空拍自动开始；应用不代为暂停媒体。"
            }
            LiveUpdateKind.PAUSE_BREAK_INVITE -> {
                title = "听刻 · 要不要留出 30 秒空拍？"
                text = "刚结束一段较长音频。点按“开始空拍”开始 30 秒自报空拍，或打开听刻后再决定；不自动暂停。"
            }
            LiveUpdateKind.BREAK_ACTIVE -> {
                title = "听刻 · 空拍中（自报）"
                text = "空拍倒计时：还剩 ${breakRemainingSec ?: BREAK_SECONDS} 秒。点按打开听刻，可随时取消。"
            }
            LiveUpdateKind.NONE -> Unit
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(I18n.translate(title))
            .setContentText(I18n.translate(text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(I18n.translate(text)))
            .setContentIntent(primaryIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (liveUpdateKind == LiveUpdateKind.BREAK_ACTIVE) {
            builder.setProgress(BREAK_SECONDS, breakRemainingSec ?: BREAK_SECONDS, false)
        }
        if (liveUpdateKind == LiveUpdateKind.BREAK_ACTIVE) {
            builder.addAction(0, I18n.translate("取消空拍"), cancelBreakIntent)
            builder.addAction(0, I18n.translate("打开听刻"), openApp)
        } else if (liveUpdateKind == LiveUpdateKind.BREAK_ARMED) {
            builder.addAction(0, I18n.translate("取消准备"), ackReminderIntent)
            builder.addAction(0, I18n.translate("打开听刻"), openApp)
        } else if (liveUpdateKind == LiveUpdateKind.CONTINUOUS_THRESHOLD) {
            builder.addAction(0, I18n.translate("开始空拍"), armBreakIntent)
            builder.addAction(0, I18n.translate("先不用"), ackReminderIntent)
        } else if (invitePending) {
            builder.addAction(0, I18n.translate("开始空拍"), startBreakIntent)
            builder.addAction(0, I18n.translate("打开听刻"), openApp)
        } else {
            builder.addAction(0, I18n.translate("暂停统计"), pauseIntent)
        }

        // Experimental Android 16+ Live Updates: the one-shot continuous threshold nudge,
        // a pause invitation, the armed/preparation state, or a user-started 30-second break.
        // v0.17.1: promotion is decided by LiveUpdateArbiter (API + user/system permission +
        // no dismissal). When not promotable, the exact same content/actions stay on the
        // ordinary ongoing notification instead of creating a competing promoted record.
        if (requestPromotion) {
            when (liveUpdateKind) {
                LiveUpdateKind.CONTINUOUS_THRESHOLD -> builder
                    .setRequestPromotedOngoing(true)
                    .setShortCriticalText(
                        if (I18n.isEnglish()) "${liveThresholdMinutes} min"
                        else I18n.translate("已听${liveThresholdMinutes}分"),
                    )
                LiveUpdateKind.BREAK_ACTIVE -> builder
                    .setRequestPromotedOngoing(true)
                    .setShortCriticalText(
                        if (I18n.isEnglish()) "${breakRemainingSec ?: BREAK_SECONDS} sec"
                        else I18n.translate("空拍剩${breakRemainingSec ?: BREAK_SECONDS}秒"),
                    )
                LiveUpdateKind.BREAK_ARMED -> builder
                    .setRequestPromotedOngoing(true)
                    .setShortCriticalText(I18n.translate("暂停即开始"))
                LiveUpdateKind.PAUSE_BREAK_INVITE -> builder
                    .setRequestPromotedOngoing(true)
                    .setShortCriticalText(I18n.translate("空拍 30 秒？"))
                LiveUpdateKind.NONE -> Unit
            }
            // If the user dismisses/demotes this promoted update, stop requesting promotion
            // for the same episode (Android's Live Update guidance — never repost a dismissal).
            builder.setDeleteIntent(dismissLiveIntent)
        } else {
            builder.setRequestPromotedOngoing(false)
        }
        return builder.build()
    }

    companion object {
        private const val TAG = "TingkeTracker"

        const val ACTION_START = "com.tingke.listening.action.START"
        const val ACTION_SYSTEM_RESUME = "com.tingke.listening.action.SYSTEM_RESUME"
        const val EXTRA_REQUIRE_BOOT_OPT_IN = "com.tingke.listening.extra.REQUIRE_BOOT_OPT_IN"
        const val ACTION_PAUSE = "com.tingke.listening.action.PAUSE"
        const val ACTION_DISMISS_INVITE = "com.tingke.listening.action.DISMISS_INVITE"
        const val ACTION_START_BREAK = "com.tingke.listening.action.START_BREAK"
        const val ACTION_ARM_BREAK = "com.tingke.listening.action.ARM_BREAK"
        const val ACTION_CANCEL_BREAK = "com.tingke.listening.action.CANCEL_BREAK"
        const val ACTION_ACK_REMINDER = "com.tingke.listening.action.ACK_REMINDER"
        const val ACTION_DISMISS_LIVE = "com.tingke.listening.action.DISMISS_LIVE"

        private const val CHANNEL_ID = "tingke_tracking"
        private const val NOTIFICATION_ID = 1001
        private const val LIVE_NOTIFICATION_ID = 1003
        private const val COUNTING_WAKELOCK_TIMEOUT_MS = 30L * 60L * 1000L
        private const val TICK_MS = 1_000L
        private const val PERSIST_EVERY_MS = 3_000L
        private const val NOTIFY_REFRESH_MS = 30_000L
        private const val BREAK_TOTAL_MS = 30_000L

        /** A gap longer than this is treated as unseen time: never back-filled. */
        private const val MAX_DELTA_MS = 2_500L
        /** Positive confirmation samples must be separated; callback bursts are not samples. */
        private const val MIN_POSITIVE_SAMPLE_INTERVAL_MS = 750L

        /** Explicit user action: start or continue statistics (starts the foreground service). */
        fun start(context: Context) {
            val intent = Intent(context, TrackingService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        /** System/device recovery: service rechecks persisted intent and never clears manual pause. */
        fun resumeIfAllowed(context: Context, requireBootOptIn: Boolean = false) {
            val intent = Intent(context, TrackingService::class.java)
                .setAction(ACTION_SYSTEM_RESUME)
                .putExtra(EXTRA_REQUIRE_BOOT_OPT_IN, requireBootOptIn)
            context.startForegroundService(intent)
        }

        /** Only called while the foreground service is running (notification stays until pause). */
        fun pause(context: Context) {
            try {
                context.startService(Intent(context, TrackingService::class.java).setAction(ACTION_PAUSE))
            } catch (_: Exception) {
            }
        }

        fun dismissInvite(context: Context) {
            try {
                context.startService(Intent(context, TrackingService::class.java).setAction(ACTION_DISMISS_INVITE))
            } catch (_: Exception) {
            }
        }

        /** Explicit user action: start the service-owned 30-second self-reported break. */
        fun startBreak(context: Context) {
            try {
                context.startService(Intent(context, TrackingService::class.java).setAction(ACTION_START_BREAK))
            } catch (_: Exception) {
            }
        }

        fun cancelBreak(context: Context) {
            try {
                context.startService(Intent(context, TrackingService::class.java).setAction(ACTION_CANCEL_BREAK))
            } catch (_: Exception) {
            }
        }

        fun acknowledgeReminder(context: Context) {
            try {
                context.startService(Intent(context, TrackingService::class.java).setAction(ACTION_ACK_REMINDER))
            } catch (_: Exception) {
            }
        }

        fun ensureChannel(context: Context) {
            I18n.setLanguageFromConfiguration(context.resources.configuration)
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                I18n.translate("听刻统计状态"),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = I18n.translate("常驻显示估算状态，支持一键暂停统计；无声音、无振动，打扰较少。")
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }
}
