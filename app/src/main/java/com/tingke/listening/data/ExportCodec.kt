package com.tingke.listening.data

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

data class ImportPayload(
    val sessions: List<ListeningSession>,
    val days: Map<String, DayRecord>,
    val breaks: List<BreakRecord>,
    val pauseInviteOn: Boolean,
    val weeklyAnchor: String?,
    val weeklyAnchorWeek: String?,
    val weeklyOptOutWeek: String?,
    val feelings: List<HearingFeeling> = emptyList(),
    val showFeelingEstimate: Boolean = false,
    val captureDeviceNames: Boolean = false,
    val autoResumeOnBoot: Boolean = true,
    val headsetPromptEnabled: Boolean = false,
    val showVolumeEstimate: Boolean = false,
    val weeklyBudgetMinutes: Int = 0,
    val weeklyReminderEnabled: Boolean = false,
    val weeklyReminderDay: Int = 1,
    val weeklyReminderHour: Int = 9,
    val liveUpdateEnabled: Boolean = false,
    val liveUpdateThresholdMinutes: Int = DEFAULT_LIVE_UPDATE_THRESHOLD_MINUTES,
    val showMultiFactorEstimate: Boolean = false,
    val themeMode: String = ThemeMode.FIXED.storage,
    val themeSeedHex: String = DEFAULT_THEME_SEED_HEX,
    val volumeCalibrations: List<VolumeCalibrationProfile> = emptyList(),
)

/**
 * User-initiated, local-only JSON export/import.
 * No audio, app list, account or MAC/address data is ever written here. The user's own
 * hearing-feeling notes, and product names only when the user opted in to name capture,
 * are part of the user-visible record and are exported with it (see the export note).
 */
object ExportCodec {

    const val APP = "tingke"
    const val FORMAT = "tingke-export"
    /** v3 (app 0.7.0): adds optional per-headphone subjective volume calibration profiles. */
    const val VERSION = 3
    const val MIN_SUPPORTED_VERSION = 1
    const val RETENTION_LABEL = "90d-detail-12mo-daily"
    const val NOTE = "听刻估算导出文件。仅包含本机数据，不含音频或应用列表；可能包含用户主动记录的耳机名称与听后感。"

    fun build(state: PersistedState, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val root = JSONObject()
        root.put("app", APP)
        root.put("format", FORMAT)
        root.put("schemaVersion", VERSION)
        root.put("exportedAt", Instant.ofEpochMilli(nowMs).toString())
        root.put("note", NOTE)
        root.put("sessions", StateJson.encodeSessions(state.sessions))
        root.put("days", StateJson.encodeDays(state.days))
        root.put("breaks", StateJson.encodeBreaks(state.breaks))
        root.put("pauseInviteOn", state.pauseInviteOn)
        root.put("weeklyAnchor", state.weeklyAnchor ?: JSONObject.NULL)
        root.put("weeklyAnchorWeek", state.weeklyAnchorWeek ?: JSONObject.NULL)
        root.put("weeklyOptOutWeek", state.weeklyOptOutWeek ?: JSONObject.NULL)
        root.put("feelings", StateJson.encodeFeelings(state.feelings))
        root.put("showFeelingEstimate", state.showFeelingEstimate)
        root.put("captureDeviceNames", state.captureDeviceNames)
        root.put("autoResumeOnBoot", state.autoResumeOnBoot)
        root.put("headsetPromptEnabled", state.headsetPromptEnabled)
        root.put("showVolumeEstimate", state.showVolumeEstimate)
        root.put("weeklyBudgetMinutes", state.weeklyBudgetMinutes)
        root.put("weeklyReminderEnabled", state.weeklyReminderEnabled)
        root.put("weeklyReminderDay", state.weeklyReminderDay)
        root.put("weeklyReminderHour", state.weeklyReminderHour)
        root.put("liveUpdateEnabled", state.liveUpdateEnabled)
        root.put("liveUpdateThresholdMinutes", state.liveUpdateThresholdMinutes)
        root.put("showMultiFactorEstimate", state.showMultiFactorEstimate)
        root.put("themeMode", state.themeMode.storage)
        root.put("themeSeedHex", normalizeThemeSeedHex(state.themeSeedHex) ?: DEFAULT_THEME_SEED_HEX)
        root.put("volumeCalibrations", StateJson.encodeVolumeCalibrations(state.volumeCalibrations))
        root.put("retention", RETENTION_LABEL)
        return root.toString(2)
    }

