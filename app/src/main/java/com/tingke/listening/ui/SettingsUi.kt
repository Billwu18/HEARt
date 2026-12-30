package com.tingke.listening.ui

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import com.tingke.listening.data.I18n

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tingke.listening.R
import com.tingke.listening.data.LIVE_UPDATE_THRESHOLD_STEP_MINUTES
import com.tingke.listening.data.MAX_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.MAX_WEEKLY_BUDGET_MINUTES
import com.tingke.listening.data.MIN_LIVE_UPDATE_THRESHOLD_MINUTES
import com.tingke.listening.data.MINUTE_MS
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.ThemeMode
import com.tingke.listening.data.ThemeDarkMode
import com.tingke.listening.data.TransferLog
import com.tingke.listening.data.TingkeTime
import com.tingke.listening.data.WEEKLY_BUDGET_STEP_MINUTES
import com.tingke.listening.data.WeeklyReminderTime
import com.tingke.listening.service.WeeklyReminder
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeMotion
import com.tingke.listening.ui.theme.TingkeType

private data class SettingsCategory(
    val id: String,
    val title: String,
    val summary: String,
    val tag: String,
)

private val SETTINGS_CATEGORIES = listOf(
    SettingsCategory("appearance", "外观与显示", "深浅模式与重点色方案", "settingsCategoryAppearance"),
    SettingsCategory("reminders", "聆听提醒", "暂停后的 30 秒空拍邀请；连续聆听提醒", "settingsCategoryReminders"),
    SettingsCategory("devices", "耳机与后台", "耳机名称、开机恢复与蓝牙连接提示", "settingsCategoryDevices"),
    SettingsCategory("calibration", "音量校准（试验）", "对话参考或 1 kHz 试听；工程估算", "settingsCategoryCalibration"),
    SettingsCategory("weekly", "周信与预算", "每周时间预算；本地周信提醒", "settingsCategoryWeekly"),
    SettingsCategory("data", "数据与关于", "导出 / 导入 / 清空；隐私说明", "settingsCategoryData"),
)

/** One short "what is currently on" line per category; empty categories stay uncluttered. */
private fun settingsStatusLines(state: PersistedState): Map<String, String> {
    // Stored show* flags are kept only for export/import compatibility and no longer drive Today,
    // so they are deliberately not shown as an active "current" state here.
    val themeLabel = when (state.themeMode) {
        ThemeMode.FIXED -> null
        ThemeMode.MONET -> "莫奈取色"
        ThemeMode.CUSTOM -> "自定义重点色"
    }
    val darkLabel = when (state.darkMode) {
        ThemeDarkMode.SYSTEM -> null
        ThemeDarkMode.LIGHT -> "浅色"
        ThemeDarkMode.DARK -> "深色"
    }
    val appearance = listOfNotNull(themeLabel, darkLabel).joinToString(" · ") { I18n.translate(it) }
    val reminders = listOfNotNull(
        "连续提醒 ${state.liveUpdateThresholdMinutes} 分钟".takeIf { state.liveUpdateEnabled },
        "暂停邀请已开启".takeIf { state.pauseInviteOn },
        "暂停邀请已关闭".takeIf { !state.pauseInviteOn && state.liveUpdateEnabled },
    ).joinToString(" · ") { I18n.translate(it) }
    val devices = listOfNotNull(
        "耳机名称记录已开启".takeIf { state.captureDeviceNames },
        "开机自动恢复已关闭".takeIf { !state.autoResumeOnBoot },
    ).joinToString(" · ") { I18n.translate(it) }
    val weekly = listOfNotNull(
        "预算未设置".takeIf { state.weeklyBudgetMinutes <= 0 && state.weeklyReminderEnabled },
        "预算 ${TingkeTime.fmtShort(state.weeklyBudgetMinutes * MINUTE_MS)}".takeIf { state.weeklyBudgetMinutes > 0 },
        "周信提醒 每${WeeklyReminderTime.describe(state.weeklyReminderDay, state.weeklyReminderHour)}".takeIf { state.weeklyReminderEnabled },
    ).joinToString(" · ") { I18n.translate(it) }
    val data = I18n.translate("本机 ${state.sessions.size} 段 · ${state.feelings.size} 条听后感 · ${state.breaks.size} 次空拍")
    val calibration = if (state.volumeCalibrations.isEmpty()) {
        I18n.translate("尚未校准 · 工程估算")
    } else if (I18n.isEnglish()) {
        val count = state.volumeCalibrations.size
        "Calibrated $count ${if (count == 1) "pair" else "pairs"} of headphones · engineering estimate"
    } else {
        I18n.translate("已校准 ${state.volumeCalibrations.size} 副耳机 · 工程估算")
    }
    return listOf(
        "appearance" to appearance,
        "reminders" to reminders,
        "devices" to devices,
        "calibration" to calibration,
        "weekly" to weekly,
        "data" to data,
    ).filter { it.second.isNotEmpty() }.toMap()
}

