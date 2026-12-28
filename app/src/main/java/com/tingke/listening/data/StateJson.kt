package com.tingke.listening.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** JSON persistence for the app-private state file. No Android types so it also runs in JVM tests. */
object StateJson {

    fun encode(state: PersistedState): String {
        val root = JSONObject()
        root.put("schema", state.schema)
        root.put("onboardingSeen", state.onboardingSeen)
        root.put("trackingEnabled", state.trackingEnabled)
        root.put("statsPaused", state.statsPaused)
        root.put("pauseInviteOn", state.pauseInviteOn)
        root.put("sessions", encodeSessions(state.sessions))
        root.put("days", encodeDays(state.days))
        root.put("breaks", encodeBreaks(state.breaks))
        root.put("weeklyAnchor", state.weeklyAnchor ?: JSONObject.NULL)
        root.put("weeklyAnchorWeek", state.weeklyAnchorWeek ?: JSONObject.NULL)
        root.put("weeklyOptOutWeek", state.weeklyOptOutWeek ?: JSONObject.NULL)
        root.put("lastObservedAt", state.lastObservedAt ?: JSONObject.NULL)
        root.put("feelings", encodeFeelings(state.feelings))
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
        root.put("darkMode", state.darkMode.storage)
        root.put("volumeCalibrations", encodeVolumeCalibrations(state.volumeCalibrations))
        return root.toString()
    }

    fun decode(text: String): PersistedState? = try {
        val root = JSONObject(text)
        val rawSessions = root.opt("sessions")
        if (rawSessions != null && rawSessions != JSONObject.NULL && rawSessions !is JSONArray) {
            throw IllegalArgumentException("Malformed sessions field")
        }
        val sessions = decodeSessions(rawSessions as? JSONArray)
            ?: throw IllegalArgumentException("Malformed sessions array")
        val days = decodeDays(root.optJSONObject("days"))
        val breaks = decodeBreaks(root.optJSONArray("breaks"))
        val sessionIds = sessions.mapTo(HashSet()) { it.id }
        val feelings = (decodeFeelings(root.optJSONArray("feelings")) ?: emptyList())
            .filter { it.sessionId in sessionIds }
        PersistedState(
            schema = root.optInt("schema", 1),
            onboardingSeen = root.optBoolean("onboardingSeen", false),
            trackingEnabled = root.optBoolean("trackingEnabled", false),
            statsPaused = root.optBoolean("statsPaused", false),
            pauseInviteOn = root.optBoolean("pauseInviteOn", false),
            sessions = sessions,
            days = days,
            breaks = breaks,
            weeklyAnchor = root.optNullableString("weeklyAnchor")?.takeIf { it in ANCHORS },
            weeklyAnchorWeek = root.optNullableString("weeklyAnchorWeek")?.takeIf { validDayOrNull(it) != null },
            weeklyOptOutWeek = root.optNullableString("weeklyOptOutWeek")?.takeIf { validDayOrNull(it) != null },
            lastObservedAt = root.optNullableLong("lastObservedAt"),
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
            themeMode = ThemeMode.fromStorage(root.optString("themeMode", ThemeMode.FIXED.storage)),
            themeSeedHex = normalizeThemeSeedHex(root.optString("themeSeedHex", DEFAULT_THEME_SEED_HEX))
                ?: DEFAULT_THEME_SEED_HEX,
            // Older state files have no darkMode field: default to following the system.
            darkMode = ThemeDarkMode.fromStorage(root.optString("darkMode", ThemeDarkMode.SYSTEM.storage)),
            volumeCalibrations = decodeVolumeCalibrations(root.optJSONArray("volumeCalibrations")),
        )
    } catch (_: Exception) {
        null
    }

