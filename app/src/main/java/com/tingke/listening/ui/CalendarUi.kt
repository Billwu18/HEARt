package com.tingke.listening.ui

import com.tingke.listening.data.I18n

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tingke.listening.data.DaySummary
import com.tingke.listening.data.FeelingEstimate
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.Statistics
import com.tingke.listening.data.TingkeTime
import com.tingke.listening.ui.theme.TingkeDimens
import com.tingke.listening.ui.theme.TingkeType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Month calendar of historical daily headphone use. Cells and the big number always use the
 * SOFTWARE record (raw estimate after user corrections). If a feeling note exists, the day
 * detail also shows the experimental conservative range separately.
 */
@Composable
internal fun CalendarScreen(
    modifier: Modifier,
    state: PersistedState,
    now: Long,
    onSessionClick: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val todayDate = remember(now) { Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate() }
    val todayKey = todayDate.toString()
    var shownYear by rememberSaveable { mutableIntStateOf(todayDate.year) }
    var shownMonth by rememberSaveable { mutableIntStateOf(todayDate.monthValue) }
    var selectedKey by rememberSaveable { mutableStateOf(todayKey) }
    val shownMonthObj = YearMonth.of(shownYear, shownMonth)

    val usageByDay = remember(state.sessions) {
        state.sessions.groupBy { TingkeTime.dayKey(it.startMs) }.mapValues { entry -> entry.value.sumOf { it.effectiveMs } }
    }
    val feelingsBySession = remember(state.feelings) { state.feelings.associateBy { it.sessionId } }
    val monthPrefix = shownMonthObj.toString()
    val monthRecordedDays = usageByDay.filterKeys { it.startsWith(monthPrefix) }.values.count { it > 0L }
    val monthUsageMs = usageByDay.filterKeys { it.startsWith(monthPrefix) }.values.sum()

    fun changeMonth(delta: Long) {
        val next = YearMonth.of(shownYear, shownMonth).plusMonths(delta)
        shownYear = next.year
        shownMonth = next.monthValue
        val sel = TingkeTime.localDate(selectedKey)
        if (sel == null || YearMonth.from(sel) != next) selectedKey = next.atDay(1).toString()
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = TingkeDimens.PageHorizontal),
    ) {
        Column(Modifier.padding(horizontal = TingkeDimens.TitleInset)) {
            Text("回看记录", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(
                "日历",
                fontSize = TingkeType.PageTitleSp,
                lineHeight = TingkeType.PageTitleLineSp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
        Spacer(Modifier.height(TingkeDimens.SectionGap))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { changeMonth(-1) },
                modifier = Modifier.size(48.dp).testTag("calendarPrev"),
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = I18n.translate("上个月"), tint = colors.onSurfaceVariant, modifier = Modifier.size(26.dp))
            }
            Text(
                "${shownYear}年${shownMonth}月",
                modifier = Modifier.weight(1f).testTag("calendarMonth"),
                fontSize = 20.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            )
            IconButton(
                onClick = { changeMonth(1) },
                modifier = Modifier.size(48.dp).testTag("calendarNext"),
            ) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = I18n.translate("下个月"), tint = colors.onSurfaceVariant, modifier = Modifier.size(26.dp))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    monthRecordedDays > 0 && I18n.isEnglish() ->
                        "$monthRecordedDays recorded ${if (monthRecordedDays == 1) "day" else "days"} this month · " +
                            "Software-recorded ${I18n.translate(TingkeTime.fmtShort(monthUsageMs))}"
                    monthRecordedDays > 0 ->
                        I18n.translate("本月 $monthRecordedDays 天有记录 · 软件记录 ${TingkeTime.fmtShort(monthUsageMs)}")
                    else -> I18n.translate("本月暂无记录")
                },
                fontSize = TingkeType.CaptionSp,
                lineHeight = TingkeType.CaptionLineSp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp).testTag("calendarMonthSummary"),
            )
            if (shownMonthObj != YearMonth.from(todayDate)) {
                TextButton(
                    onClick = {
                        shownYear = todayDate.year
                        shownMonth = todayDate.monthValue
                        selectedKey = todayKey
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.heightIn(min = TingkeDimens.TouchTarget).testTag("calendarTodayBtn"),
                ) {
                    Text("回到今天", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.primary)
                }
            }
        }
        Spacer(Modifier.height(4.dp))

        Row(Modifier.fillMaxWidth()) {
            for (d in listOf("一", "二", "三", "四", "五", "六", "日")) {
                Text(d, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, color = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(4.dp))

        val first = LocalDate.of(shownYear, shownMonth, 1)
        val offset = first.dayOfWeek.value - 1
        val daysInMonth = shownMonthObj.lengthOfMonth()
        val rows = (offset + daysInMonth + 6) / 7
        for (row in 0 until rows) {
            // IntrinsicSize.Max + fillMaxHeight gives every day in the same week an equal cell
            // height, even when one duration label wraps at 320dp / large font.
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), verticalAlignment = Alignment.Top) {
                for (col in 0 until 7) {
                    val day = row * 7 + col - offset + 1
                    if (day in 1..daysInMonth) {
                        val date = LocalDate.of(shownYear, shownMonth, day)
                        val key = date.toString()
                        CalendarDayCell(
                            date = date,
                            usageMs = usageByDay[key] ?: 0L,
                            selected = key == selectedKey,
                            isToday = key == todayKey,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = { selectedKey = key },
                        )
                    } else {
                        Spacer(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
Text(
    "日期格内显示当日“软件记录”的估算时长，底色越明显表示时长越长。选择日期可查看详情。",
            fontSize = TingkeType.CaptionSp,
            lineHeight = TingkeType.CaptionLineSp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = TingkeDimens.TitleInset),
        )
        Spacer(Modifier.height(10.dp))

        val selectedDate = TingkeTime.localDate(selectedKey)
        if (selectedDate != null) {
            CalendarDayDetail(
                state = state,
                selectedKey = selectedKey,
                selectedDate = selectedDate,
                todayKey = todayKey,
                feelingsBySession = feelingsBySession,
                onSessionClick = onSessionClick,
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    usageMs: Long,
    selected: Boolean,
    isToday: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val mins = TingkeTime.minutesOf(usageMs)
    val label = CalendarDayFormat.durationLabel(usageMs)
    val a11yLabel = CalendarDayFormat.accessibilityLabel(
        month = date.monthValue,
        day = date.dayOfMonth,
        usageMs = usageMs,
        isToday = isToday,
        selected = selected,
    )
    val level = when {
        usageMs <= 0L -> 0
        mins < 30L -> 1
        mins < 60L -> 2
        else -> 3
    }
val dayPalette = calendarDayPalette(colors, selected, level, isToday)
val container = dayPalette.container
val content = dayPalette.content
val sub = dayPalette.sub
    val shape = RoundedCornerShape(TingkeDimens.CalendarCellCorner)
    val base = modifier.padding(TingkeDimens.CalendarCellInset)
        .heightIn(min = TingkeDimens.CalendarCellMinHeight).clip(shape).background(container)
    val borderModifier = if (isToday && !selected) Modifier.border(1.dp, colors.primary, shape) else Modifier
    Box(
        base.then(borderModifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = a11yLabel
            }
            .testTag("calendarDay-$date"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${date.dayOfMonth}",
                fontSize = TingkeType.BodySp,
                lineHeight = TingkeType.BodyLineSp,
                fontWeight = if (isToday || selected) FontWeight.Bold else FontWeight.Medium,
                color = content,
            )
            if (label.isNotEmpty()) {
                Text(
                    label,
                    fontSize = TingkeType.CaptionSp,
                    lineHeight = 15.sp,
                    color = sub,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CalendarDayDetail(
    state: PersistedState,
    selectedKey: String,
    selectedDate: LocalDate,
    todayKey: String,
    feelingsBySession: Map<String, com.tingke.listening.data.HearingFeeling>,
    onSessionClick: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val summary: DaySummary = remember(state, selectedKey) { Statistics.daySummary(state, selectedKey) }
    val range = remember(summary, state.feelings) { FeelingEstimate.forSessions(summary.sessions, state.feelings) }
    val weekday = TingkeTime.weekdayShort(Instant.from(selectedDate.atStartOfDay(ZoneId.systemDefault())).toEpochMilli())
    val breakCount = state.breaks.count { TingkeTime.dayKey(it.atMs) == selectedKey }

    Surface(
        shape = RoundedCornerShape(TingkeDimens.CardCorner),
        color = colors.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().testTag("calendarDayDetail"),
    ) {
        Column(Modifier.padding(TingkeDimens.CardPadding)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${selectedDate.monthValue}月${selectedDate.dayOfMonth}日 · $weekday", fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                }
                if (selectedKey == todayKey) {
                    Surface(shape = RoundedCornerShape(TingkeDimens.ChipCorner), color = colors.secondaryContainer) {
                        Text("今天", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, fontWeight = FontWeight.Medium, color = colors.onSecondaryContainer, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("软件记录", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, color = colors.onSurfaceVariant)
            Text(
                if (summary.effectiveMs <= 0L) "0 分钟" else TingkeTime.fmtShort(summary.effectiveMs),
                fontSize = 26.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                modifier = Modifier.testTag("calendarDayTotal"),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                I18n.translate("听后感估算（试验）：") +
                    if (range.hasFeeling) I18n.translate(feelingRangeLabel(range)) else I18n.translate("暂无听后感记录"),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = if (range.hasFeeling) colors.onSurface else colors.onSurfaceVariant,
                modifier = Modifier.testTag("calendarDayFeelingEstimate"),
            )
            if (range.hasFeeling) {
                Text("（不改变上方软件记录）", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "记录时段 ${dayCoverageLabel(summary)} · 未确认时段：${TingkeTime.fmtApprox(summary.unconfirmedMs)}",
                fontSize = TingkeType.CaptionSp,
                lineHeight = TingkeType.CaptionLineRelaxedSp,
                color = colors.onSurfaceVariant,
            )
            if (summary.sessions.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("当日无记录。未记录不等于 0。", fontSize = 13.sp, lineHeight = 20.sp, color = colors.onSurfaceVariant)
            } else {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = colors.outlineVariant)
                DeviceSessionGroupList(
                    sessions = summary.sessions,
                    feelings = state.feelings,
                    onSessionClick = onSessionClick,
                    modifier = Modifier.fillMaxWidth().testTag("calendarSessionGroups"),
                )
            }
            if (breakCount > 0) {
                Spacer(Modifier.height(4.dp))
                Text("主动空拍（自报） $breakCount 次", fontSize = TingkeType.CaptionSp, lineHeight = TingkeType.CaptionLineSp, color = colors.onSurfaceVariant)
            }
        }
    }
}

private fun dayCoverageLabel(summary: DaySummary): String {
    val start = summary.coverageStartMs ?: return I18n.translate("未开始")
    val end = summary.coverageLastMs?.let { TingkeTime.hhmm(it) } ?: "—"
    return "${TingkeTime.hhmm(start)}–$end"
}
