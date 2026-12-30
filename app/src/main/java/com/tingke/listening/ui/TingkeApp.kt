package com.tingke.listening.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tingke.listening.R
import com.tingke.listening.data.BREAK_SECONDS
import com.tingke.listening.data.AudioGainCurves
import com.tingke.listening.data.BreakRecord
import com.tingke.listening.data.DayRecord
import com.tingke.listening.data.DiagnosticsLog
import com.tingke.listening.data.DiagnosticsReport
import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.ExportCodec
import com.tingke.listening.data.FeelingEstimate
import com.tingke.listening.data.HealthListeningTips
import com.tingke.listening.data.I18n
import com.tingke.listening.data.ListeningGuidance
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.HOUR_MS
import com.tingke.listening.data.ImportPayload
import com.tingke.listening.data.LIVE_UPDATE_THRESHOLD_STEP_MINUTES
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.MAX_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.MAX_WEEKLY_BUDGET_MINUTES
import com.tingke.listening.data.MIN_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.MultiFactorEstimate
import com.tingke.listening.data.MINUTE_MS
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.Statistics
import com.tingke.listening.data.TingkeStore
import com.tingke.listening.data.TingkeTime
import com.tingke.listening.data.TodayStats
import com.tingke.listening.data.TodayPresentation
import com.tingke.listening.data.TransferLog
import com.tingke.listening.data.VolumeEstimate
import com.tingke.listening.data.WeekStats
import com.tingke.listening.data.WeeklyExtras
import com.tingke.listening.data.WeeklyReminderTime
import com.tingke.listening.data.WEEKLY_BUDGET_STEP_MINUTES
import com.tingke.listening.service.TrackingRuntime
import com.tingke.listening.service.TrackingService
import com.tingke.listening.service.HeadsetPromptNotifier
import com.tingke.listening.service.WeeklyReminder
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeMotion
import com.tingke.listening.ui.theme.TingkeType
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

enum class Tab { TODAY, CALENDAR, SETTINGS }

/** After a counted stretch ends, invite a feeling note for this long (one prompt per session). */
private const val FEELING_PROMPT_WINDOW_MS = 6 * HOUR_MS

sealed interface SheetState {
    data class Info(val firstParagraph: String? = null) : SheetState
    data object Accuracy : SheetState
    data object Weekly : SheetState
    data class Session(val id: String, val preview: Boolean = false) : SheetState
    data class Feeling(val sessionId: String) : SheetState
    data object FeelingEvidence : SheetState
    data object VolumeEvidence : SheetState
    data object ClearConfirm : SheetState
    data object ExportConfirm : SheetState
    data class ImportConfirm(val payload: ImportPayload) : SheetState
}