    fun encodeSessions(sessions: List<ListeningSession>): JSONArray {
        val arr = JSONArray()
        for (s in sessions) {
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("startMs", s.startMs)
                put("endMs", s.endMs ?: JSONObject.NULL)
                put("countedMs", s.countedMs)
                put("kind", s.kind.storage)
                put("correctedMs", s.correctedMs)
                put("correctionReason", s.correctionReason ?: JSONObject.NULL)
                put("deviceName", s.deviceName ?: JSONObject.NULL)
                put("volumePctMs", s.volumePctMs)
                put("volumeMs", s.volumeMs)
                if (s.volumeStepMs.isNotEmpty() && s.volumeStepMs.size == s.volumeMaxIndex + 1) {
                    put("volumeStepMs", JSONArray().apply { s.volumeStepMs.forEach { put(it) } })
                    put("volumeMaxIndex", s.volumeMaxIndex)
                    put("volumeDeviceType", s.volumeDeviceType)
                }
            })
        }
        return arr
    }

    /** Returns null when the array contains a malformed record; callers decide whether to reject the file. */
    fun decodeSessions(arr: JSONArray?): List<ListeningSession>? {
        if (arr == null) return emptyList()
        if (arr.length() > MAX_IMPORT_SESSIONS) return null
        val out = ArrayList<ListeningSession>(arr.length())
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: return null
            val startMs = o.optLong("startMs", -1L)
            if (startMs <= 0L) return null
            val endOpt = o.optNullableLong("endMs")
            if (endOpt != null && endOpt < startMs) return null
            val counted = o.optLong("countedMs", -1L)
            if (counted < 0L || counted > MAX_SESSION_MS) return null
            val kind = HeadphoneKind.fromStorage(o.optString("kind")) ?: return null
            val corrected = o.optLong("correctedMs", 0L).coerceIn(0L, counted)
            val volumeMs = o.optLong("volumeMs", 0L).coerceIn(0L, counted)
            val volumePctMs = o.optLong("volumePctMs", 0L).coerceIn(0L, volumeMs * 100L)
            val rawVolumeMax = o.optInt("volumeMaxIndex", 0)
            val rawVolumeType = o.optInt("volumeDeviceType", 0)
            val rawSteps = o.optJSONArray("volumeStepMs")
            var volumeSteps: List<Long> = emptyList()
            var volumeMax = 0
            var volumeType = 0
            if (rawSteps != null &&
                rawVolumeMax in 1..VolumeCalibrationProfile.MAX_INDEX &&
                rawVolumeType > 0 &&
                rawSteps.length() == rawVolumeMax + 1
            ) {
                val parsed = ArrayList<Long>(rawSteps.length())
                var sum = 0L
                var ok = true
                for (j in 0 until rawSteps.length()) {
                    val v = rawSteps.optLong(j, -1L)
                    if (v < 0L) { ok = false; break }
                    sum += v
                    if (sum > counted) { ok = false; break }
                    parsed.add(v)
                }
                // The histogram is usable only when it accounts for all raw counted milliseconds.
                if (ok && sum == counted) {
                    volumeSteps = parsed
                    volumeMax = rawVolumeMax
                    volumeType = rawVolumeType
                }
            }
            var id = o.optString("id").trim().ifEmpty { "imp-$i" }
            if (!seen.add(id)) {
                id = "$id-$i"
                seen.add(id)
            }
            out.add(
                ListeningSession(
                    id = id,
                    startMs = startMs,
                    endMs = endOpt,
                    countedMs = counted,
                    kind = kind,
                    correctedMs = corrected,
                    correctionReason = o.optNullableString("correctionReason")?.take(MAX_CORRECTION_REASON),
                    deviceName = o.optNullableString("deviceName")?.trim()?.take(MAX_DEVICE_NAME)?.takeIf { it.isNotEmpty() },
                    volumePctMs = volumePctMs,
                    volumeMs = volumeMs,
                    volumeStepMs = volumeSteps,
                    volumeMaxIndex = volumeMax,
                    volumeDeviceType = volumeType,
                )
            )
        }
        return out
    }

    fun encodeDays(days: Map<String, DayRecord>): JSONObject {
        val obj = JSONObject()
        for ((key, d) in days) {
            obj.put(key, JSONObject().apply {
                put("coverageStartMs", d.coverageStartMs ?: JSONObject.NULL)
                put("coverageLastMs", d.coverageLastMs ?: JSONObject.NULL)
                put("coveredMs", d.coveredMs)
                put("unconfirmedMs", d.unconfirmedMs)
            })
        }
        return obj
    }

    fun decodeDays(obj: JSONObject?): Map<String, DayRecord> {
        if (obj == null) return emptyMap()
        val out = LinkedHashMap<String, DayRecord>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (validDayOrNull(key) == null) continue
            val o = obj.optJSONObject(key) ?: continue
            out[key] = DayRecord(
                coverageStartMs = o.optNullableLong("coverageStartMs")?.takeIf { it > 0L },
                coverageLastMs = o.optNullableLong("coverageLastMs")?.takeIf { it > 0L },
                coveredMs = o.optLong("coveredMs", 0L).coerceIn(0L, MAX_SESSION_MS * 7),
                unconfirmedMs = o.optLong("unconfirmedMs", 0L).coerceIn(0L, MAX_SESSION_MS * 7),
            )
        }
        return out
    }

    fun encodeBreaks(breaks: List<BreakRecord>): JSONArray {
        val arr = JSONArray()
        for (b in breaks) {
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("atMs", b.atMs)
                put("seconds", b.seconds)
            })
        }
        return arr
    }

    fun decodeBreaks(arr: JSONArray?): List<BreakRecord> {
        if (arr == null) return emptyList()
        val out = ArrayList<BreakRecord>()
        for (i in 0 until minOf(arr.length(), MAX_IMPORT_BREAKS)) {
            val o = arr.optJSONObject(i) ?: continue
            val at = o.optLong("atMs", -1L)
            if (at <= 0L) continue
            val seconds = o.optInt("seconds", BREAK_SECONDS).coerceIn(1, 3600)
            out.add(BreakRecord(o.optString("id").ifBlank { "b-$i" }, at, seconds))
        }
        return out
    }

    fun encodeFeelings(feelings: List<HearingFeeling>): JSONArray {
        val arr = JSONArray()
        for (f in feelings) {
            arr.put(JSONObject().apply {
                put("id", f.id)
                put("sessionId", f.sessionId)
                put("atMs", f.atMs)
                put("ringing", f.ringing)
                put("muffled", f.muffled)
                put("fullness", f.fullness)
            })
        }
        return arr
    }

    /** Null means malformed (strict import); an absent array means an older file with no feelings. */
    fun decodeFeelings(arr: JSONArray?): List<HearingFeeling>? {
        if (arr == null) return emptyList()
        if (arr.length() > MAX_FEELINGS) return null
        val out = LinkedHashMap<String, HearingFeeling>()
        val seenIds = HashSet<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: return null
            val sessionId = o.optString("sessionId").trim()
            if (sessionId.isEmpty()) return null
            val atMs = o.optLong("atMs", -1L)
            if (atMs <= 0L) return null
            val ringing = o.optInt("ringing", -1)
            val muffled = o.optInt("muffled", -1)
            val fullness = o.optInt("fullness", -1)
            if (ringing !in 0..MAX_FEELING_LEVEL || muffled !in 0..MAX_FEELING_LEVEL || fullness !in 0..MAX_FEELING_LEVEL) return null
            var id = o.optString("id").trim().ifEmpty { "feel-$i" }
            if (!seenIds.add(id)) {
                id = "$id-$i"
                seenIds.add(id)
            }
            // At most one feeling per session; a later row for the same session replaces the earlier one.
            out[sessionId] = HearingFeeling(id, sessionId, atMs, ringing, muffled, fullness)
        }
        return out.values.toList()
    }

    fun validDayOrNull(key: String): LocalDate? = try {
        LocalDate.parse(key)
    } catch (_: Exception) {
        null
    }

    fun encodeVolumeCalibrations(list: List<VolumeCalibrationProfile>): JSONArray {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("algoVersion", p.algoVersion)
                put("deviceKey", p.deviceKey)
                put("label", p.label)
                put("kind", p.kind.storage)
                put("deviceType", p.deviceType)
                put("maxIndex", p.maxIndex)
                put("anchorIndex", p.anchorIndex)
                put("anchorSplDb", p.anchorSplDb)
                put("anchorDigitalDbfs", p.anchorDigitalDbfs)
                put("toneHz", p.toneHz)
                put("createdAtMs", p.createdAtMs)
                put("anchorUncertaintyDb", p.anchorUncertaintyDb)
                put("method", p.method)
                put("gainDb", JSONArray().apply {
                    for (i in p.gainDb.indices) {
                        val g = p.gainDb[i]
                        if (g == null) put(JSONObject.NULL) else put(g)
                    }
                })
            })
        }
        return arr
    }

    /**
     * Defensive state/import decoding: skips malformed or invalid calibration rows rather than
     * dropping the whole state file. Old files without this array decode to an empty list.
     */
    fun decodeVolumeCalibrations(arr: JSONArray?): List<VolumeCalibrationProfile> {
        if (arr == null) return emptyList()
        val byKey = LinkedHashMap<String, VolumeCalibrationProfile>()
        val count = minOf(arr.length(), VolumeCalibrationProfile.MAX_PROFILES * 2)
        for (i in 0 until count) {
            val o = arr.optJSONObject(i) ?: continue
            try {
                val kind = HeadphoneKind.fromStorage(o.optString("kind")) ?: continue
                val maxIndex = o.optInt("maxIndex", -1)
                if (maxIndex !in 2..VolumeCalibrationProfile.MAX_INDEX) continue
                val gainArr = o.optJSONArray("gainDb") ?: continue
                if (gainArr.length() != maxIndex + 1) continue
                val gains = MutableList<Double?>(maxIndex + 1) { null }
                if (!gainArr.isNull(0)) continue
                for (j in 1..maxIndex) {
                    if (gainArr.isNull(j)) continue
                    val g = gainArr.optDouble(j, Double.NaN)
                    if (g.isNaN() || g.isInfinite()) continue
                    gains[j] = g
                }
                val profile = VolumeCalibrationProfile(
                    algoVersion = o.optInt("algoVersion", VolumeCalibrationProfile.ALGO_VERSION),
                    deviceKey = o.optString("deviceKey", ""),
                    label = o.optString("label", ""),
                    kind = kind,
                    deviceType = o.optInt("deviceType", -1),
                    maxIndex = maxIndex,
                    anchorIndex = o.optInt("anchorIndex", -1),
                    anchorSplDb = o.optDouble("anchorSplDb", Double.NaN),
                    anchorDigitalDbfs = o.optDouble("anchorDigitalDbfs", Double.NaN),
                    gainDb = gains,
                    toneHz = o.optInt("toneHz", VolumeCalibrationProfile.TONE_HZ),
                    createdAtMs = o.optLong("createdAtMs", -1L),
                    anchorUncertaintyDb = o.optDouble("anchorUncertaintyDb", VolumeCalibrationMath.UNCERTAINTY_DB),
                    method = o.optString("method", VolumeCalibrationProfile.METHOD_TONE_1K)
                        .takeIf { it == VolumeCalibrationProfile.METHOD_VOICE_REF }
                        ?: VolumeCalibrationProfile.METHOD_TONE_1K,
                )
                if (!VolumeCalibrationMath.profileIsValid(profile)) continue
                if (byKey.size >= VolumeCalibrationProfile.MAX_PROFILES && profile.deviceKey !in byKey) continue
                byKey[profile.deviceKey] = profile
            } catch (_: Exception) {
                continue
            }
        }
        return byKey.values.toList()
    }

    fun JSONObject.optNullableLong(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null
}
