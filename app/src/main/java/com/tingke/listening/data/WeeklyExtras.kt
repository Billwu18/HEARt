package com.tingke.listening.data

import java.time.ZoneId

/**
 * Small, local-only extras for the weekly letter: one factual sentence, the main headset
 * (only when name capture produced names) and the user's self-set time budget.
 * No charts, no prediction, no risk score.
 */
data class WeeklyLetterExtras(
    val insight: String,
    val deviceLine: String?,
    val budgetLine: String?,
    val budgetPercent: Int?,
)

object WeeklyExtras {

    fun compute(
        state: PersistedState,
        nowMs: Long,
        week: WeekStats,
        zone: ZoneId = ZoneId.systemDefault(),
    ): WeeklyLetterExtras = WeeklyLetterExtras(
        insight = insightFor(state, nowMs, zone),
        deviceLine = deviceLineFor(state, nowMs, zone),
        budgetLine = budgetLineFor(state, week),
        budgetPercent = budgetPercentFor(state, week),
    )

    private fun weekSessions(state: PersistedState, nowMs: Long, zone: ZoneId): List<ListeningSession> {
        val keys = TingkeTime.lastNDates(nowMs, 7, zone).map { it.toString() }.toSet()
        return state.sessions.filter { TingkeTime.dayKey(it.startMs, zone) in keys }
    }

    /** One honest sentence; explicitly abstains when there are fewer than two days with effective time. */
    fun insightFor(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val sessions = weekSessions(state, nowMs, zone)
        val byDay = sessions
            .filter { it.effectiveMs > 0L }
            .groupBy { TingkeTime.dayKey(it.startMs, zone) }
            .mapValues { entry -> entry.value.sumOf { it.effectiveMs } }
        if (byDay.isEmpty()) {
            return if (sessions.isEmpty()) "最近 7 天暂无记录，暂不作结论。"
            else "最近 7 天有记录，但无可计入的估算时长，暂不作结论。"
        }
        if (byDay.size < 2) {
            return "最近 7 天仅 ${byDay.size} 天有有效记录，建议积累数日后再回看。"
        }
        val best = byDay.entries.maxWithOrNull(compareBy({ it.value }, { it.key }))!!
        if (best.value < MINUTE_MS) return "最近 7 天各日记录均不足 1 分钟，暂不作结论。"
        val date = TingkeTime.localDate(best.key) ?: return "最近 7 天记录尚不足以形成总结。"
        val weekday = TingkeTime.weekdayShort(date.atStartOfDay(zone).toInstant().toEpochMilli(), zone)
        return "最近 7 天中，软件记录时长最长的一天是${weekday}（${TingkeTime.fmtShort(best.value)}）。"
    }

    /** Main named headset among this week's effective sessions, or null when no names were captured. */
    fun deviceLineFor(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
        val named = weekSessions(state, nowMs, zone).filter { it.effectiveMs > 0L && it.deviceName != null }
        if (named.isEmpty()) return null
        val best = named.groupBy { it.deviceName!! }.entries.maxWithOrNull(
            compareBy({ it.value.sumOf { s -> s.effectiveMs } }, { it.value.size })
        ) ?: return null
        val total = best.value.sumOf { it.effectiveMs }
        return "最近 7 天累计记录时长最长的耳机：${best.key}（${best.value.size} 段 · ${TingkeTime.fmtShort(total)}）。"
    }

    fun budgetPercentFor(state: PersistedState, week: WeekStats): Int? {
        val budgetMinutes = state.weeklyBudgetMinutes.coerceIn(0, MAX_WEEKLY_BUDGET_MINUTES)
        if (budgetMinutes <= 0) return null
        val budgetMs = budgetMinutes * MINUTE_MS
        if (budgetMs <= 0L) return null
        return ((week.totalMs.coerceAtLeast(0L) * 100L + budgetMs / 2L) / budgetMs).toInt()
    }

    fun budgetLineFor(state: PersistedState, week: WeekStats): String? {
        val percent = budgetPercentFor(state, week) ?: return null
        val budgetMs = state.weeklyBudgetMinutes * MINUTE_MS
        val tail = if (percent > 100) "（超过自设预算）" else ""
        return "自设时间预算：每周 ${TingkeTime.fmtShort(budgetMs)} · 最近 7 天已记录时长占预算的 ${percent}%$tail"
    }
}
