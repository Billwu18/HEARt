package com.tingke.listening.data

import java.time.ZoneId

/** 90 days of session detail, 12 months of daily summaries. Pure and idempotent. */
object Retention {

    fun prune(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): PersistedState {
        val detailCutoff = Statistics.detailCutoffDate(nowMs, zone)
        val summaryCutoff = Statistics.summaryCutoffDate(nowMs, zone)

        fun keepDetail(ms: Long): Boolean {
            val date = TingkeTime.localDate(TingkeTime.dayKey(ms, zone)) ?: return false
            return !date.isBefore(detailCutoff)
        }

        val sessions = state.sessions.filter { it.endMs == null || keepDetail(it.startMs) }
        val breaks = state.breaks.filter { keepDetail(it.atMs) }
        val keptSessionIds = sessions.mapTo(HashSet()) { it.id }
        val feelings = state.feelings.filter { it.sessionId in keptSessionIds && keepDetail(it.atMs) }
        val days = state.days.filter { (key, _) ->
            val date = TingkeTime.localDate(key) ?: return@filter false
            !date.isBefore(summaryCutoff)
        }

        if (sessions.size == state.sessions.size && breaks.size == state.breaks.size &&
            days.size == state.days.size && feelings.size == state.feelings.size
        ) {
            return state
        }
        return state.copy(sessions = sessions, breaks = breaks, days = days, feelings = feelings)
    }
}