private data class SnackbarMessage(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/* ============================== Root ============================== */

@Composable
fun TingkeApp() {
    val context = LocalContext.current
    val state by TingkeStore.state.collectAsStateWithLifecycle()
    val persistenceError by TingkeStore.persistenceError.collectAsStateWithLifecycle()
    val runtimeStatus by TrackingRuntime.status.collectAsStateWithLifecycle()
    val invitePending by TrackingRuntime.invitePending.collectAsStateWithLifecycle()
    val breakRemainingSec by TrackingRuntime.breakRemainingSec.collectAsStateWithLifecycle()
    val breakCompleted by TrackingRuntime.breakCompleted.collectAsStateWithLifecycle()
    val breakArmed by TrackingRuntime.breakArmed.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var sheet by remember { mutableStateOf<SheetState?>(null) }
    var onboardingVisible by remember { mutableStateOf(!state.onboardingSeen) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var snackbar by remember { mutableStateOf<SnackbarMessage?>(null) }
    var snackbarTick by remember { mutableIntStateOf(0) }
    var transferReceiptTick by remember { mutableIntStateOf(0) }
    var lastBreakUndoShown by rememberSaveable { mutableStateOf<String?>(null) }
    val breaking = breakRemainingSec != null
    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var liveUpdatesAllowed by remember { mutableStateOf(canPostLiveUpdates(context)) }
    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    var dismissedFeelingPromptFor by rememberSaveable { mutableStateOf<String?>(null) }
    var nearbyDevicesGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun toast(message: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
        snackbarTick += 1
        snackbar = SnackbarMessage(
            snackbarTick.toLong(),
            I18n.translate(message),
            actionLabel?.let { I18n.translate(it) },
            action,
        )
    }

    // Keep the current-time marker fresh for "today" and coverage labels.
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }

    // New message replaces the old one and restarts its lifetime. Longer text stays longer
    // (3.5–8s cap), and an action message gets at least 4.5s so "撤销" is reachable.
    LaunchedEffect(snackbarTick) {
        val current = snackbar ?: return@LaunchedEffect
        val base = (2_600L + current.text.length * 45L).coerceAtMost(8_000L)
        val duration = if (current.actionLabel != null) maxOf(base, 4_500L) else base
        delay(duration)
        if (snackbar?.id == current.id) snackbar = null
    }

    // Service-owned 30s break completed: offer a short undo receipt. A break row in Today
    // can also be undone later; a new break id shows a fresh receipt.
    LaunchedEffect(breakCompleted?.id) {
        val record = breakCompleted ?: return@LaunchedEffect
        if (record.id != lastBreakUndoShown) {
            lastBreakUndoShown = record.id
            val todayKeyNow = TingkeTime.dayKey(System.currentTimeMillis())
            val todayBreaksCount = TingkeStore.state.value.breaks.count { TingkeTime.dayKey(it.atMs) == todayKeyNow }
            toast("空拍完成：今日已留出 $todayBreaksCount 次。已记录 30 秒静默时段（自报）。", actionLabel = "撤销", action = {
                TingkeStore.removeBreak(record.id)
                toast("已撤销该次空拍记录。")
            })
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                liveUpdatesAllowed = canPostLiveUpdates(context)
                nearbyDevicesGranted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                // Opening the app counts as seeing the one-shot continuous reminder.
                if (TrackingRuntime.status.value == EstimateStatus.COUNTING) {
                    TrackingService.acknowledgeReminder(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        notificationsEnabled = enabled
        if (enabled) {
            TingkeStore.update { it.copy(statsPaused = false) }
            TrackingService.start(context)
        } else {
            toast("未授予通知权限，通知不可见期间不计时。")
        }
    }

    val nearbyPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val nowGranted = granted ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        nearbyDevicesGranted = nowGranted
        if (nowGranted) {
            TingkeStore.update { it.copy(captureDeviceNames = true) }
            toast("已开启耳机名称记录：仅保存名称，不保存地址或 MAC。")
        } else {
            toast("未授予“附近设备”权限：仍仅显示耳机类型，不记录名称。")
        }
    }

    val promptPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val nowGranted = granted ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        nearbyDevicesGranted = nowGranted
        if (nowGranted) {
            TingkeStore.update { it.copy(headsetPromptEnabled = true) }
            toast("已开启蓝牙耳机连接提示：仅使用连接事件，不保存地址或 MAC。")
        } else {
            toast("未授予“附近设备”权限，无法检测蓝牙耳机连接。")
        }
    }

    fun attemptStart(successMessage: String?) {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        notificationsEnabled = enabled
        if (enabled) {
            TingkeStore.update { it.copy(statsPaused = false) }
            TrackingService.start(context)
            if (successMessage != null) toast(successMessage)
            return
        }
        val runtimePermissionMissing = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (runtimePermissionMissing && !askedNotificationOnce) {
            askedNotificationOnce = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            toast("需要通知权限。请在系统设置中允许听刻发送通知，然后返回此页继续。")
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
            }
        }
    }

    fun applyImportPayload(payload: ImportPayload) {
        TingkeStore.applyImport(payload)
        val imported = TingkeStore.state.value
        if (imported.weeklyReminderEnabled) WeeklyReminder.schedule(context, imported) else WeeklyReminder.cancel(context)
        TransferLog.recordImport(context, System.currentTimeMillis(), payload.sessions.size, payload.feelings.size)
        transferReceiptTick += 1
        toast("已导入 ${payload.sessions.size} 段记录、${payload.feelings.size} 条听后感；统计保持暂停。")
    }

    val displayedStatus: EstimateStatus = when {
        runtimeStatus != null && state.statsPaused -> EstimateStatus.USER_PAUSED
        runtimeStatus != null -> runtimeStatus!!
        state.statsPaused -> EstimateStatus.USER_PAUSED
        else -> EstimateStatus.INTERRUPTED
    }

    val today = remember(state, now) { Statistics.todayStats(state, now) }
    val week = remember(state, now) { Statistics.weekStats(state, now) }
    val todayRange = remember(state.sessions, state.feelings, now) {
        val todayKey = TingkeTime.dayKey(now)
        FeelingEstimate.forSessions(
            state.sessions.filter { TingkeTime.dayKey(it.startMs) == todayKey },
            state.feelings,
        )
    }
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    val volumeCurves = remember(state.sessions, state.volumeCalibrations) {
        if (audioManager == null) emptyMap() else AudioGainCurves.load(audioManager, state.sessions)
    }
    val todayVolume = remember(state.sessions, state.volumeCalibrations, volumeCurves, now) {
        val todayKey = TingkeTime.dayKey(now)
        VolumeEstimate.forSessions(
            state.sessions.filter { TingkeTime.dayKey(it.startMs) == todayKey },
            volumeCurves,
            state.volumeCalibrations,
        )
    }
    val todayMultiFactor = remember(state.sessions, state.feelings, state.volumeCalibrations, volumeCurves, now) {
        val todayKey = TingkeTime.dayKey(now)
        MultiFactorEstimate.forSessions(
            state.sessions.filter { TingkeTime.dayKey(it.startMs) == todayKey },
            state.feelings,
            volumeCurves,
            state.volumeCalibrations,
        )
    }
    fun applyReminder(enabled: Boolean, day: Int, hour: Int, message: String?) {
        TingkeStore.update {
            it.copy(
                weeklyReminderEnabled = enabled,
                weeklyReminderDay = day.coerceIn(1, 7),
                weeklyReminderHour = hour.coerceIn(0, 23),
            )
        }
        val latest = TingkeStore.state.value
        if (latest.weeklyReminderEnabled) WeeklyReminder.schedule(context, latest) else WeeklyReminder.cancel(context)
        if (message != null) toast(message)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = writeTextToUri(context, uri, ExportCodec.build(TingkeStore.state.value, System.currentTimeMillis()))
            if (ok) {
                TransferLog.recordExport(context, System.currentTimeMillis(), TingkeStore.state.value.sessions.size)
                transferReceiptTick += 1
                toast("记录已导出至所选文件。", actionLabel = null)
            } else {
                toast("导出失败：无法写入所选位置，原有记录未发生变化。请更换位置后重试。")
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = readTextFromUri(context, uri)
            if (text == null) {
                toast("所选文件无法读取，未执行导入，原有记录未发生变化。请重新选择文件。")
            } else {
                val payload = ExportCodec.parse(text)
                if (payload == null) {
                    toast("该文件并非听刻导出的记录，未执行导入，原有记录未发生变化。")
                } else {
                    // Never replace the local data before the user has seen what will be replaced.
                    sheet = SheetState.ImportConfirm(payload)
                }
            }
        }
    }
    val diagnosticsExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val ok = writeTextToUri(context, uri, DiagnosticsReport.build(context))
            if (ok) {
                toast("诊断日志已导出至所选文件。", actionLabel = null)
            } else {
                toast("诊断日志导出失败：无法写入所选位置，请更换位置后重试。")
            }
        }
    }

    if (onboardingVisible) {
        OnboardingScreen(
            onDone = {
                onboardingVisible = false
                TingkeStore.update { it.copy(onboardingSeen = true, trackingEnabled = true) }
                attemptStart(null)
            },
        )
    } else {
        val showInvite = displayedStatus == EstimateStatus.MEDIA_PAUSED &&
            invitePending && state.pauseInviteOn && !breaking

        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            bottomBar = {
                TingkeNavigationBar(tab = tab, onSelect = { tab = it })
            },
        ) { innerPadding ->
            Box(Modifier.fillMaxSize().padding(innerPadding)) {
                Column(Modifier.fillMaxSize()) {
                    BrandBar(tab = tab)
                    if (persistenceError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                                .semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    I18n.translate("本机记录暂未成功保存。请保持应用开启并重试。"),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { TingkeStore.retryPersistence() }) {
                                    Text(I18n.translate("重试"))
                                }
                            }
                        }
                    }
                    AnimatedContent(
                        targetState = tab,
                        modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
                        transitionSpec = {
                            // Three peer tabs: directional horizontal page slide only (no scale).
                            // Going right in the nav (Today→Calendar→Settings) brings the next
                            // page in from the right and pushes the old one left; going back
                            // mirrors it. The tiny fade softens the edge without adding zoom.
                            val forward = targetState.ordinal > initialState.ordinal
                            val direction = if (forward) 1 else -1
                            (slideInHorizontally(tween(TingkeMotion.TAB_SLIDE_MS)) { fullWidth -> direction * fullWidth } +
                                fadeIn(tween(TingkeMotion.TAB_ENTER_FADE_MS))) togetherWith
                                (slideOutHorizontally(tween(TingkeMotion.TAB_SLIDE_MS)) { fullWidth -> -direction * fullWidth } +
                                    fadeOut(tween(TingkeMotion.TAB_EXIT_FADE_MS)))
                        },
                        label = "tabContent",
                    ) { activeTab ->
                    when (activeTab) {
                        Tab.TODAY -> TodayScreen(
                            modifier = Modifier.fillMaxSize(),
                            state = state,
                            today = today,
                            week = week,
                            now = now,
                            status = displayedStatus,
                            notificationsEnabled = notificationsEnabled,
                            showInvite = showInvite,
                            breakArmed = breakArmed,
                            todayRange = todayRange,
                            todayVolume = todayVolume,
                            todayMultiFactor = todayMultiFactor,
                            dismissedFeelingPromptFor = dismissedFeelingPromptFor,
                            onPrimaryAction = {
                                when (displayedStatus) {
                                    EstimateStatus.COUNTING,
                                    EstimateStatus.IDLE_HEADPHONES,
                                    EstimateStatus.WAITING_FOR_HEADPHONES,
                                    EstimateStatus.AMBIGUOUS,
                                    EstimateStatus.MEDIA_PAUSED -> {
                                        TrackingService.pause(context)
                                        toast(
                                            "统计已暂停；恢复后自恢复时刻起计时。",
                                            actionLabel = "撤销",
                                            action = { attemptStart("已撤销暂停，继续统计。") },
                                        )
                                    }

                                    EstimateStatus.USER_PAUSED -> {
                                        if (!notificationsEnabled) toast("需通知权限；授予通知权限后方可继续统计。")
                                        attemptStart("统计已继续，自当前时刻起计时。")
                                    }

                                    EstimateStatus.INTERRUPTED -> {
                                        if (!notificationsEnabled) toast("需通知权限；授予通知权限后方可重新开启统计。")
                                        attemptStart("统计已重新开启，自当前时刻起计时。")
                                    }
                                }
                            },
                            onUnknownClick = {
                                sheet = SheetState.Info(
                                    "此处显示“检测到播放但无法确认经耳机输出”的时长。该时段未计入今天的主数字；之后即使状态明确，也不会回填。"
                                )
                            },
                            onHowClick = { sheet = SheetState.Info(null) },
                            onSessionClick = { id -> sheet = SheetState.Session(id, false) },
                            onOpenWeekly = { sheet = SheetState.Weekly },
                            onInviteStart = {
                                TrackingService.startBreak(context)
                            },
                            onInviteDismiss = {
                                TrackingService.dismissInvite(context)
                                toast("本次不再提示。")
                            },
                            onArmedCancel = {
                                TrackingService.acknowledgeReminder(context)
                                toast("已取消空拍准备。")
                            },
                            onFeelingClick = { id -> sheet = SheetState.Feeling(id) },
                            onFeelingPromptDismiss = { id ->
                                dismissedFeelingPromptFor = id
                                toast("可在该段记录中随时补记。")
                            },
                        )

                        Tab.CALENDAR -> CalendarScreen(
                            modifier = Modifier.fillMaxSize(),
                            state = state,
                            now = now,
                            onSessionClick = { id -> sheet = SheetState.Session(id, false) },
                        )

                        Tab.SETTINGS -> SettingsScreen(
                            modifier = Modifier.fillMaxSize(),
                            state = state,
                            nearbyDevicesGranted = nearbyDevicesGranted,
                            notificationsEnabled = notificationsEnabled,
                            transferReceiptTick = transferReceiptTick,
                            onPauseInviteChange = { enabled ->
                                TingkeStore.update { it.copy(pauseInviteOn = enabled) }
                                toast(
                        if (enabled) "已开启：计时段达到 10 分钟后方发出邀请；暂停后等待 10 秒再显示，暂停 90 秒后邀请失效；通话期间不发出邀请。"
                                    else "已关闭：暂停后不再发出空拍邀请。"
                                )
                            },
                            onWeeklyBudgetChange = { minutes ->
                                TingkeStore.update {
                                    it.copy(weeklyBudgetMinutes = minutes.coerceIn(0, MAX_WEEKLY_BUDGET_MINUTES))
                                }
                            },
                            onReminderEnabledChange = { enabled ->
                                if (enabled) {
                                    if (!notificationsEnabled) {
                                        toast("需先授予通知权限，方可设置周信提醒。")
                                        try {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        } catch (_: Exception) {
                                        }
                                    } else {
                                        applyReminder(
                                            true,
                                            state.weeklyReminderDay,
                                            state.weeklyReminderHour,
                                            "已开启：每${WeeklyReminderTime.describe(state.weeklyReminderDay, state.weeklyReminderHour)} 本地提醒（可能被系统延迟）。",
                                        )
                                    }
                                } else {
                                    applyReminder(false, state.weeklyReminderDay, state.weeklyReminderHour, "已关闭周信提醒。")
                                }
                            },
                            onReminderDayChange = { day ->
                                applyReminder(
                                    state.weeklyReminderEnabled,
                                    day,
                                    state.weeklyReminderHour,
                                    "提醒时间：每${WeeklyReminderTime.describe(day, state.weeklyReminderHour)}",
                                )
                            },
                            onReminderHourChange = { hour ->
                                applyReminder(
                                    state.weeklyReminderEnabled,
                                    state.weeklyReminderDay,
                                    hour,
                                    "提醒时间：每${WeeklyReminderTime.describe(state.weeklyReminderDay, hour)}",
                                )
                            },
                            onDeviceNamesChange = { enabled ->
                                if (enabled) {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                        TingkeStore.update { it.copy(captureDeviceNames = true) }
                                        toast("已开启耳机名称记录：仅保存名称，不保存地址或 MAC。")
                                    } else {
                                        nearbyPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                    }
                                } else {
                                    TingkeStore.update { it.copy(captureDeviceNames = false) }
                                    toast("已关闭耳机名称记录：此后不再采集名称，已有记录保留。")
                                }
                            },
                            onAutoResumeChange = { enabled ->
                                TingkeStore.update { it.copy(autoResumeOnBoot = enabled) }
                                toast(
                                    if (enabled) "已开启：重启手机后，若通知仍可见，将自动恢复统计。"
                                    else "已关闭：重启手机后需手动开启统计。"
                                )
                            },
                            onHeadsetPromptChange = { enabled ->
                                if (enabled) {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                                        TingkeStore.update { it.copy(headsetPromptEnabled = true) }
                                        toast("已开启蓝牙耳机连接提示：仅使用连接事件，不保存地址或 MAC。")
                                    } else {
                                        promptPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                    }
                                } else {
                                    TingkeStore.update { it.copy(headsetPromptEnabled = false) }
                                    HeadsetPromptNotifier.cancel(context)
                                    toast("已关闭蓝牙耳机连接提示：耳机连接时不再弹出确认框。")
                                }
                            },
                            liveUpdatesAllowed = liveUpdatesAllowed,
                            onLiveUpdateChange = { enabled ->
                                TingkeStore.update { it.copy(liveUpdateEnabled = enabled) }
                                val threshold = TingkeStore.state.value.liveUpdateThresholdMinutes
                                toast(
                                    when {
                                        !enabled -> "已关闭连续聆听提醒：达到阈值时不再提醒。"
                                        liveUpdatesAllowed -> "已开启：连续聆听达到 $threshold 分钟后发出提醒，并可一键准备空拍；实时更新是否展示由系统决定。"
                                        else -> "已开启：达到 $threshold 分钟后通过通知发出提醒，并可一键准备空拍；系统未允许实时更新时仍发送通知，亦可点按“打开系统实时更新设置”。"
                                    }
                                )
                            },
                            onLiveUpdateThresholdChange = { minutes ->
                                TingkeStore.update {
                                    it.copy(
                                        liveUpdateThresholdMinutes = minutes.coerceIn(
                                            MIN_LIVE_UPDATE_THRESHOLD_MINUTES,
                                            MAX_LIVE_UPDATE_THRESHOLD_MINUTES,
                                        )
                                    )
                                }
                            },
                            onOpenLiveUpdateSettings = {
                                if (Build.VERSION.SDK_INT < 36) {
                                    toast("当前系统低于 Android 16，不支持实时更新。")
                                } else {
                                    try {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    } catch (_: ActivityNotFoundException) {
                                        toast("此设备未提供实时更新的系统设置入口。")
                                    } catch (_: Exception) {
                                        toast("无法打开系统实时更新设置。")
                                    }
                                }
                            },
                            onExportDiagnostics = {
                                DiagnosticsLog.event("ui", "diagnostics_export_requested")
                                val name = "tingke-diagnostics-" +
                                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".txt"
                                diagnosticsExportLauncher.launch(name)
                            },
                            onExportClick = { sheet = SheetState.ExportConfirm },
                            onImportClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            onClearClick = { sheet = SheetState.ClearConfirm },
                            onAboutClick = { sheet = SheetState.Accuracy },
                            onFeelingInfoClick = { sheet = SheetState.FeelingEvidence },
                            onVolumeInfoClick = { sheet = SheetState.VolumeEvidence },
                        )
                    }
                    }
                }

                AnimatedVisibility(
                    visible = snackbar != null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier.fillMaxWidth().testTag("toast")
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                snackbar?.text ?: "",
                                Modifier.weight(1f).padding(vertical = 6.dp),
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                            )
                            val currentSnackbar = snackbar
                            if (currentSnackbar?.actionLabel != null) {
                                TextButton(
                                    onClick = {
                                        val action = currentSnackbar.onAction
                                        snackbar = null
                                        action?.invoke()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("toastAction"),
                                ) {
                                    Text(
                                        currentSnackbar.actionLabel,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.inversePrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (breaking) {
            BreakDialog(
                remaining = breakRemainingSec ?: BREAK_SECONDS,
                onEarlyExit = {
                    TrackingService.cancelBreak(context)
                    toast("已取消本次空拍，不计入记录。")
                },
            )
        }

        val currentSheet = sheet
        if (currentSheet != null) {
            SheetHost(
                sheet = currentSheet,
                state = state,
                now = now,
                today = today,
                week = week,
                status = displayedStatus,
                onClose = { sheet = null },
                onNavigate = { sheet = it },
                onExportConfirm = {
                    sheet = null
                    exportLauncher.launch("tingke-export-${TingkeTime.dayKey(System.currentTimeMillis()).replace("-", "")}.json")
                },
                onClearConfirm = {
                    sheet = null
                    TingkeStore.clearAllData()
                    dismissedFeelingPromptFor = null
                    toast("本机记录已清空。")
                },
                onImportConfirm = { payload ->
                    sheet = null
                    applyImportPayload(payload)
                },
                onInfo = { first -> sheet = SheetState.Info(first) },
                onOpenFeeling = { id -> sheet = SheetState.Feeling(id) },
                toast = { message -> toast(message) },
            )
        }
    }
}

@Composable
private fun TingkeNavigationBar(tab: Tab, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surfaceContainer, tonalElevation = 0.dp) {
        NavigationBarItem(
            selected = tab == Tab.TODAY,
            onClick = { onSelect(Tab.TODAY) },
            icon = { Icon(Icons.Default.Home, contentDescription = null) },
            label = { Text("今天", fontWeight = if (tab == Tab.TODAY) FontWeight.Bold else FontWeight.Medium) },
            modifier = Modifier.testTag("tab-today"),
            colors = navItemColors(colors),
        )
        NavigationBarItem(
            selected = tab == Tab.CALENDAR,
            onClick = { onSelect(Tab.CALENDAR) },
            icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
            label = { Text("日历", fontWeight = if (tab == Tab.CALENDAR) FontWeight.Bold else FontWeight.Medium) },
            modifier = Modifier.testTag("tab-calendar"),
            colors = navItemColors(colors),
        )
        NavigationBarItem(
            selected = tab == Tab.SETTINGS,
            onClick = { onSelect(Tab.SETTINGS) },
            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
            label = { Text("设置", fontWeight = if (tab == Tab.SETTINGS) FontWeight.Bold else FontWeight.Medium) },
            modifier = Modifier.testTag("tab-settings"),
            colors = navItemColors(colors),
        )
    }
}

@Composable
private fun navItemColors(colors: ColorScheme) = NavigationBarItemDefaults.colors(
    selectedIconColor = colors.onSecondaryContainer,
    selectedTextColor = colors.onSurface,
    indicatorColor = colors.secondaryContainer,
    unselectedIconColor = colors.onSurfaceVariant,
    unselectedTextColor = colors.onSurfaceVariant,
)

@Composable
private fun BrandBar(tab: Tab) {
    val colors = MaterialTheme.colorScheme
    val tips = HealthListeningTips.all
    var tipIndex by rememberSaveable { mutableIntStateOf(HealthListeningTips.initialIndex()) }
    var lastTabOrdinal by rememberSaveable { mutableIntStateOf(tab.ordinal) }
    // Like a "一言" line: random start, then advance on every tab switch or tap.
    LaunchedEffect(tab) {
        if (tab.ordinal != lastTabOrdinal) {
            tipIndex = HealthListeningTips.nextIndex(tipIndex)
            lastTabOrdinal = tab.ordinal
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = TingkeDimens.TopBarHeight)
            .padding(start = TingkeDimens.PageHorizontal, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_brand_dial),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(TingkeDimens.BrandIconSize),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "听刻",
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = TingkeDimens.TouchTarget)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = I18n.translate("更换一条健康聆听提示"),
                ) {
                    tipIndex = HealthListeningTips.nextIndex(tipIndex)
                }
                .padding(horizontal = 4.dp)
                .testTag("brandHealthTip"),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = tips[tipIndex],
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                fontSize = TingkeType.LabelSp,
                lineHeight = TingkeType.LabelLineSp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/* ============================== Today ============================== */

private data class HeroCopy(val state: String, val note: String, val action: String)

private fun heroCopy(status: EstimateStatus, notificationsEnabled: Boolean): HeroCopy {
    val state = when (status) {
        EstimateStatus.COUNTING -> "计时中 · 估算"
        EstimateStatus.IDLE_HEADPHONES -> "已连接 · 等待播放"
        EstimateStatus.WAITING_FOR_HEADPHONES -> "等待耳机"
        EstimateStatus.AMBIGUOUS -> "检测到播放 · 未确认"
        EstimateStatus.MEDIA_PAUSED -> "媒体已暂停"
        EstimateStatus.USER_PAUSED -> "统计已暂停"
        EstimateStatus.INTERRUPTED -> "统计中断"
    }
    val action = when (status) {
        EstimateStatus.USER_PAUSED -> "继续统计"
        EstimateStatus.INTERRUPTED -> "重新开启统计"
        else -> "暂停统计"
    }
    return HeroCopy(state, TodayPresentation.stateNote(status, notificationsEnabled), action)
}

internal data class HeroPalette(
    val container: Color,
    val content: Color,
    val link: Color,
    val dot: Color,
    val divider: Color,
    val chipBackground: Color,
)

/**
 * Pure target palette for a hero state. Colored containers use their paired on-container role
 * for links/dots too: `primary`/`secondary`/`tertiary` are meant for the page surface, and on
 * a dynamic-dark primaryContainer (which can be light on some OEMs) they become unreadable.
 */
internal fun heroPaletteTarget(status: EstimateStatus, c: ColorScheme): HeroPalette = when (status) {
    EstimateStatus.COUNTING -> HeroPalette(
        c.primaryContainer, c.onPrimaryContainer, c.onPrimaryContainer, c.onPrimaryContainer,
        c.onPrimaryContainer.copy(alpha = 0.13f), c.surface.copy(alpha = 0.34f),
    )

    EstimateStatus.IDLE_HEADPHONES, EstimateStatus.MEDIA_PAUSED -> HeroPalette(
        c.secondaryContainer, c.onSecondaryContainer, c.onSecondaryContainer, c.onSecondaryContainer,
        c.onSecondaryContainer.copy(alpha = 0.13f), c.surface.copy(alpha = 0.34f),
    )

    EstimateStatus.AMBIGUOUS -> HeroPalette(
        c.tertiaryContainer, c.onTertiaryContainer, c.onTertiaryContainer, c.onTertiaryContainer,
        c.onTertiaryContainer.copy(alpha = 0.14f), c.surface.copy(alpha = 0.34f),
    )

    EstimateStatus.USER_PAUSED, EstimateStatus.INTERRUPTED, EstimateStatus.WAITING_FOR_HEADPHONES -> HeroPalette(
        c.surfaceContainerHigh, c.onSurface, c.primary, c.outline,
        c.outlineVariant, c.surface,
    )
}

@Composable
private fun heroPalette(status: EstimateStatus): HeroPalette {
    val c = MaterialTheme.colorScheme
    val target = heroPaletteTarget(status, c)
    // Soft colour morph when the hero changes state (counting / paused / ambiguous / idle).
    // 220–260 ms is long enough to read as motion, short enough not to delay the status text.
    val container by animateColorAsState(target.container, tween(TingkeMotion.HERO_CONTAINER_MS), label = "heroContainer")
    val content by animateColorAsState(target.content, tween(TingkeMotion.HERO_CONTENT_MS), label = "heroContent")
    val link by animateColorAsState(target.link, tween(TingkeMotion.HERO_ACCENT_MS), label = "heroLink")
    val dot by animateColorAsState(target.dot, tween(TingkeMotion.HERO_ACCENT_MS), label = "heroDot")
    val divider by animateColorAsState(target.divider, tween(TingkeMotion.HERO_ACCENT_MS), label = "heroDivider")
    val chipBackground by animateColorAsState(target.chipBackground, tween(TingkeMotion.HERO_CONTENT_MS), label = "heroChip")
    return HeroPalette(container, content, link, dot, divider, chipBackground)
}

@Composable
private fun TodayScreen(
    modifier: Modifier,
    state: PersistedState,
    today: TodayStats,
    week: WeekStats,
    now: Long,
    status: EstimateStatus,
    notificationsEnabled: Boolean,
    showInvite: Boolean,
    breakArmed: Boolean,
    todayRange: FeelingEstimate.Range,
    todayVolume: VolumeEstimate.Result,
    todayMultiFactor: MultiFactorEstimate.Result,
    dismissedFeelingPromptFor: String?,
    onPrimaryAction: () -> Unit,
    onUnknownClick: () -> Unit,
    onHowClick: () -> Unit,
    onSessionClick: (String) -> Unit,
    onOpenWeekly: () -> Unit,
    onInviteStart: () -> Unit,
    onInviteDismiss: () -> Unit,
    onArmedCancel: () -> Unit,
    onFeelingClick: (String) -> Unit,
    onFeelingPromptDismiss: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val todayKey = TingkeTime.dayKey(now)
    val feelingsBySession = remember(state.feelings) { state.feelings.associateBy { it.sessionId } }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = TingkeDimens.PageHorizontal),
    ) {
        Column(Modifier.padding(horizontal = TingkeDimens.TitleInset)) {
            Text(
                TingkeTime.dateLine(now),
                fontSize = TingkeType.CaptionSp,
                lineHeight = TingkeType.CaptionLineSp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "今天",
                fontSize = TingkeType.PageTitleSp,
                lineHeight = TingkeType.PageTitleLineSp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
        Spacer(Modifier.height(TingkeDimens.SectionGap))

        HeroCard(
            status = status,
            today = today,
            todayRange = todayRange,
            now = now,
            notificationsEnabled = notificationsEnabled,
            todayVolume = todayVolume,
            todayMultiFactor = todayMultiFactor,
            currentDeviceName = state.sessions.lastOrNull { it.endMs == null }?.deviceName,
            continuousGuidance = ListeningGuidance.continuousGuidance(
                status = status,
                continuousMs = state.openSessions.maxOfOrNull { it.countedMs } ?: 0L,
                thresholdMinutes = state.liveUpdateThresholdMinutes,
                reminderEnabled = state.liveUpdateEnabled,
                armed = breakArmed,
            ),
            onPrimaryAction = onPrimaryAction,
            onUnknownClick = onUnknownClick,
        )

        val pendingFeelingSession = state.sessions
            .filter { s ->
                s.endMs != null && s.countedMs > 0L &&
                    s.endMs >= now - FEELING_PROMPT_WINDOW_MS &&
                    TingkeTime.dayKey(s.startMs) == todayKey &&
                    feelingsBySession[s.id] == null
            }
            .maxByOrNull { it.endMs ?: 0L }
        // Single optional-card slot: invite first; the feeling prompt waits without being dismissed.
        Spacer(Modifier.height(16.dp))
        if (breakArmed) {
            ArmedBreakCard(onCancel = onArmedCancel)
            Spacer(Modifier.height(12.dp))
        }
        if (showInvite && !breakArmed) {
            InviteCard(onStart = onInviteStart, onDismiss = onInviteDismiss)
            Spacer(Modifier.height(12.dp))
        }
        if (TodayPresentation.shouldShowFeelingPrompt(showInvite || breakArmed, pendingFeelingSession?.id, dismissedFeelingPromptFor) &&
            pendingFeelingSession != null
        ) {
            FeelingPromptCard(
                session = pendingFeelingSession,
                onRecord = { onFeelingClick(pendingFeelingSession.id) },
                onLater = { onFeelingPromptDismiss(pendingFeelingSession.id) },
            )
            Spacer(Modifier.height(12.dp))
        }

        // Today's record list.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "今天的记录",
                fontSize = 16.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onHowClick,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("howLink"),
            ) {
                Text("计时规则", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = colors.primary)
            }
        }

        val todaySessions = state.sessions
            .filter { TingkeTime.dayKey(it.startMs) == todayKey && (it.endMs == null || it.countedMs > 0) }
            .sortedBy { it.startMs }
        val todayBreaks = state.breaks.filter { TingkeTime.dayKey(it.atMs) == todayKey }.sortedBy { it.atMs }

        Column(Modifier.testTag("sessionList")) {
            if (todaySessions.isEmpty() && todayBreaks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(TingkeDimens.CardCorner),
                    color = colors.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("todayEmptyState"),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(TingkeDimens.IconBadge).clip(CircleShape)
                                .background(colors.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_headphones),
                                contentDescription = null,
                                tint = colors.onSecondaryContainer,
                                modifier = Modifier.size(TingkeDimens.IconBadgeGlyph),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "今日暂无记录",
                                fontSize = TingkeType.CardTitleSp,
                                lineHeight = TingkeType.CardTitleLineSp,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "开始播放并经耳机输出后，此处显示首段估算。",
                                fontSize = TingkeType.CaptionSp,
                                lineHeight = TingkeType.CaptionLineRelaxedSp,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                DeviceSessionGroupList(
                    sessions = todaySessions,
                    feelings = state.feelings,
                    onSessionClick = onSessionClick,
                    modifier = Modifier.fillMaxWidth().testTag("todaySessionGroups"),
                    newestFirst = true,
                )
                todayBreaks.forEach { br ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = colors.onSurface, fontWeight = FontWeight.Medium, fontSize = 13.sp)) {
                                    append(TingkeTime.hhmm(br.atMs))
                                }
                                append(I18n.translate("   主动空拍 30 秒（自报）"))
                            },
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        )
                        TextButton(
                            onClick = { TingkeStore.removeBreak(br.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("undoBreak"),
                        ) {
                            Text("撤销", fontSize = 12.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        WeeklyCard(
            week = week,
            state = state,
            now = now,
            onClick = onOpenWeekly,
        )
        Spacer(Modifier.height(20.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroCard(
    status: EstimateStatus,
    today: TodayStats,
    todayRange: FeelingEstimate.Range,
    now: Long,
    notificationsEnabled: Boolean,
    todayVolume: VolumeEstimate.Result,
    todayMultiFactor: MultiFactorEstimate.Result,
    currentDeviceName: String?,
    continuousGuidance: String?,
    onPrimaryAction: () -> Unit,
    onUnknownClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = heroPalette(status)
    val copy = heroCopy(status, notificationsEnabled)
    val coverage = coverageLabel(today, status)
    var experimentalExpanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (experimentalExpanded) 90f else 0f,
        animationSpec = tween(TingkeMotion.CHEVRON_MS),
        label = "experimentalChevron",
    )
    val volumeNote = TodayPresentation.volumeNote(
        showVolumeEstimate = true,
        totalSessions = if (todayVolume.softwareMs == 0L) 0 else todayVolume.totalSessions,
        hasSample = todayVolume.hasSample,
        softwareLabel = TingkeTime.fmtShort(todayVolume.softwareMs),
        equivalentLabel = if (todayVolume.hasCalibratedExposure) TingkeTime.fmtShort(todayVolume.anchorEquivalentMs) else null,
    )
    val exposureNote = TodayPresentation.exposureNote(
        showVolumeEstimate = true,
        calibratedSessions = todayVolume.calibratedSessions,
        totalSessions = if (todayVolume.softwareMs == 0L) 0 else todayVolume.totalSessions,
        estimatedAverageSplDb = todayVolume.estimatedAverageSplDb,
        estimatedExposurePa2h = todayVolume.estimatedExposurePa2h,
    )

    Surface(
        shape = RoundedCornerShape(TingkeDimens.HeroCorner),
        color = palette.container,
        contentColor = palette.content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.HeroPadding)) {
            // Chip + boundary tag share one line when they fit and wrap naturally on 320dp,
            // long English labels, or large font scales; the chip is never squeezed to zero width.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = palette.chipBackground,
                    shape = RoundedCornerShape(TingkeDimens.ChipCorner),
                    border = BorderStroke(1.dp, palette.divider),
                ) {
                    Row(
                        Modifier.padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                            .heightIn(min = TingkeDimens.ChipMinHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(palette.dot))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            copy.state,
                            fontSize = TingkeType.CaptionSp,
                            lineHeight = TingkeType.CaptionLineSp,
                            fontWeight = FontWeight.Medium,
                            color = palette.content,
                            modifier = Modifier.testTag("heroState"),
                        )
                    }
                }
                Text(
                    TodayPresentation.BOUNDARY_TAG,
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineSp,
                    color = palette.content,
                    textAlign = TextAlign.End,
                    modifier = Modifier.testTag("heroBoundary"),
                )
            }

            Spacer(Modifier.height(TingkeDimens.SectionGapLarge))
            Text(
                "估算耳机播放时长",
                fontSize = TingkeType.BodySp,
                lineHeight = TingkeType.BodyLineSp,
                fontWeight = FontWeight.Medium,
                color = palette.content,
            )
            if (currentDeviceName != null) {
                Text(
                    "当前设备 · $currentDeviceName",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineSp,
                    color = palette.content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp).testTag("heroDevice"),
                )
            }
            HeroTimeText(effectiveMs = today.effectiveMs, color = palette.content)
            Text(
                I18n.translate(copy.note),
                fontSize = TingkeType.CaptionSp,
                lineHeight = TingkeType.CaptionLineRelaxedSp,
                color = palette.content,
                modifier = Modifier.padding(top = 6.dp).testTag("heroNote"),
            )
            if (continuousGuidance != null) {
                Text(
                    I18n.translate(continuousGuidance),
                    fontSize = TingkeType.LabelSp,
                    lineHeight = TingkeType.LabelLineRelaxedSp,
                    fontWeight = FontWeight.Medium,
                    color = palette.link,
                    modifier = Modifier.padding(top = 8.dp).testTag("continuousGuidance"),
                )
            }
            TextButton(
                onClick = { experimentalExpanded = !experimentalExpanded },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                modifier = Modifier
                    .heightIn(min = TingkeDimens.TouchTarget)
                    .semantics {
                        stateDescription = I18n.translate(if (experimentalExpanded) "已展开" else "已折叠")
                    }
                    .testTag("experimentalToggle"),
            ) {
                Text(
                    if (experimentalExpanded) "收起试验数据" else "查看试验数据（试验性估算）",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    fontWeight = FontWeight.Medium,
                    color = palette.link,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = palette.link,
                    modifier = Modifier.size(TingkeDimens.IconChevron).rotate(chevronRotation),
                )
            }
            AnimatedVisibility(
                visible = experimentalExpanded,
                enter = expandVertically(animationSpec = tween(TingkeMotion.EXPAND_MS), expandFrom = Alignment.Top) +
                    fadeIn(tween(TingkeMotion.EXPAND_FADE_MS)),
                exit = shrinkVertically(animationSpec = tween(TingkeMotion.COLLAPSE_MS), shrinkTowards = Alignment.Top) +
                    fadeOut(tween(TingkeMotion.COLLAPSE_FADE_MS)),
            ) {
                Column(Modifier.fillMaxWidth().padding(bottom = 4.dp).testTag("experimentalDetails")) {
                    if (volumeNote != null) {
                        Text(
                            I18n.translate(volumeNote),
                            fontSize = TingkeType.LabelSp,
                            lineHeight = TingkeType.LabelLineRelaxedSp,
                            color = palette.content,
                        )
                    }
                    if (exposureNote != null) {
                        Text(
                            I18n.translate(exposureNote),
                            fontSize = TingkeType.LabelSp,
                            lineHeight = TingkeType.LabelLineRelaxedSp,
                            color = palette.content,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    } else if (todayVolume.hasSample) {
                        Text(
                            "尚未匹配有效校准，未计算暴露当量或估算 dB。可在“设置 → 音量校准（试验）”中查看。",
                            fontSize = TingkeType.LabelSp,
                            lineHeight = TingkeType.LabelLineRelaxedSp,
                            color = palette.content,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (todayRange.hasFeeling) {
                        Text(
                            "听后感估算（试验）：" + I18n.translate(feelingRangeLabel(todayRange)),
                            fontSize = TingkeType.LabelSp,
                            lineHeight = TingkeType.LabelLineRelaxedSp,
                            color = palette.content,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    if (todayMultiFactor.hasFeeling) {
                        Text(
                            "多维共同加权（试验）：" + I18n.translate(multiFactorRangeLabel(todayMultiFactor)),
                            fontSize = TingkeType.LabelSp,
                            lineHeight = TingkeType.LabelLineRelaxedSp,
                            color = palette.content,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Text(
                        "以上均为试验性估算，不是实测 dB、声剂量或安全阈值，不构成医疗建议。",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineRelaxedSp,
                        color = palette.content,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                thickness = 1.dp,
                color = palette.divider,
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(I18n.translate("记录时段 ")) }
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(I18n.translate(coverage)) }
                    },
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineSp,
                    color = palette.content,
                    modifier = Modifier.testTag("coverageText"),
                )
                Spacer(Modifier.weight(1f))
                if (TingkeTime.minutesOf(today.unconfirmedMs) > 0L) {
                    TextButton(
                        onClick = onUnknownClick,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.heightIn(min = TingkeDimens.TouchTarget).testTag("unknownBtn"),
                    ) {
                        Text(
                            "未确认 ${TingkeTime.minutesOf(today.unconfirmedMs)} 分钟 ›",
                            fontSize = TingkeType.CaptionSp,
                            lineHeight = TingkeType.CaptionLineSp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.link,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            val pauseAction = status != EstimateStatus.USER_PAUSED && status != EstimateStatus.INTERRUPTED
            Button(
                onClick = onPrimaryAction,
                modifier = Modifier.fillMaxWidth().heightIn(min = TingkeDimens.HeroActionMinHeight).testTag("primaryAction"),
                shape = RoundedCornerShape(TingkeDimens.HeroActionCorner),
                colors = if (pauseAction) {
                    ButtonDefaults.buttonColors(
                        containerColor = colors.surface.copy(alpha = 0.86f),
                        contentColor = colors.onSurface,
                    )
                } else {
                    ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)
                },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(copy.action, fontSize = TingkeType.BodySp, lineHeight = TingkeType.BodyLineSp, fontWeight = FontWeight.Medium)
            }
            val actionHint = when (status) {
                EstimateStatus.USER_PAUSED -> "从当前时刻继续，不补记暂停时段。"
                EstimateStatus.INTERRUPTED -> "从当前时刻重新开始，不补记中断时段。"
                else -> "不暂停媒体播放"
            }
            Text(
                I18n.translate(actionHint),
                fontSize = TingkeType.CaptionSp,
                lineHeight = TingkeType.CaptionLineSp,
                color = palette.content,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("primaryActionHint"),
            )
        }
    }
}

@Composable
private fun HeroTimeText(
    effectiveMs: Long,
    color: Color,
    description: String = "今天估算耳机播放 ${TingkeTime.fmtHero(effectiveMs)}",
) {
    val mins = TingkeTime.minutesOf(effectiveMs)
    val text = buildAnnotatedString {
        if (mins < 1) {
            withStyle(SpanStyle(fontSize = TingkeType.HeroHourSp, fontWeight = FontWeight.Medium)) { append(I18n.translate("不足 1")) }
            withStyle(SpanStyle(fontSize = TingkeType.HeroUnitSp, fontWeight = FontWeight.Normal)) { append(I18n.translate(" 分钟")) }
        } else if (mins < 60) {
            withStyle(SpanStyle(fontSize = TingkeType.HeroNumberSp, fontWeight = FontWeight.Medium)) { append("$mins") }
            withStyle(SpanStyle(fontSize = TingkeType.HeroUnitSp, fontWeight = FontWeight.Normal)) { append(I18n.translate(" 分钟")) }
        } else {
            val h = mins / 60
            val m = mins % 60
            withStyle(SpanStyle(fontSize = TingkeType.HeroNumberSp, fontWeight = FontWeight.Medium)) { append("$h") }
            withStyle(SpanStyle(fontSize = TingkeType.HeroUnitSp, fontWeight = FontWeight.Normal)) { append(I18n.translate(" 小时 ")) }
            withStyle(SpanStyle(fontSize = TingkeType.HeroHourSp, fontWeight = FontWeight.Medium)) { append(if (m < 10) "0$m" else "$m") }
            withStyle(SpanStyle(fontSize = TingkeType.HeroUnitSp, fontWeight = FontWeight.Normal)) { append(I18n.translate(" 分钟")) }
        }
    }
    Text(
        text = text,
        color = color,
        style = TextStyle(
            fontSize = TingkeType.HeroNumberSp,
            lineHeight = TingkeType.HeroLineHeightSp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
        ),
        modifier = Modifier.testTag("heroTime").semantics { contentDescription = I18n.translate(description) },
    )
}

private fun multiFactorRangeLabel(result: MultiFactorEstimate.Result): String {
    if (!result.widened) return TingkeTime.fmtShort(result.lowMs)
    val lowMin = MultiFactorEstimate.lowDisplayMinutes(result.lowMs)
    val highMin = MultiFactorEstimate.highDisplayMinutesCeil(result.highMs)
    return if (highMin < 60) {
        val lowLabel = if (lowMin < 1) "不足 1" else "$lowMin"
        "$lowLabel–$highMin 分钟当量"
    } else {
        "${TingkeTime.fmtShort(result.lowMs)}–${fmtWholeMinutes(highMin.toInt())}当量"
    }
}

@Composable
private fun ArmedBreakCard(onCancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(TingkeDimens.InviteCorner),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("armedBreakCard"),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = TingkeDimens.InvitePadding, end = TingkeDimens.InvitePadding, top = 13.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(TingkeDimens.IconBadge).clip(CircleShape).background(colors.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("30", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "到点提醒 · 暂停即开始",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        color = colors.onSecondaryContainer,
                    )
                    Text(
                        "空拍准备好了",
                        fontSize = TingkeType.CardTitleSp,
                        lineHeight = TingkeType.CardTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSecondaryContainer,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                    Text(
                        "暂停播放后，30 秒空拍自动开始；应用不代为暂停媒体。",
                        fontSize = TingkeType.LabelSp,
                        lineHeight = TingkeType.LabelLineRelaxedSp,
                        color = colors.onSecondaryContainer,
                    )
                    Text(
                        "仅实际暂停后的 30 秒计入；2 分钟内未暂停则自动取消。",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        color = colors.onSecondaryContainer,
                    )
                }
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.align(Alignment.End).heightIn(min = TingkeDimens.TouchTarget).testTag("cancelArmedBreak"),
                contentPadding = PaddingValues(horizontal = 12.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSecondaryContainer),
            ) {
                Text("取消准备", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun InviteCard(onStart: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(TingkeDimens.InviteCorner),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth().testTag("inviteCard"),
    ) {
        Column(Modifier.fillMaxWidth().padding(start = TingkeDimens.InvitePadding, end = TingkeDimens.InvitePadding, top = 13.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(TingkeDimens.IconBadge).clip(CircleShape).background(colors.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("30", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "暂停后的可选邀请 · 可在设置中关闭",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        color = colors.onSecondaryContainer,
                    )
                    Text(
                        "已暂停，可留出 30 秒空拍。",
                        fontSize = TingkeType.CardTitleSp,
                        lineHeight = TingkeType.CardTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSecondaryContainer,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                    Text(
                        "非强制要求；需要时可随时继续聆听。",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        color = colors.onSecondaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).heightIn(min = TingkeDimens.TouchTarget).testTag("dismissInvite"),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSecondaryContainer),
                ) {
                    Text("本次略过", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onStart,
                    modifier = Modifier.weight(1f).heightIn(min = TingkeDimens.TouchTarget).testTag("startBreak"),
                    shape = RoundedCornerShape(TingkeDimens.InviteCorner),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                ) {
                    Text("开始空拍", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
internal fun SessionRow(session: ListeningSession, hasFeeling: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val endLabel = session.endMs?.let { TingkeTime.hhmm(it) } ?: I18n.translate("现在")
    val corrected = session.correctedMs > 0
    val open = session.endMs == null
    val kindLabel = I18n.translate(session.kind.label)
    val title = if (session.deviceName != null) "$kindLabel · ${session.deviceName}" else kindLabel

    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag("sessionRow"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(if (open) colors.primary else colors.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_headphones),
                    contentDescription = null,
                    tint = if (open) colors.onPrimary else colors.onSecondaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    "${TingkeTime.hhmm(session.startMs)}–$endLabel" + if (hasFeeling) I18n.translate(" · 已记听后感") else "",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    sideDurationLabel(session),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (corrected) colors.onSurfaceVariant else colors.onSurface,
                    textDecoration = if (corrected) TextDecoration.LineThrough else null,
                )
                Spacer(Modifier.height(1.dp))
                if (corrected) {
                    Text(
                        "−${(session.correctedMs / MINUTE_MS.toFloat()).roundToInt()} 分 · 已调整",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.error,
                    )
                } else {
                    Text(
                        if (open) "计时中" else "已结算",
                        fontSize = TingkeType.CaptionSp,
                        lineHeight = TingkeType.CaptionLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = colors.outlineVariant)
    }
}

private fun sideDurationLabel(session: ListeningSession): String {
    if (session.endMs == null) return liveDuration(session.countedMs)
    val mins = TingkeTime.minutesOf(session.countedMs)
    return if (mins < 1) "不足 1 分" else "≈ $mins 分"
}

private fun liveDuration(ms: Long): String {
    val s = max(0L, ms / 1000)
    val h = s / 3600
    val m = (s % 3600) / 60
    val r = s % 60
    return if (h > 0) "$h:${pad2(m)}:${pad2(r)}" else "${pad2(m)}:${pad2(r)}"
}

private fun pad2(v: Long): String = if (v < 10) "0$v" else "$v"

@Composable
private fun WeeklyCard(week: WeekStats, state: PersistedState, now: Long, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val anchor = state.weeklyAnchor?.takeIf { Statistics.anchorAppliesToThisWeek(state, now) }
    val optOut = Statistics.optOutAppliesToThisWeek(state, now)
    val headline = if (week.coveredDays > 0) "最近 7 天估算 ${TingkeTime.fmtShort(week.totalMs)}" else "最近 7 天暂无记录"
    val sub = when {
        optOut -> "下周不再询问 · 可随时回看"
            anchor != null -> "已记录：若 $anchor，则先留出 30 秒空拍。"
        else -> "无推送 · 可随时回看"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).testTag("openWeeklyLetter"),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = TingkeDimens.CardPadding, end = 14.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("给这一周的一封信", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
                Text(
                    headline,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier.testTag("weekTeaserHeadline"),
                )
                Text(
                    sub,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.testTag("weekTeaserSub"),
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(TingkeDimens.IconBadge).clip(RoundedCornerShape(12.dp)).background(colors.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_mail),
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(TingkeDimens.IconBadgeGlyph),
                )
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(TingkeDimens.IconInline),
            )
        }
    }
}

private fun coverageLabel(today: TodayStats, status: EstimateStatus): String {
    val start = today.coverageStartMs ?: return I18n.translate("未开始")
    val running = status != EstimateStatus.USER_PAUSED && status != EstimateStatus.INTERRUPTED
    val end = if (running) I18n.translate("现在") else (today.coverageLastMs?.let { TingkeTime.hhmm(it) } ?: "—")
    return "${TingkeTime.hhmm(start)}–$end"
}

/** Stored values stay stable for export/import compatibility; only the visible wording changes. */
private fun correctionReasonDisplay(raw: String?): String = when (raw) {
    "没在听" -> "未在聆听"
    "没戴耳机" -> "未佩戴耳机"
    null, "" -> "未在聆听"
    else -> raw
}

/* ============================== Settings ============================== */

@Composable
private fun TonalButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.secondaryContainer, contentColor = colors.onSecondaryContainer),
    ) {
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    }
}

/* ============================== Onboarding ============================== */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingScreen(onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var step by rememberSaveable { mutableIntStateOf(0) }

    Column(
        Modifier.fillMaxSize().background(colors.surface)
            .statusBarsPadding().navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 14.dp)
            .testTag("onboarding"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("听刻", fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.weight(1f))
            Text("${step + 1} / 3", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant, modifier = Modifier.testTag("obProgress"))
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0 until 3) {
                Box(
                    Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (i <= step) colors.primary else colors.surfaceContainerHighest)
                )
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 28.dp),
        ) {
            Box(
                Modifier.size(112.dp).clip(RoundedCornerShape(32.dp)).background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (step == 1) R.drawable.ic_shield else R.drawable.ic_headphones),
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                    modifier = Modifier.size(68.dp),
                )
            }
            Spacer(Modifier.height(26.dp))

            when (step) {
                0 -> {
                    Text("统计范围", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "本应用仅作估算，不推断实际佩戴状态。",
                        fontSize = TingkeType.OnboardingTitleSp,
                        lineHeight = TingkeType.OnboardingTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "仅当耳机已连接、媒体正在播放且无其他外接音频输出时，方计入“估算耳机播放”。",
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OnboardingEquationSpan("耳机连接")
                        EquationOp("+")
                        OnboardingEquationSpan("媒体播放")
                        EquationOp("−")
                        OnboardingEquationSpan("输出未确认")
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "无法判断是否实际佩戴，也无法得知耳内声压水平和听力状况。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.onSurfaceVariant,
                    )
                }

                1 -> {
                    Text("数据保存方式", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "数据仅保存在本机。",
                        fontSize = TingkeType.OnboardingTitleSp,
                        lineHeight = TingkeType.OnboardingTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "不申请网络权限，不录音，不读取通知内容。无账号、无广告、无分析 SDK。",
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
            OnboardingBullet(if (I18n.isEnglish()) "Off" else "关闭", "自动云备份与换机直传")
                    OnboardingBullet("主动发起", "方可导出或导入文件")
                    OnboardingBullet("随时", "可清空本机全部记录")
                    OnboardingBullet("可选", "记录耳机名称需主动授予“附近设备”权限；听后感仅保存在本机")
                }

                else -> {
                    Text("从一次暂停开始", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "无需打卡，暂停即可。",
                        fontSize = TingkeType.OnboardingTitleSp,
                        lineHeight = TingkeType.OnboardingTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "听刻主要估算耳机播放时长，可在用户暂停后提示留出 30 秒空拍，并每周生成一封信；预算与提醒为可选项。空拍邀请与连续提醒默认关闭。退出应用后统计继续进行；重启手机后，通知可见时自动恢复。",
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    OnboardingCheck("仅统计媒体音频，不含通话")
                    OnboardingCheck("暂停后的空拍邀请默认关闭")
                    OnboardingCheck("连续提醒为可选项，默认关闭；不自动暂停或续播。")
                    OnboardingCheck("常驻通知显示当前状态，支持点按暂停（需通知权限）")
                    OnboardingCheck("重启后自动恢复统计（可在设置中关闭）")
                    OnboardingCheck("听后感属主观记录，不构成声剂量或诊断")
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = { if (step > 0) step -= 1 },
                enabled = step > 0,
                modifier = Modifier.width(92.dp).heightIn(min = 48.dp).testTag("obBack"),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                Text("上一步", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.primary)
            }
            Button(
                onClick = {
                    if (step < 2) step += 1 else onDone()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("obNext"),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            ) {
                Text(if (step == 2) "进入听刻" else "继续", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "听刻仅提供估算，非医疗或测量工具。",
            fontSize = TingkeType.CaptionSp,
            lineHeight = TingkeType.CaptionLineSp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EquationOp(op: String) {
    Text(op, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun OnboardingEquationSpan(text: String) {
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        color = colors.onSecondaryContainer,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(colors.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun OnboardingBullet(bold: String, rest: String) {
    val colors = MaterialTheme.colorScheme
    Column {
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = colors.onSurface)) { append(I18n.translate(bold)) }
                    append(" ")
                    append(I18n.translate(rest))
                },
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnboardingCheck(text: String) {
    val colors = MaterialTheme.colorScheme
    Column {
        HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.Top) {
            Text("✓", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = colors.primary)
            Spacer(Modifier.width(8.dp))
            Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant)
        }
    }
}

/* ============================== 30-second break ============================== */

@Composable
private fun BreakDialog(remaining: Int, onEarlyExit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onEarlyExit,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 14.dp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("breakOverlay"),
        ) {
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("开始空拍", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                Spacer(Modifier.height(6.dp))
                Text("30 秒内无需继续播放。", fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                Spacer(Modifier.height(20.dp))

                val progress = ((BREAK_SECONDS - remaining).toFloat() / BREAK_SECONDS).coerceIn(0f, 1f)
                Box(Modifier.size(172.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 12.dp.toPx()
                        val inset = stroke / 2f
                        val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
                        drawArc(
                            color = colors.surfaceContainerHighest,
                            startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(inset, inset), size = arcSize,
                            style = Stroke(width = stroke),
                        )
                        if (progress > 0f) {
                            drawArc(
                                color = colors.primary,
                                startAngle = -90f, sweepAngle = 360f * progress, useCenter = false,
                                topLeft = androidx.compose.ui.geometry.Offset(inset, inset), size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Text(
                        "$remaining",
                        fontSize = 50.sp,
                        lineHeight = 50.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        modifier = Modifier.testTag("breakTime"),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "实际暂停播放后开始计时；需要继续聆听时可随时退出。",
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onEarlyExit,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("breakResume"),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, colors.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text("继续聆听，退出空拍", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

/* ============================== Sheets ============================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetHost(
    sheet: SheetState,
    state: PersistedState,
    now: Long,
    today: TodayStats,
    week: WeekStats,
    status: EstimateStatus,
    onClose: () -> Unit,
    onNavigate: (SheetState?) -> Unit,
    onExportConfirm: () -> Unit,
    onClearConfirm: () -> Unit,
    onImportConfirm: (ImportPayload) -> Unit,
    onInfo: (String?) -> Unit,
    onOpenFeeling: (String) -> Unit,
    toast: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        scrimColor = colors.scrim.copy(alpha = 0.32f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(bottom = 28.dp).navigationBarsPadding(),
        ) {
            when (sheet) {
                is SheetState.Info -> InfoSheetContent(sheet.firstParagraph, onClose)
                SheetState.Accuracy -> AccuracySheetContent(onClose)
                SheetState.Weekly -> WeeklySheetContent(state, now, today, week, status, onClose)
                is SheetState.Session -> SessionSheetContent(
                    state, sheet.id, sheet.preview, onClose,
                    onSetPreview = { onNavigate(SheetState.Session(sheet.id, it)) },
                    onOpenFeeling = { onOpenFeeling(it) },
                    toast = toast,
                )
                is SheetState.Feeling -> FeelingSheetContent(
                    state = state,
                    sessionId = sheet.sessionId,
                    onClose = onClose,
                    onOpenEvidence = { onNavigate(SheetState.FeelingEvidence) },
                    toast = toast,
                )
                SheetState.FeelingEvidence -> FeelingEvidenceSheetContent(onClose = onClose)
                SheetState.VolumeEvidence -> VolumeEvidenceSheetContent(onClose = onClose)

                SheetState.ClearConfirm -> ClearConfirmContent(onClose, onClearConfirm)
                SheetState.ExportConfirm -> ExportConfirmContent(state, onClose, onExportConfirm)
                is SheetState.ImportConfirm -> ImportConfirmContent(
                    payload = sheet.payload,
                    state = state,
                    onClose = onClose,
                    onConfirm = { onImportConfirm(sheet.payload) },
                    onExportFirst = { onNavigate(SheetState.ExportConfirm) },
                )
            }
        }
    }
}

@Composable
internal fun SheetHeader(title: String, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(48.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
        ) {
        Icon(Icons.Default.Close, contentDescription = I18n.translate("关闭当前面板"), tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
internal fun SheetParagraph(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(bottom = 10.dp),
    )
}

@Composable
internal fun SheetHeading(text: String) {
    Text(
        text,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

@Composable
internal fun SheetSmall(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp),
    )
}

@Composable
internal fun PrimarySheetButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
    ) {
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun SecondarySheetButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        border = BorderStroke(1.dp, colors.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.primary),
    ) {
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun DangerSheetButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer),
    ) {
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun InfoSheetContent(firstParagraph: String?, onClose: () -> Unit) {
    SheetHeader("该数字的计算依据", onClose)
    Spacer(Modifier.height(12.dp))
    SheetParagraph(
        firstParagraph
            ?: "主数字仅累计满足计入条件的时段：耳机已连接、存在媒体播放、仅有单一候选耳机且无其他外接输出。"
    )
    SheetHeading("今天页只显示一个主数字")
    SheetParagraph("大数字始终为实际聆听时长，仅累计满足计入条件的软件估算时段：耳机已连接、正在播放媒体、仅有单一候选耳机且无其他竞争性外接输出。该数值不代表实际佩戴状态或耳内声压，亦不因校准、听后感或试验数据而缩小或替换。")
    SheetHeading("卡片内可展开的试验数据")
    SheetParagraph("听后感估算（试验）：仅对已记录听后感的会话，以软件记录为下界；耳鸣、耳闷、耳内不适各按 无=0 / 轻微=1 / 明显=2 计分，总分 0–6，上界 = 下界 × (1 + min(50%, 10% × 总分))。非声剂量或诊断。")
    SheetParagraph("聆听与暴露（试验）：匹配有效校准时，显示交谈当量（以约 65 dB 交谈为参考，每升高 10 dB 能量×10；未校准段按 1× 计入当量）、估算平均声压级（±15 dB 或更大）及估算声暴露 Pa²h。当量仅为统计口径的估算值，非实测 dB 或安全剂量。")
    SheetParagraph("多维共同加权（试验）：以聆听负荷当量为下界（实际时长与经校准的交谈当量取较大者；未校准时为实际时长），再对已记录听后感的会话按下界 × (1 + min(50%, 10% × 症状总分)) 得到上界，并逐段相加。缺失听后感即不放大；同样不是实测 dB、Pa²h、声剂量或诊断。")
    SheetSmall("上述估算默认折叠于“查看试验数据（试验性估算）”内，是同一份记录的试验性参考，并非更精确的测量，亦不改变主数字；周信与日历始终采用软件记录。详细算法见设置中的“听后感依据 / 聆听与暴露依据”。")
    SheetHeading("不计入的情形")
    SheetParagraph("• 仅有耳机连接而无播放，或仅有播放而无耳机。")
    SheetParagraph("• 存在多个候选输出，或输出归属正在切换。")
    SheetParagraph("• 用户暂停统计、通知权限缺失、服务被终止或设备重启。")
    SheetHeading("不可知范围")
    SheetParagraph("无法判断耳机是否实际佩戴、耳内声压水平及听力状况；本应用非剂量计，亦非医疗工具。")
    SheetSmall("未确认时段单独显示，不纳入主数字；状态恢复后也不回填。")
    Spacer(Modifier.height(16.dp))
    SecondarySheetButton("已了解", onClick = onClose)
}

@Composable
private fun AccuracySheetContent(onClose: () -> Unit) {
    SheetHeader("为何不提供分贝读数？", onClose)
    Spacer(Modifier.height(12.dp))
    SheetParagraph("手机系统音量档位并不等同于耳内声压级。耳机灵敏度、佩戴贴合度、音源与设备输出均会改变实际响度。")
    SheetHeading("示例")
    SheetParagraph("同一研究中，同一副耳塞接入 6 款手机时，首次出现风险提示的音量档实测约为 84–92 dBA，满档约为 106–113 dBA（Kim & Han, 2018）。")
    SheetHeading("据此采用的做法")
    SheetParagraph("仅统计时间，并将其命名为“估算耳机播放”，同时说明其不可知范围；不将时长换算为分贝、剂量或风险评分。")
    SheetParagraph("v0.7.0 起提供“音量校准（试验）”：以主观听感锚点（正常面对面交谈≈65 dB SPL）与系统媒体档位增益，估算当前耳机的档位 dB 与相对能量权重。v0.13.0 起，匹配校准的会话用于估算交谈当量、平均声压级（±15 dB 或更大）与声暴露 Pa²h；实际聆听时长始终为主数字，不因校准而缩小。该结果非实测耳内声压，不用于判断音量安全。")
    SheetParagraph("听后感属主观感受，并非声剂量表。耳鸣与耳闷在噪声暴露后较为常见，但不能据此反推实际声能量暴露量；听刻仅将感受作为保守上界的提示，并始终保留不变的软件记录。")
    SheetParagraph("“空拍”为用户自愿选择的 30 秒间歇行为，不构成听力保护，亦不能用于判断听力是否安全。")
    SheetParagraph("WHO 给出的参考示例（如 80 dB、每周 40 小时）以实际声压为前提，无法仅凭时长外推为个人结论。")
    SheetSmall("本文为简版说明，不构成医疗建议，亦不预测个人听力风险。")
    Spacer(Modifier.height(16.dp))
    SecondarySheetButton("已了解", onClick = onClose)
}

@Composable
private fun WeeklySheetContent(
    state: PersistedState,
    now: Long,
    today: TodayStats,
    week: WeekStats,
    status: EstimateStatus,
    onClose: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val weekKey = TingkeTime.weekStartKey(now)
    val anchor = state.weeklyAnchor?.takeIf { state.weeklyAnchorWeek == weekKey }
    val optOut = state.weeklyOptOutWeek == weekKey
    val extras = remember(state, week, now) { WeeklyExtras.compute(state, now, week) }

    SheetHeader("给这一周的一封信", onClose)
    Spacer(Modifier.height(12.dp))

    val coverage = coverageLabel(today, status)
    val unknownNote = if (today.unconfirmedMs >= MINUTE_MS) {
        "另有未确认时段：${TingkeTime.fmtApprox(today.unconfirmedMs)}，未计入主数字。"
    } else {
        "无未确认时段。"
    }

    if (!week.hasCoverage) {
        SheetParagraph("最近 7 天暂无记录。未记录不等于 0。")
        SheetParagraph("今天记录时段：$coverage。$unknownNote")
    } else {
        Text(
            buildAnnotatedString {
                if (I18n.isEnglish()) {
                    append("Estimated headphone playback, last 7 days: ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                        append(I18n.translate(TingkeTime.fmtShort(week.totalMs)))
                    }
                    append(" (${week.coveredDays} of 7 days recorded")
                    if (week.missingDays > 0) {
                        append("; ${week.missingDays} ${if (week.missingDays == 1) "day" else "days"} unrecorded; no record does not mean 0")
                    }
                    append(").")
                } else {
                    append("最近 7 天估算耳机播放 ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(TingkeTime.fmtShort(week.totalMs)) }
                    append("（有记录 ${week.coveredDays} / 7 天")
                    if (week.missingDays > 0) append("；${week.missingDays} 天未记录，未记录不等于 0")
                    append("）。")
                }
            },
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        week.longest?.let { longest ->
            Text(
                "• 最长一段：${TingkeTime.fmtShort(longest.effectiveMs)}（${longest.label}）。",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
        }
        Text(
            "• 今天记录时段：$coverage。$unknownNote",
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant,
        )
    }

    Spacer(Modifier.height(10.dp))
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth().testTag("weeklyInsight"),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text("最近 7 天观察", fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
            Text(extras.insight, fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurface)
        }
    }
    extras.deviceLine?.let {
        Text(
            "• " + I18n.translate(it),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp).testTag("weeklyDeviceLine"),
        )
    }
    extras.budgetLine?.let {
        Text(
            "• " + I18n.translate(it),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp).testTag("weeklyBudgetLine"),
        )
    }

    Text(
        "下周是否选定一个时刻，在暂停后留出空拍？",
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        color = colors.onSurface,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
    )

    when {
        optOut -> {
            SheetSmall("已设定：下周不再询问。如需修改，可随时返回选择。")
            Spacer(Modifier.height(16.dp))
            PrimarySheetButton("确定", onClick = onClose)
            Spacer(Modifier.height(8.dp))
            SecondarySheetButton("重新选择", onClick = {
                TingkeStore.update { it.copy(weeklyOptOutWeek = null) }
            })
        }

        anchor != null -> {
            Text(
                buildAnnotatedString {
                    if (I18n.isEnglish()) {
                        append("Saved: if ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(I18n.translate(anchor)) }
                        append(", take a 30-second break.")
                    } else {
                        append("已记录：若 ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(anchor) }
                        append("，则留出 30 秒空拍。")
                    }
                },
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurface,
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            )
            Spacer(Modifier.height(14.dp))
            SecondarySheetButton("更换", onClick = {
                TingkeStore.update { it.copy(weeklyAnchor = null, weeklyAnchorWeek = null) }
            })
            Spacer(Modifier.height(8.dp))
            PrimarySheetButton("确定", onClick = onClose)
        }

        else -> {
            SheetSmall("可选：选定一个日常时刻，作为“若……则留出 30 秒空拍”的提示条件；亦可暂不选择。")
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in com.tingke.listening.data.ANCHORS) {
                    OutlinedButton(
                        onClick = {
                            TingkeStore.update {
                                it.copy(weeklyAnchor = option, weeklyAnchorWeek = weekKey, weeklyOptOutWeek = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                    ) {
                        Text(
                            "若 $option，则先留出 30 秒空拍。",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            SecondarySheetButton("下周不再询问", onClick = {
                TingkeStore.update {
                    it.copy(weeklyAnchor = null, weeklyAnchorWeek = null, weeklyOptOutWeek = weekKey)
                }
            })
        }
    }
    Spacer(Modifier.height(8.dp))
    SheetSmall("周信按软件记录汇总，不采用听后感或音量权重。")
    SheetSmall("不设服务器推送、红点提示或打卡要求；不查看也不影响使用。")
    val shareText = buildString {
        if (I18n.isEnglish()) {
            appendLine("HEARt · A letter for this week")
            if (!week.hasCoverage) {
                appendLine("No records for the last 7 days. No record does not mean 0.")
                appendLine(I18n.translate("今天记录时段：$coverage。$unknownNote"))
            } else {
                append(
                    "Estimated headphone playback, last 7 days: " +
                        "${I18n.translate(TingkeTime.fmtShort(week.totalMs))} " +
                        "(${week.coveredDays} of 7 days recorded"
                )
                if (week.missingDays > 0) {
                    append("; ${week.missingDays} ${if (week.missingDays == 1) "day" else "days"} unrecorded; no record does not mean 0")
                }
                appendLine(").")
                week.longest?.let {
                    appendLine(
                        "Longest session: ${I18n.translate(TingkeTime.fmtShort(it.effectiveMs))} " +
                            "(${I18n.translate(it.label)})."
                    )
                }
                appendLine(I18n.translate("今天记录时段：$coverage。$unknownNote"))
            }
            appendLine(I18n.translate(extras.insight))
            extras.deviceLine?.let { appendLine(I18n.translate(it)) }
            extras.budgetLine?.let { appendLine(I18n.translate(it)) }
            appendLine(I18n.translate("下周是否选定一个时刻，在暂停后留出空拍？"))
            appendLine(I18n.translate("—— 听刻：本地估算，非声剂量或医疗建议。"))
        } else {
            appendLine("听刻 · 给这一周的一封信")
            if (!week.hasCoverage) {
                appendLine("最近 7 天暂无记录。未记录不等于 0。")
                appendLine("今天记录时段：$coverage。$unknownNote")
            } else {
                append("最近 7 天估算耳机播放 ${TingkeTime.fmtShort(week.totalMs)}（有记录 ${week.coveredDays} / 7 天")
                if (week.missingDays > 0) append("；${week.missingDays} 天未记录，未记录不等于 0")
                appendLine("）。")
                week.longest?.let { appendLine("最长一段：${TingkeTime.fmtShort(it.effectiveMs)}（${it.label}）。") }
                appendLine("今天记录时段：$coverage。$unknownNote")
            }
            appendLine(extras.insight)
            extras.deviceLine?.let { appendLine(it) }
            extras.budgetLine?.let { appendLine(it) }
            appendLine("下周是否选定一个时刻，在暂停后留出空拍？")
            appendLine("—— 听刻：本地估算，非声剂量或医疗建议。")
        }
    }
    Spacer(Modifier.height(8.dp))
    SecondarySheetButton("分享本信（纯文本）", onClick = {
        try {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, I18n.translate(shareText))
            }
            context.startActivity(Intent.createChooser(send, I18n.translate("分享周信")))
        } catch (_: Exception) {
        }
    })
}

@Composable
private fun SessionSheetContent(
    state: PersistedState,
    sessionId: String,
    preview: Boolean,
    onClose: () -> Unit,
    onSetPreview: (Boolean) -> Unit,
    onOpenFeeling: (String) -> Unit,
    toast: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val session = state.sessions.firstOrNull { it.id == sessionId }
    if (session == null) {
        SheetHeader("一段记录", onClose)
        Spacer(Modifier.height(12.dp))
        SheetParagraph("该段记录不存在，可能已被清空或覆盖。")
        SecondarySheetButton("关闭", onClick = onClose)
        return
    }
    val endLabel = session.endMs?.let { TingkeTime.hhmm(it) } ?: I18n.translate("现在")
    val isOpen = session.endMs == null

    SheetHeader(if (preview) "该时段未在聆听" else "一段记录", onClose)
    Spacer(Modifier.height(12.dp))
    val subtitle = buildString {
        append("${TingkeTime.hhmm(session.startMs)}–$endLabel · ${I18n.translate(session.kind.label)}")
        session.deviceName?.let { append(" · $it") }
    }
    Text(
        subtitle,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = colors.onSurfaceVariant,
    )

    if (preview && !isOpen) {
        val maxDeductMs = (session.countedMs - session.correctedMs).coerceAtLeast(0L)
        val maxMinutes = (maxDeductMs / MINUTE_MS).toInt()
        val chooseMinutes = maxMinutes >= 2
        var deductionMin by remember(session.id) { mutableIntStateOf(if (maxMinutes >= 1) minOf(15, maxMinutes) else 0) }
        var reason by remember(session.id) { mutableStateOf("没在听") }
        val deductionMs = when {
            maxMinutes < 1 -> maxDeductMs
            chooseMinutes -> deductionMin.toLong() * MINUTE_MS
            else -> minOf(MINUTE_MS, maxDeductMs)
        }

        Spacer(Modifier.height(12.dp))
        SummaryBlock(
            rawMs = session.countedMs,
            correctedMs = session.correctedMs,
            deductionMs = deductionMs,
            preview = true,
        )
        SheetParagraph("确认后，该时段将从主数字中扣除，原始系统估算仍会保留。")

        if (maxMinutes >= 1) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("扣除时长", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("${TingkeTime.fmtShort(deductionMs)}", fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            }
            if (chooseMinutes) {
                Slider(
                    value = deductionMin.toFloat(),
                    onValueChange = { deductionMin = it.roundToInt().coerceIn(1, maxMinutes) },
                    valueRange = 1f..maxMinutes.toFloat(),
                )
            } else {
                Spacer(Modifier.height(8.dp))
            }
        }

        Text(
            "不计入原因",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        TingkeChoiceFlow(
            options = listOf("没在听", "没戴耳机"),
            selected = reason,
            label = { if (it == "没在听") "未在聆听（如已摘下但仍连接）" else "未佩戴耳机" },
            onSelect = { reason = it },
            testTag = { if (it == "没在听") "correctionReasonNotListening" else "correctionReasonNotWorn" },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))
        PrimarySheetButton("确认扣除 ${TingkeTime.fmtShort(deductionMs)}", onClick = {
            if (deductionMs <= 0L) return@PrimarySheetButton
            TingkeStore.applyCorrection(session.id, deductionMs, reason)
            toast("已扣除 ${TingkeTime.fmtShort(deductionMs)}；可在该段记录中撤销。")
            onSetPreview(false)
        })
        Spacer(Modifier.height(8.dp))
        SecondarySheetButton("返回记录", onClick = { onSetPreview(false) })
        SheetSmall("每次修正仅追加一笔扣除，并保留原始系统估算；修正可随时撤销。")
        return
    }

    Spacer(Modifier.height(12.dp))
    SummaryBlock(rawMs = session.countedMs, correctedMs = session.correctedMs, deductionMs = 0L, preview = false)

    if (isOpen) {
        SheetParagraph("该时段仍在计时。暂停统计后才能手动修正。")
        Spacer(Modifier.height(4.dp))
        SecondarySheetButton("关闭", onClick = onClose)
    } else if (session.correctedMs > 0L) {
        SheetParagraph(
            "已将该段标记为“${correctionReasonDisplay(session.correctionReason)}”，扣除 ${TingkeTime.fmtShort(session.correctedMs)}。原始记录仍保留，可撤销。"
        )
        Spacer(Modifier.height(4.dp))
        PrimarySheetButton("撤销修正", onClick = {
            TingkeStore.undoCorrection(session.id)
            toast("已撤销修正，原始估算恢复。")
        })
        Spacer(Modifier.height(8.dp))
        SecondarySheetButton("关闭", onClick = onClose)
    } else {
        SheetParagraph("该时长由系统按“耳机已连接、媒体正在播放、输出归属明确”的条件估算，并非实际佩戴的精确时长。若该时段未在聆听，可予修正。")
        Spacer(Modifier.height(4.dp))
        PrimarySheetButton("该时段未在聆听", onClick = { onSetPreview(true) })
        Spacer(Modifier.height(8.dp))
        SecondarySheetButton("关闭", onClick = onClose)
    }

    if (!isOpen) {
        Spacer(Modifier.height(8.dp))
        val feeling = state.feelings.firstOrNull { it.sessionId == session.id }
        if (feeling != null) {
            Text(
                "听后感：耳鸣 ${feelingLevelLabel(feeling.ringing)} · 耳闷 ${feelingLevelLabel(feeling.muffled)} · 耳内不适 ${feelingLevelLabel(feeling.fullness)}",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
        SecondarySheetButton(if (feeling != null) "修改听后感" else "记录听后感", onClick = { onOpenFeeling(session.id) })
    }
}

@Composable
private fun SummaryBlock(rawMs: Long, correctedMs: Long, deductionMs: Long, preview: Boolean) {
    val colors = MaterialTheme.colorScheme
    val after = (rawMs - correctedMs - deductionMs).coerceAtLeast(0L)
    Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SummaryLine("系统原始估算", TingkeTime.fmtShort(rawMs), divider = false)
            SummaryLine(if (correctedMs > 0L) "已记录的用户修正" else "用户修正", if (correctedMs > 0L) "−${TingkeTime.fmtShort(correctedMs)}" else "无")
            SummaryLine(if (preview) "确认后将计入" else "当前计入主数字", TingkeTime.fmtShort(after))
        }
    }
}

@Composable
private fun SummaryLine(left: String, right: String, divider: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(left, fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(right, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
        }
        if (divider) HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun ClearConfirmContent(onClose: () -> Unit, onConfirm: () -> Unit) {
    SheetHeader("清空全部记录？", onClose)
    Spacer(Modifier.height(12.dp))
    SheetParagraph("本操作将清空听刻保存在本机的全部记录，包括会话、未确认时段、听后感、空拍记录、音量校准档案、周信选择与邀请设置。原始记录一经移除不可恢复。")
    Spacer(Modifier.height(8.dp))
    DangerSheetButton("清空记录", onClick = onConfirm)
    Spacer(Modifier.height(8.dp))
    SecondarySheetButton("取消", onClick = onClose)
}

@Composable
private fun ExportConfirmContent(state: PersistedState, onClose: () -> Unit, onConfirm: () -> Unit) {
    SheetHeader("导出记录？", onClose)
    Spacer(Modifier.height(12.dp))
    val nameNote = if (state.captureDeviceNames) "已开启耳机名称记录，已有会话中的名称将包含在导出文件中。" else "当前未开启耳机名称记录。"
    SheetParagraph(
        "将导出 ${state.sessions.size} 段记录、${state.feelings.size} 条听后感、每日汇总、${state.breaks.size} 次主动空拍、${state.volumeCalibrations.size} 条音量校准（如有），以及设置。\n\n" +
            "$nameNote\n\n文件仅写入所选本地位置，不含音频或应用列表。文件导出后无法追踪或撤回。"
    )
    Spacer(Modifier.height(8.dp))
    PrimarySheetButton("选择保存位置", onClick = onConfirm)
    Spacer(Modifier.height(8.dp))
    SecondarySheetButton("取消", onClick = onClose)
}

@Composable
private fun ImportConfirmContent(
    payload: ImportPayload,
    state: PersistedState,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    onExportFirst: () -> Unit,
) {
    SheetHeader("导入这份备份？", onClose)
    Spacer(Modifier.height(12.dp))
    SheetParagraph(
        "备份内容：${payload.sessions.size} 段记录、${payload.feelings.size} 条听后感、${payload.breaks.size} 次主动空拍、${payload.volumeCalibrations.size} 条音量校准。\n" +
            "本机当前：${state.sessions.size} 段记录、${state.feelings.size} 条听后感、${state.breaks.size} 次主动空拍、${state.volumeCalibrations.size} 条音量校准。\n\n" +
            "导入将以备份整份替换本机记录与偏好设置（含音量校准，不做合并），统计保持暂停。若无法确定是否保留当前数据，可先导出当前记录。"
    )
    Spacer(Modifier.height(8.dp))
    PrimarySheetButton("替换并导入", onClick = onConfirm)
    Spacer(Modifier.height(8.dp))
    SecondarySheetButton("先导出当前记录", onClick = onExportFirst)
    Spacer(Modifier.height(8.dp))
    SecondarySheetButton("取消", onClick = onClose)
}

/* ============================== Urn / file helpers ============================== */

private fun readTextFromUri(context: Context, uri: Uri): String? = try {
    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
} catch (_: Exception) {
    null
}

private fun writeTextToUri(context: Context, uri: Uri, text: String): Boolean = try {
    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(text) }
    true
} catch (_: Exception) {
    false
}

/** Android 16+ only: whether this app may post promoted (Live Updates) notifications at all. */
private fun canPostLiveUpdates(context: Context): Boolean =
    Build.VERSION.SDK_INT >= 36 && NotificationManagerCompat.from(context).canPostPromotedNotifications()