/**
 * Two-level Settings: a short category index first, then one focused subpage at a time.
 * All controls keep their previous testTags and callbacks; the stale duplicate "听后感" link
 * that used to sit under the headphone-name switch has been removed.
 */
@Composable
internal fun SettingsScreen(
    modifier: Modifier,
    state: PersistedState,
    nearbyDevicesGranted: Boolean,
    notificationsEnabled: Boolean,
    transferReceiptTick: Int,
    onPauseInviteChange: (Boolean) -> Unit,
    onWeeklyBudgetChange: (Int) -> Unit,
    onReminderEnabledChange: (Boolean) -> Unit,
    onReminderDayChange: (Int) -> Unit,
    onReminderHourChange: (Int) -> Unit,
    onDeviceNamesChange: (Boolean) -> Unit,
    onAutoResumeChange: (Boolean) -> Unit,
    onHeadsetPromptChange: (Boolean) -> Unit,
    liveUpdatesAllowed: Boolean,
    onLiveUpdateChange: (Boolean) -> Unit,
    onLiveUpdateThresholdChange: (Int) -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
    onExportDiagnostics: () -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onClearClick: () -> Unit,
    onAboutClick: () -> Unit,
    onFeelingInfoClick: () -> Unit,
    onVolumeInfoClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val statusLines = remember(state) { settingsStatusLines(state) }
    BackHandler(enabled = page != null) { page = null }

    // Animate at the top of Settings (finite constraints), NOT inside the verticalScroll Column:
    // nesting AnimatedContent + SizeTransform inside a scrolling parent collapsed the page on
    // device. Each target now owns its own ScrollState, and entering a category pushes in from
    // the right while going back pushes in from the left (Material shared-axis direction).
    AnimatedContent(
        targetState = page,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val forward = when {
                initialState == null -> true
                targetState == null -> false
                else -> {
                    val from = SETTINGS_CATEGORIES.indexOfFirst { it.id == initialState }
                    val to = SETTINGS_CATEGORIES.indexOfFirst { it.id == targetState }
                    to >= from
                }
            }
            ContentTransform(
                targetContentEnter = fadeIn(tween(TingkeMotion.SETTINGS_ENTER_FADE_MS)) + slideInHorizontally(tween(TingkeMotion.SETTINGS_ENTER_SLIDE_MS)) { width ->
                    if (forward) width / 12 else -width / 12
                },
                initialContentExit = fadeOut(tween(TingkeMotion.SETTINGS_EXIT_FADE_MS)) + slideOutHorizontally(tween(TingkeMotion.SETTINGS_EXIT_SLIDE_MS)) { width ->
                    if (forward) -width / 24 else width / 24
                },
                sizeTransform = SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> tween(TingkeMotion.SETTINGS_SIZE_MS) }),
            )
        },
        label = "settingsPage",
    ) { targetPage ->
        val category = SETTINGS_CATEGORIES.firstOrNull { it.id == targetPage }
        val scrollState = remember(targetPage) { ScrollState(0) }
        Column(
            Modifier.fillMaxSize().verticalScroll(scrollState).padding(horizontal = TingkeDimens.PageHorizontal),
        ) {
            if (category == null) {
                Spacer(Modifier.height(4.dp))
                Column(Modifier.padding(horizontal = TingkeDimens.TitleInset)) {
                    Text("偏好与数据", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "设置",
                        fontSize = TingkeType.PageTitleSp,
                        lineHeight = TingkeType.PageTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                Spacer(Modifier.height(TingkeDimens.SectionGap))
                SETTINGS_CATEGORIES.forEach { item ->
                    SettingsCategoryRow(item, statusLine = statusLines[item.id]) { page = item.id }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "听刻只做本地估算：不联网、不录音、不读取通知内容；不是声剂量计，也不是医疗工具。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                TextButton(
                    onClick = { page = null },
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.heightIn(min = TingkeDimens.TouchTarget).testTag("settingsBack"),
                ) {
                    Text("‹ 返回设置", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                }
                Spacer(Modifier.height(4.dp))
                Column(Modifier.padding(horizontal = TingkeDimens.TitleInset)) {
                    Text(
                        category.title,
                        fontSize = TingkeType.SubPageTitleSp,
                        lineHeight = TingkeType.SubPageTitleLineSp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(category.summary, fontSize = TingkeType.LabelSp, lineHeight = TingkeType.BodyLineSp, color = colors.onSurfaceVariant)
                }
                Spacer(Modifier.height(TingkeDimens.SectionGap))
                when (category.id) {
                    "appearance" -> SettingsAppearancePage(
                        state = state,
                        onFeelingInfoClick = onFeelingInfoClick,
                        onVolumeInfoClick = onVolumeInfoClick,
                    )
                    "reminders" -> SettingsRemindersPage(
                        state = state,
                        liveUpdatesAllowed = liveUpdatesAllowed,
                        onPauseInviteChange = onPauseInviteChange,
                        onLiveUpdateChange = onLiveUpdateChange,
                        onLiveUpdateThresholdChange = onLiveUpdateThresholdChange,
                        onOpenLiveUpdateSettings = onOpenLiveUpdateSettings,
                    )
                    "devices" -> SettingsDevicesPage(
                        state = state,
                        nearbyDevicesGranted = nearbyDevicesGranted,
                        notificationsEnabled = notificationsEnabled,
                        onDeviceNamesChange = onDeviceNamesChange,
                        onAutoResumeChange = onAutoResumeChange,
                        onHeadsetPromptChange = onHeadsetPromptChange,
                        onExportDiagnostics = onExportDiagnostics,
                    )
                    "calibration" -> VolumeCalibrationPage(state = state)
                    "weekly" -> SettingsWeeklyPage(
                        state = state,
                        notificationsEnabled = notificationsEnabled,
                        onWeeklyBudgetChange = onWeeklyBudgetChange,
                        onReminderEnabledChange = onReminderEnabledChange,
                        onReminderDayChange = onReminderDayChange,
                        onReminderHourChange = onReminderHourChange,
                    )
                    "data" -> SettingsDataPage(
                        state = state,
                        transferReceiptTick = transferReceiptTick,
                        onExportClick = onExportClick,
                        onImportClick = onImportClick,
                        onClearClick = onClearClick,
                        onAboutClick = onAboutClick,
                    )
                }
            }
            Spacer(Modifier.height(TingkeDimens.PageBottomGap))
        }
    }
}

@Composable
private fun SettingsCategoryRow(category: SettingsCategory, statusLine: String? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag(category.tag),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(category.title, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(category.summary, fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
                if (statusLine != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "当前：$statusLine",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(TingkeDimens.IconInline),
            )
        }
    }
}

@Composable
private fun SettingsAppearancePage(
    state: PersistedState,
    onFeelingInfoClick: () -> Unit,
    onVolumeInfoClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AppearanceSettingsCard(state)
    Spacer(Modifier.height(12.dp))

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Text("今天页只保留一个主数字", fontSize = TingkeType.CardTitleSp, lineHeight = TingkeType.CardTitleLineSp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "主数字固定为实际聆听时长，下方以一句话提示连续进度与下一步；交谈当量、估算 dB/Pa²h、听后感与多维估算默认折叠于“查看试验数据”内，无需另行选择口径。该设置不改写任何记录；周信与日历仍采用软件记录。",
                fontSize = TingkeType.LabelSp,
                lineHeight = TingkeType.BodyLineSp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(
                    onClick = onFeelingInfoClick,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.heightIn(min = TingkeDimens.TouchTarget).testTag("displayFeelingInfo"),
                ) {
                    Text("听后感依据 ›", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.primary)
                }
                TextButton(
                    onClick = onVolumeInfoClick,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.heightIn(min = TingkeDimens.TouchTarget).testTag("displayVolumeInfo"),
                ) {
                Text("聆听与暴露依据 ›", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun SettingsRemindersPage(
    state: PersistedState,
    liveUpdatesAllowed: Boolean,
    onPauseInviteChange: (Boolean) -> Unit,
    onLiveUpdateChange: (Boolean) -> Unit,
    onLiveUpdateThresholdChange: (Int) -> Unit,
    onOpenLiveUpdateSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val reminderThreshold = state.liveUpdateThresholdMinutes.coerceIn(
        MIN_LIVE_UPDATE_THRESHOLD_MINUTES,
        MAX_LIVE_UPDATE_THRESHOLD_MINUTES,
    )

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "暂停后邀请留出 30 秒空拍",
                    modifier = Modifier.weight(1f),
                    fontSize = TingkeType.CardTitleSp,
                    lineHeight = TingkeType.CardTitleLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.pauseInviteOn,
                    onCheckedChange = onPauseInviteChange,
                    modifier = Modifier
                        .semantics { contentDescription = I18n.translate("暂停后邀请留出 30 秒空拍") }
                        .testTag("pauseInviteToggle"),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "默认关闭 · 暂停 10 秒后邀请，90 秒内有效",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            HelpDisclosure(testTag = "pauseInviteHelp") {
                Text(
                    "默认关闭。仅当刚结束的计时段不少于 10 分钟时邀请；暂停后先等 10 秒再弹出，90 秒内有效；两次邀请至少间隔 30 分钟；通话或语音通话期间不邀请，结束后不补发。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    "邀请及「开始空拍」后的倒计时将申请实时更新（胶囊/流体云，是否展示由系统决定）；可一键准备，但不自动暂停、降低音量或续播。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
    Spacer(Modifier.height(TingkeDimens.SectionGap))

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "连续聆听提醒",
                    modifier = Modifier.weight(1f),
                    fontSize = TingkeType.CardTitleSp,
                    lineHeight = TingkeType.CardTitleLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.liveUpdateEnabled,
                    onCheckedChange = onLiveUpdateChange,
                    modifier = Modifier
                        .semantics { contentDescription = I18n.translate("连续聆听提醒") }
                        .testTag("liveUpdateToggle"),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "默认关闭 · 达到阈值后提醒，点一下准备空拍",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            if (state.liveUpdateEnabled) {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            onLiveUpdateThresholdChange(
                                (reminderThreshold - LIVE_UPDATE_THRESHOLD_STEP_MINUTES)
                                    .coerceAtLeast(MIN_LIVE_UPDATE_THRESHOLD_MINUTES)
                            )
                        },
                        enabled = reminderThreshold > MIN_LIVE_UPDATE_THRESHOLD_MINUTES,
                        modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                            .semantics { contentDescription = I18n.translate("减少连续聆听提醒阈值，当前 $reminderThreshold 分钟") }
                            .testTag("liveUpdateThresholdMinus"),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("−", fontSize = 20.sp, lineHeight = 24.sp) }
                    Text(
                        "连续 $reminderThreshold 分钟后提醒",
                        modifier = Modifier.weight(1f).testTag("liveUpdateThresholdValue")
                            .semantics {
                                liveRegion = LiveRegionMode.Polite
                                contentDescription = I18n.translate("连续聆听提醒阈值，$reminderThreshold 分钟")
                            },
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(
                        onClick = {
                            onLiveUpdateThresholdChange(
                                (reminderThreshold + LIVE_UPDATE_THRESHOLD_STEP_MINUTES)
                                    .coerceAtMost(MAX_LIVE_UPDATE_THRESHOLD_MINUTES)
                            )
                        },
                        enabled = reminderThreshold < MAX_LIVE_UPDATE_THRESHOLD_MINUTES,
                        modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
                            .semantics { contentDescription = I18n.translate("增加连续聆听提醒阈值，当前 $reminderThreshold 分钟") }
                            .testTag("liveUpdateThresholdPlus"),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("+", fontSize = 20.sp, lineHeight = 24.sp) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (liveUpdatesAllowed) "系统已允许“听刻”使用实时更新；具体是否以实时更新显示，仍由系统根据当前状态决定。"
                    else "系统尚未允许“听刻”使用实时更新（或本机不支持）。可前往系统设置开启；若没有入口，则说明本机不支持。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    color = if (liveUpdatesAllowed) colors.onSurfaceVariant else colors.error,
                )
            }
            TextButton(
                onClick = onOpenLiveUpdateSettings,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.heightIn(min = TingkeDimens.TouchTarget).testTag("liveUpdateSettingsBtn"),
            ) {
                Text("打开系统实时更新设置", fontSize = TingkeType.LabelSp, lineHeight = TingkeType.LabelLineSp, fontWeight = FontWeight.Medium, color = colors.primary)
            }
            HelpDisclosure(testTag = "continuousReminderHelp") {
                Text(
                    "默认关闭。开启后，连续计时达到下方阈值时，常驻通知发出提醒，并可点按「开始空拍」；点按后先进入“空拍准备好了”状态，实际暂停播放后才开始 30 秒倒计时。约 2 分钟内未暂停则自动取消，不计入空拍；同一连续段仅提醒一次，暂停或中断后重新累计。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    "每次调整 ±5 分钟（5–240 分钟）。只统计连续计时；暂停、未确认或中断后重新累计。不自动暂停，未真正暂停不计空拍。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    "达到连续阈值时，常驻通知本身发出提醒，并可点按「开始空拍」；Android 16 及以上版本方申请实时更新，是否以胶囊/流体云展示由系统决定。暂停邀请与“空拍中（自报）”倒计时同样仅使用公共 API，不接入需审批的厂商专属卡片；周信不通过实时更新展示。",
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = TingkeType.CaptionLineRelaxedSp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsDevicesPage(
    state: PersistedState,
    nearbyDevicesGranted: Boolean,
    notificationsEnabled: Boolean,
    onDeviceNamesChange: (Boolean) -> Unit,
    onAutoResumeChange: (Boolean) -> Unit,
    onHeadsetPromptChange: (Boolean) -> Unit,
    onExportDiagnostics: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "显示并记录耳机名称",
                    modifier = Modifier.weight(1f),
                    fontSize = TingkeType.CardTitleSp,
                    lineHeight = TingkeType.CardTitleLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.captureDeviceNames,
                    onCheckedChange = onDeviceNamesChange,
                    modifier = Modifier
                        .semantics { contentDescription = I18n.translate("显示并记录耳机名称") }
                        .testTag("deviceNamesToggle"),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "默认关闭 · 只保存耳机名称，不保存地址或 MAC",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            if (state.captureDeviceNames && !nearbyDevicesGranted) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "系统尚未授予“附近设备”权限，暂时无法读取蓝牙耳机名称。请关闭后重新开启此开关以完成授权，或在系统设置中允许。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.error,
                )
            }
            HelpDisclosure(testTag = "deviceNamesHelp") {
                Text(
                    "默认关闭。开启需允许“附近设备”权限；仅保存当前耳机的产品名称，不保存地址或 MAC。关闭后不再采集新名称，已有记录继续保留。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
    Spacer(Modifier.height(12.dp))

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "开机后自动恢复统计",
                    modifier = Modifier.weight(1f),
                    fontSize = TingkeType.CardTitleSp,
                    lineHeight = TingkeType.CardTitleLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.autoResumeOnBoot,
                    onCheckedChange = onAutoResumeChange,
                    modifier = Modifier
                        .semantics { contentDescription = I18n.translate("开机后自动恢复统计") }
                        .testTag("autoResumeToggle"),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "重启后若通知仍可见，自动恢复；不补记中断时段",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            HelpDisclosure(testTag = "autoResumeHelp") {
                Text(
                    "首次进入并允许通知后，退出应用或清除最近任务都不会停止统计（须保留一条静默常驻通知）。重启手机后，若通知仍可见，统计会自动恢复；不提供无通知的后台运行方式。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    "系统省电策略或厂商管理程序可能终止后台服务；此时今天页显示“统计中断”，点按“重新开启统计”即可恢复，中断时段不予补回。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
    Spacer(Modifier.height(12.dp))

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "蓝牙耳机连接时提示",
                    modifier = Modifier.weight(1f),
                    fontSize = TingkeType.CardTitleSp,
                    lineHeight = TingkeType.CardTitleLineSp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                )
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.headsetPromptEnabled,
                    onCheckedChange = onHeadsetPromptChange,
                    modifier = Modifier
                        .semantics { contentDescription = I18n.translate("蓝牙耳机连接时提示") }
                        .testTag("headsetPromptToggle"),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "默认关闭 · 耳机连接且统计暂停时询问",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            if (state.headsetPromptEnabled && !nearbyDevicesGranted) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "系统尚未授予“附近设备”权限，无法接收蓝牙耳机连接事件。请关闭后重新开启此开关以完成授权，或在系统设置中允许。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.error,
                )
            }
            HelpDisclosure(testTag = "headsetPromptHelp") {
                Text(
                    "默认关闭。开启后，蓝牙耳机连接且统计处于暂停状态时，弹出“开始统计/暂不”通知；系统可能以灵动岛、流体云或普通通知展示，是否提升由系统决定。该功能需“附近设备”权限，不保存地址或 MAC。统计原本开启时，仅静默恢复被系统中断的服务，不覆盖手动暂停。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
    Spacer(Modifier.height(12.dp))

    val context = LocalContext.current
    val batteryUnrestricted = remember {
        try {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } catch (_: Exception) {
            false
        }
    }
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Text("后台保活检查", fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            val notificationState = I18n.translate(if (notificationsEnabled) "已允许" else "未允许")
            val batteryState = I18n.translate(if (batteryUnrestricted) "已允许后台" else "可能受限制")
            Text(
                I18n.translate("通知：$notificationState · 电池优化：$batteryState\n可按需在系统设置中允许通知、忽略电池优化，并在应用信息 → 耗电管理/电池中允许自启动、后台运行；亦可在最近任务中锁定听刻。不同 ColorOS、小米等机型的菜单名称可能不同，以系统实际显示为准。"),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                )
                            )
                        } catch (_: Exception) {
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("openAppInfo"),
                ) { Text("打开应用信息", fontSize = 13.sp) }
                TextButton(
                    onClick = {
                        try {
                            context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        } catch (_: Exception) {
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("openBatterySettings"),
                ) { Text("电池优化设置", fontSize = 13.sp) }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Text("诊断日志", fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "仅在本机记录服务生命周期、跟踪状态变化、音频路由类别、通知/电池状态与保存错误；不记录音频、通知内容、耳机名称、地址或收听记录。遇到后台停止、通知消失等问题时导出并发送给开发者。",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onExportDiagnostics,
                modifier = Modifier.heightIn(min = 48.dp).testTag("exportDiagnostics"),
            ) { Text("导出诊断日志", fontSize = 13.sp) }
        }
    }
}

@Composable
private fun SettingsWeeklyPage(
    state: PersistedState,
    notificationsEnabled: Boolean,
    onWeeklyBudgetChange: (Int) -> Unit,
    onReminderEnabledChange: (Boolean) -> Unit,
    onReminderDayChange: (Int) -> Unit,
    onReminderHourChange: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val budgetMinutes = state.weeklyBudgetMinutes.coerceIn(0, MAX_WEEKLY_BUDGET_MINUTES)
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Text("周信与提醒", fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(2.dp))
            Text("均为可选项；默认不设预算、不开启提醒。", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            Text("每周聆听时间预算（仅计时长）", fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(2.dp))
            Text("该数值仅为自行设定的时间参考，不是安全阈值，也不会锁定应用。", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { onWeeklyBudgetChange((budgetMinutes - WEEKLY_BUDGET_STEP_MINUTES).coerceAtLeast(0)) },
                    enabled = budgetMinutes > 0,
                    modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).semantics { contentDescription = I18n.translate("减少预算") }.testTag("budgetMinus"),
                    contentPadding = PaddingValues(0.dp),
                ) { Text("−", fontSize = 20.sp, lineHeight = 24.sp) }
                Text(
                    if (budgetMinutes <= 0) "未设置" else "${TingkeTime.fmtShort(budgetMinutes * MINUTE_MS)} / 周",
                    modifier = Modifier.weight(1f).testTag("budgetValue"),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                )
                TextButton(
                    onClick = { onWeeklyBudgetChange((budgetMinutes + WEEKLY_BUDGET_STEP_MINUTES).coerceAtMost(MAX_WEEKLY_BUDGET_MINUTES)) },
                    enabled = budgetMinutes < MAX_WEEKLY_BUDGET_MINUTES,
                    modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).semantics { contentDescription = I18n.translate("增加预算") }.testTag("budgetPlus"),
                    contentPadding = PaddingValues(0.dp),
                ) { Text("+", fontSize = 20.sp, lineHeight = 24.sp) }
            }
            Text("每次调整幅度为 ±30 分钟；调至 0 即取消设置。", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = colors.outlineVariant)

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("周信提醒", fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                    Text("本地通知，默认关闭；不响铃、不振动。系统省电策略可能导致延迟。", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = state.weeklyReminderEnabled,
                    onCheckedChange = onReminderEnabledChange,
                    modifier = Modifier
                        .semantics { contentDescription = I18n.translate("周信提醒") }
                        .testTag("reminderToggle"),
                )
            }
            if (state.weeklyReminderEnabled && !notificationsEnabled) {
                Spacer(Modifier.height(4.dp))
                Text("通知权限未开启，提醒将无法显示。请先在系统设置中允许听刻发送通知。", fontSize = 12.sp, lineHeight = 16.sp, color = colors.error)
            }
            if (state.weeklyReminderEnabled) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "提醒时间：每${WeeklyReminderTime.describe(state.weeklyReminderDay, state.weeklyReminderHour)}",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.primary,
                    modifier = Modifier.testTag("reminderTime"),
                )
                Spacer(Modifier.height(4.dp))
                TingkeChoiceFlow(
                    options = (1..7).toList(),
                    selected = state.weeklyReminderDay,
                    label = { WeeklyReminderTime.dayLabel(it).removePrefix("周") },
                    onSelect = onReminderDayChange,
                    testTag = { "reminderDay$it" },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { onReminderHourChange((state.weeklyReminderHour + 23) % 24) },
                        modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).semantics { contentDescription = I18n.translate("提醒时间 −1 小时") }.testTag("reminderHourMinus"),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("−", fontSize = 20.sp, lineHeight = 24.sp) }
                    Text(
                        WeeklyReminderTime.hourLabel(state.weeklyReminderHour),
                        modifier = Modifier.weight(1f).testTag("reminderHourValue"),
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface,
                    )
                    TextButton(
                        onClick = { onReminderHourChange((state.weeklyReminderHour + 1) % 24) },
                        modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp).semantics { contentDescription = I18n.translate("提醒时间 +1 小时") }.testTag("reminderHourPlus"),
                        contentPadding = PaddingValues(0.dp),
                    ) { Text("+", fontSize = 20.sp, lineHeight = 24.sp) }
                }
                TextButton(
                    onClick = { WeeklyReminder.show(context) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("reminderPreview"),
                ) {
                    Text("发送测试提醒（立即显示本地通知）", fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun SettingsDataPage(
    state: PersistedState,
    transferReceiptTick: Int,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onClearClick: () -> Unit,
    onAboutClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val now = System.currentTimeMillis()
    val lastExport = remember(transferReceiptTick) { TransferLog.lastExport(context) }
    val lastImport = remember(transferReceiptTick) { TransferLog.lastImport(context) }
    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Text("数据与隐私", fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Spacer(Modifier.height(6.dp))
            SettingsFactRow("网络访问", "不申请 INTERNET")
            SettingsFactRow("录音 / 读取通知", "不做")
            SettingsFactRow("附近设备", "仅用于读取耳机名称")
        SettingsFactRow("自动云备份 / 换机直传", if (I18n.isEnglish()) "Off" else "关闭")
            SettingsFactRow("本地保留", "90 天明细 / 12 个月日汇总", divider = false)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onExportClick,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("exportBtn"),
                ) { Text("导出记录", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
                FilledTonalButton(
                    onClick = onImportClick,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("importBtn"),
                ) { Text("导入备份…", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium) }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "导入前将显示备份与本机数据的对比，再确认是否整份替换。",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = colors.onSurfaceVariant,
            )
            if (lastExport != null || lastImport != null) {
                Spacer(Modifier.height(6.dp))
                if (lastExport != null) {
                    Text(
                        TransferLog.exportReceiptText(lastExport, now),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.testTag("lastExportReceipt"),
                    )
                }
                if (lastImport != null) {
                    Text(
                        TransferLog.importReceiptText(lastImport, now),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.testTag("lastImportReceipt"),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "导出仅写入用户选定的本地文件。记录与导出均不含音频或应用列表；听后感随记录一并导出；仅在开启名称记录后，导出内容才会包含耳机名称。",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = onClearClick,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp).testTag("clearBtn"),
            ) {
                Text("清空全部记录", fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.error)
            }
        }
    }
    Spacer(Modifier.height(12.dp))

    Surface(
        onClick = onAboutClick,
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("aboutAccuracyBtn"),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("为何不提供分贝读数？", fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                Text("了解哪些可以估算、哪些不能", fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant)
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsFactRow(left: String, right: String, divider: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(left, fontSize = 13.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(right, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
        }
        if (divider) HorizontalDivider(color = colors.outlineVariant)
    }
}