    /** Returns null when the text is not a valid export of a supported version. Never partially applies. */
    fun parse(text: String): ImportPayload? {
        return try {
            val root = JSONObject(text)
            if (root.optString("app") != APP || root.optString("format") != FORMAT) return null
            val version = root.optInt("schemaVersion", -1)
            if (version !in MIN_SUPPORTED_VERSION..VERSION) return null
            val rawSessions = StateJson.decodeSessions(root.optJSONArray("sessions")) ?: return null
            // Imported open sessions are closed historical records; they are never resumed.
            val sessions = rawSessions.map { s ->
                if (s.endMs == null) s.copy(endMs = s.startMs + s.countedMs) else s
            }
            val days = StateJson.decodeDays(root.optJSONObject("days"))
            val breaks = StateJson.decodeBreaks(root.optJSONArray("breaks"))
            // v1 files have no feelings array; v2 must carry a well-formed array (possibly empty).
            val feelings = StateJson.decodeFeelings(root.optJSONArray("feelings")) ?: return null
            val sessionIds = sessions.mapTo(HashSet()) { it.id }
            if (feelings.any { it.sessionId !in sessionIds }) return null
            val anchor = if (root.has("weeklyAnchor") && !root.isNull("weeklyAnchor")) root.optString("weeklyAnchor") else null
            val anchorWeek = validWeekOrNull(
                if (root.has("weeklyAnchorWeek") && !root.isNull("weeklyAnchorWeek")) root.optString("weeklyAnchorWeek") else null
            )
            val optOutWeek = validWeekOrNull(
                if (root.has("weeklyOptOutWeek") && !root.isNull("weeklyOptOutWeek")) root.optString("weeklyOptOutWeek") else null
            )
            ImportPayload(
                sessions = sessions,
                days = days,
                breaks = breaks,
                pauseInviteOn = root.optBoolean("pauseInviteOn", false),
                weeklyAnchor = anchor?.takeIf { it in ANCHORS },
                weeklyAnchorWeek = if (anchor in ANCHORS) anchorWeek else null,
                weeklyOptOutWeek = optOutWeek,
                feelings = feelings,
                showFeelingEstimate = root.optBoolean("showFeelingEstimate", false),
                captureDeviceNames = root.optBoolean("captureDeviceNames", false),
                autoResumeOnBoot = root.optBoolean("autoResumeOnBoot", true),
                headsetPromptEnabled = root.optBoolean("headsetPromptEnabled", false),
                showVolumeEstimate = root.optBoolean("showVolumeEstimate", false),
                weeklyBudgetMinutes = root.optInt("weeklyBudgetMinutes", 0).coerceIn(0, MAX_WEEKLY_BUDGET_MINUTES),
                weeklyReminderEnabled = root.optBoolean("weeklyReminderEnabled", false),
                weeklyReminderDay = root.optInt("weeklyReminderDay", 1).coerceIn(1, 7),
                weeklyReminderHour = root.optInt("weeklyReminderHour", 9).coerceIn(0, 23),
                liveUpdateEnabled = root.optBoolean("liveUpdateEnabled", false),
                liveUpdateThresholdMinutes = root.optInt(
                    "liveUpdateThresholdMinutes",
                    DEFAULT_LIVE_UPDATE_THRESHOLD_MINUTES,
                ).coerceIn(MIN_LIVE_UPDATE_THRESHOLD_MINUTES, MAX_LIVE_UPDATE_THRESHOLD_MINUTES),
                showMultiFactorEstimate = root.optBoolean("showMultiFactorEstimate", false),
                themeMode = ThemeMode.fromStorage(root.optString("themeMode", ThemeMode.FIXED.storage)).storage,
                themeSeedHex = normalizeThemeSeedHex(root.optString("themeSeedHex", DEFAULT_THEME_SEED_HEX))
                    ?: DEFAULT_THEME_SEED_HEX,
                volumeCalibrations = StateJson.decodeVolumeCalibrations(root.optJSONArray("volumeCalibrations")),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun validWeekOrNull(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            java.time.LocalDate.parse(raw)
            raw
        } catch (_: Exception) {
            null
        }
    }

    fun applyImport(current: PersistedState, payload: ImportPayload): PersistedState = current.copy(
        sessions = payload.sessions,
        days = payload.days,
        breaks = payload.breaks,
        pauseInviteOn = payload.pauseInviteOn,
        weeklyAnchor = payload.weeklyAnchor,
        weeklyAnchorWeek = payload.weeklyAnchorWeek,
        weeklyOptOutWeek = payload.weeklyOptOutWeek,
        feelings = payload.feelings,
        showFeelingEstimate = payload.showFeelingEstimate,
        captureDeviceNames = payload.captureDeviceNames,
        autoResumeOnBoot = payload.autoResumeOnBoot,
        headsetPromptEnabled = payload.headsetPromptEnabled,
        showVolumeEstimate = payload.showVolumeEstimate,
        weeklyBudgetMinutes = payload.weeklyBudgetMinutes,
        weeklyReminderEnabled = payload.weeklyReminderEnabled,
        weeklyReminderDay = payload.weeklyReminderDay,
        weeklyReminderHour = payload.weeklyReminderHour,
        liveUpdateEnabled = payload.liveUpdateEnabled,
        liveUpdateThresholdMinutes = payload.liveUpdateThresholdMinutes,
        showMultiFactorEstimate = payload.showMultiFactorEstimate,
        themeMode = ThemeMode.fromStorage(payload.themeMode),
        themeSeedHex = normalizeThemeSeedHex(payload.themeSeedHex) ?: DEFAULT_THEME_SEED_HEX,
        volumeCalibrations = payload.volumeCalibrations,
        statsPaused = true,
        lastObservedAt = null,
    )
}
