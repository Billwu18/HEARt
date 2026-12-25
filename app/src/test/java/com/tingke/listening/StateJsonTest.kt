package com.tingke.listening

import com.tingke.listening.data.BreakRecord
import com.tingke.listening.data.DayRecord
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.StateJson
import com.tingke.listening.data.ThemeDarkMode
import com.tingke.listening.data.ThemeMode
import com.tingke.listening.data.VolumeCalibrationProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateJsonTest {

    private fun sampleCalibration(): VolumeCalibrationProfile {
        val gains = List(16) { i -> if (i == 0) null else (-2.0 * (15 - i)) }
        return VolumeCalibrationProfile(
            deviceKey = "v1|8|test headphones",
            label = "Test Headphones",
            kind = HeadphoneKind.BLUETOOTH,
            deviceType = 8,
            maxIndex = 15,
            anchorIndex = 8,
            anchorSplDb = 65.0,
            anchorDigitalDbfs = -30.0,
            gainDb = gains,
            createdAtMs = 1_700_000_000_000L,
        )
    }

    private fun sample() = PersistedState(
        onboardingSeen = true,
        trackingEnabled = true,
        statsPaused = false,
        pauseInviteOn = true,
        sessions = listOf(
            ListeningSession("a", 1000L, 4000L, 3000L, HeadphoneKind.BLUETOOTH, 1000L, "没在听"),
            ListeningSession("b", 5000L, null, 2000L, HeadphoneKind.WIRED),
        ),
        days = mapOf(
            "2026-12-18" to DayRecord(1000L, 6000L, 5000L, 800L),
            "2026-12-17" to DayRecord(2000L, 3000L, 1000L, 0L),
        ),
        breaks = listOf(BreakRecord("br1", 3000L, 30), BreakRecord("br2", 4000L, 30)),
        weeklyAnchor = "午休前",
        weeklyAnchorWeek = "2026-12-14",
        weeklyOptOutWeek = "2026-12-07",
        lastObservedAt = 9000L,
    )

    @Test
    fun stateRoundTripsExactly() {
        val original = sample()
        val decoded = StateJson.decode(StateJson.encode(original))
        assertEquals(original, decoded)
    }

    @Test
    fun invalidJsonReturnsNull() {
        assertNull(StateJson.decode("not json"))
        assertNull(StateJson.decode(""))
        // A syntactically valid but empty object maps to the default state, not to a crash.
        assertEquals(PersistedState(), StateJson.decode("{}"))
    }

    @Test
    fun defaultStateIsUsable() {
        val decoded = StateJson.decode("{}")
        assertTrue(decoded != null)
        assertFalse(decoded!!.pauseInviteOn)
        assertFalse(decoded.onboardingSeen)
        assertTrue(decoded.sessions.isEmpty())
    }

    @Test
    fun malformedSessionRejectsWholeList() {
        val bad = StateJson.encode(sample()).replace("\"kind\":\"wired\"", "\"kind\":\"speaker\"")
        assertNull(StateJson.decode(bad)?.sessions?.takeIf { it.size > 1 })
    }

    @Test
    fun unknownAnchorAndMalformedWeekAreIgnored() {
        val json = StateJson.encode(sample())
            .replace("\"weeklyAnchor\":\"午休前\"", "\"weeklyAnchor\":\"凌晨三点\"")
            .replace("\"weeklyAnchorWeek\":\"2026-12-14\"", "\"weeklyAnchorWeek\":\"not-a-date\"")
        val decoded = StateJson.decode(json)!!
        assertNull(decoded.weeklyAnchor)
        assertNull(decoded.weeklyAnchorWeek)
    }

    @Test
    fun malformedDayKeysAreSkipped() {
        val json = StateJson.encode(sample()).replace("\"2026-12-17\":", "\"not-a-day\":")
        val decoded = StateJson.decode(json)!!
        assertEquals(1, decoded.days.size)
        assertTrue(decoded.days.containsKey("2026-12-18"))
    }

    @Test
    fun feelingsDeviceNamesAndSettingsRoundTrip() {
        val original = sample().copy(
            sessions = sample().sessions.mapIndexed { i, s ->
                if (i == 0) s.copy(deviceName = "Moondrop Golden Ages 2", volumeMs = 2_000L, volumePctMs = 100_000L) else s
            },
            feelings = listOf(HearingFeeling("feel-a", "a", 1234L, 2, 1, 0)),
            showFeelingEstimate = true,
            captureDeviceNames = true,
            autoResumeOnBoot = false,
            showVolumeEstimate = true,
            weeklyBudgetMinutes = 420,
            weeklyReminderEnabled = true,
            weeklyReminderDay = 3,
            weeklyReminderHour = 20,
            liveUpdateEnabled = true,
            liveUpdateThresholdMinutes = 90,
            showMultiFactorEstimate = true,
            themeMode = ThemeMode.CUSTOM,
            themeSeedHex = "#0061A4",
            volumeCalibrations = listOf(sampleCalibration()),
        )
        val decoded = StateJson.decode(StateJson.encode(original))
        assertEquals(original, decoded)
        assertEquals("Moondrop Golden Ages 2", decoded!!.sessions[0].deviceName)
        assertEquals(3, decoded.feelings[0].symptomScore)
        assertEquals(50, decoded.sessions[0].avgVolumePercent)
        assertEquals(420, decoded.weeklyBudgetMinutes)
        assertEquals(3, decoded.weeklyReminderDay)
        assertEquals(20, decoded.weeklyReminderHour)
        assertTrue(decoded.liveUpdateEnabled)
        assertEquals(90, decoded.liveUpdateThresholdMinutes)
        assertTrue(decoded.showMultiFactorEstimate)
        assertEquals(ThemeMode.CUSTOM, decoded.themeMode)
        assertEquals("#0061A4", decoded.themeSeedHex)
        assertEquals(1, decoded.volumeCalibrations.size)
        assertEquals("Test Headphones", decoded.volumeCalibrations[0].label)
        assertNull(decoded.volumeCalibrations[0].gainDb[0])
        assertEquals(-30.0, decoded.volumeCalibrations[0].anchorDigitalDbfs, 0.0001)
    }

    @Test
    fun olderStateWithoutNewFieldsUsesSafeDefaults() {
        val root = JSONObject(StateJson.encode(sample()))
        root.remove("feelings")
        root.remove("showFeelingEstimate")
        root.remove("captureDeviceNames")
        root.remove("autoResumeOnBoot")
        root.remove("showVolumeEstimate")
        root.remove("weeklyBudgetMinutes")
        root.remove("weeklyReminderEnabled")
        root.remove("weeklyReminderDay")
        root.remove("weeklyReminderHour")
        root.remove("liveUpdateEnabled")
        root.remove("liveUpdateThresholdMinutes")
        root.remove("showMultiFactorEstimate")
        root.remove("themeMode")
        root.remove("themeSeedHex")
        root.remove("darkMode")
        root.remove("volumeCalibrations")
        val sessions = root.getJSONArray("sessions")
        for (i in 0 until sessions.length()) {
            sessions.getJSONObject(i).remove("deviceName")
            sessions.getJSONObject(i).remove("volumeMs")
            sessions.getJSONObject(i).remove("volumePctMs")
        }
        val decoded = StateJson.decode(root.toString())!!
        assertTrue(decoded.feelings.isEmpty())
        assertFalse(decoded.showFeelingEstimate)
        assertFalse(decoded.captureDeviceNames)
        assertTrue(decoded.autoResumeOnBoot)
        assertTrue(decoded.sessions.all { it.deviceName == null })
        assertFalse(decoded.showVolumeEstimate)
        assertEquals(0, decoded.weeklyBudgetMinutes)
        assertFalse(decoded.weeklyReminderEnabled)
        assertEquals(1, decoded.weeklyReminderDay)
        assertEquals(9, decoded.weeklyReminderHour)
        assertFalse(decoded.liveUpdateEnabled)
        assertEquals(60, decoded.liveUpdateThresholdMinutes)
        assertFalse(decoded.showMultiFactorEstimate)
        assertEquals(ThemeMode.FIXED, decoded.themeMode)
        assertEquals("#006A60", decoded.themeSeedHex)
        assertEquals(ThemeDarkMode.SYSTEM, decoded.darkMode)
        assertTrue(decoded.volumeCalibrations.isEmpty())
        assertNull(decoded.sessions[0].avgVolumePercent)
    }

    @Test
    fun themeSeedNormalisesLowercaseAndFallsBackWhenMalformed() {
        val lower = StateJson.encode(sample().copy(themeMode = ThemeMode.CUSTOM, themeSeedHex = "#0061a4"))
        assertEquals("#0061A4", StateJson.decode(lower)!!.themeSeedHex)
        val bad = lower.replace("#0061A4", "0061A4")
        assertEquals("#006A60", StateJson.decode(bad)!!.themeSeedHex)
        val badMode = StateJson.encode(sample()).replace("\"themeMode\":\"fixed\"", "\"themeMode\":\"neon\"")
        assertEquals(ThemeMode.FIXED, StateJson.decode(badMode)!!.themeMode)
    }

    @Test
    fun darkModePreferenceRoundTripsAndKeepsOtherAppearanceSettings() {
        ThemeDarkMode.entries.forEach { mode ->
            val original = sample().copy(
                themeMode = ThemeMode.MONET,
                themeSeedHex = "#0061A4",
                darkMode = mode,
            )
            val decoded = StateJson.decode(StateJson.encode(original))!!
            assertEquals(mode, decoded.darkMode)
            assertEquals(ThemeMode.MONET, decoded.themeMode)
            assertEquals("#0061A4", decoded.themeSeedHex)
            assertEquals(original, decoded)
        }
        // A saved dark override is written as a stable token and a custom seed still survives it.
        val saved = StateJson.encode(sample().copy(themeMode = ThemeMode.CUSTOM, themeSeedHex = "#B3261E", darkMode = ThemeDarkMode.DARK))
        assertTrue(saved.contains("\"darkMode\":\"dark\""))
        val savedDecoded = StateJson.decode(saved)!!
        assertEquals(ThemeDarkMode.DARK, savedDecoded.darkMode)
        assertEquals(ThemeMode.CUSTOM, savedDecoded.themeMode)
        assertEquals("#B3261E", savedDecoded.themeSeedHex)
    }

    @Test
    fun missingNullOrUnknownDarkModeFallsBackToSystemWithoutLosingState() {
        val baseline = sample()
        val encoded = StateJson.encode(baseline.copy(darkMode = ThemeDarkMode.DARK))

        val missing = JSONObject(encoded).apply { remove("darkMode") }
        val fromMissing = StateJson.decode(missing.toString())!!
        assertEquals(ThemeDarkMode.SYSTEM, fromMissing.darkMode)
        assertEquals(baseline, fromMissing)

        val nullValue = StateJson.decode(encoded.replace("\"darkMode\":\"dark\"", "\"darkMode\":null"))!!
        assertEquals(ThemeDarkMode.SYSTEM, nullValue.darkMode)
        assertEquals(baseline, nullValue)

        val unknownValue = StateJson.decode(encoded.replace("\"darkMode\":\"dark\"", "\"darkMode\":\"auto\""))!!
        assertEquals(ThemeDarkMode.SYSTEM, unknownValue.darkMode)
        assertEquals(baseline, unknownValue)

        val emptyValue = StateJson.decode(encoded.replace("\"darkMode\":\"dark\"", "\"darkMode\":\"\""))!!
        assertEquals(ThemeDarkMode.SYSTEM, emptyValue.darkMode)
    }

    @Test
    fun malformedOrOrphanFeelingsAreDroppedWhenLoadingState() {
        val base = StateJson.encode(sample())
        val bad = base.replace("\"feelings\":[]", "\"feelings\":[{\"id\":\"x\",\"sessionId\":\"a\",\"atMs\":1,\"ringing\":9,\"muffled\":0,\"fullness\":0}]")
        assertTrue(StateJson.decode(bad)!!.feelings.isEmpty())

        val orphan = base.replace(
            "\"feelings\":[]",
            "\"feelings\":[{\"id\":\"x\",\"sessionId\":\"ghost\",\"atMs\":1,\"ringing\":1,\"muffled\":0,\"fullness\":0}]",
        )
        assertTrue(StateJson.decode(orphan)!!.feelings.isEmpty())
    }

    @Test
    fun deviceNameIsTrimmedAndCapped() {
        val longName = "x".repeat(200)
        val json = StateJson.encode(sample()).replace("\"deviceName\":null", "\"deviceName\":\"$longName\"")
        val decoded = StateJson.decode(json)!!
        assertEquals(80, decoded.sessions[0].deviceName!!.length)
    }

    private fun histogramSession(
        steps: List<Long> = listOf(500L, 0L, 750L, 0L, 1750L),
        max: Int = 4,
        type: Int = 8,
    ): ListeningSession = sample().sessions[0].copy(
        volumeStepMs = steps,
        volumeMaxIndex = max,
        volumeDeviceType = type,
    )

    private fun decodeMutatedSession(
        session: ListeningSession,
        mutate: (JSONObject) -> Unit,
    ): ListeningSession {
        val root = JSONObject(StateJson.encode(sample().copy(sessions = listOf(session))))
        mutate(root.getJSONArray("sessions").getJSONObject(0))
        val decoded = StateJson.decode(root.toString())!!
        assertEquals(1, decoded.sessions.size)
        return decoded.sessions[0]
    }

    @Test
    fun volumeStepHistogramRoundTripsExactly() {
        val steps = listOf(500L, 0L, 750L, 0L, 1750L)
        val original = sample().copy(
            sessions = listOf(
                histogramSession(steps).copy(volumeMs = 3000L, volumePctMs = 150_000L),
                sample().sessions[1],
            ),
        )
        val decoded = StateJson.decode(StateJson.encode(original))
        assertEquals(original, decoded)
        val session = decoded!!.sessions[0]
        assertEquals(steps, session.volumeStepMs)
        assertEquals(4, session.volumeMaxIndex)
        assertEquals(8, session.volumeDeviceType)
        assertEquals(3000L, session.volumeStepMs.sum())
    }

    @Test
    fun missingVolumeHistogramFieldsKeepLegacyDefaults() {
        val session = histogramSession().copy(volumeMs = 3000L, volumePctMs = 150_000L)
        val decoded = decodeMutatedSession(session) { o ->
            o.remove("volumeStepMs")
            o.remove("volumeMaxIndex")
            o.remove("volumeDeviceType")
        }
        assertTrue(decoded.volumeStepMs.isEmpty())
        assertEquals(0, decoded.volumeMaxIndex)
        assertEquals(0, decoded.volumeDeviceType)
        // The rest of the session is untouched.
        assertEquals("a", decoded.id)
        assertEquals(3000L, decoded.countedMs)
        assertEquals(3000L, decoded.volumeMs)
        assertEquals(150_000L, decoded.volumePctMs)
        assertEquals(HeadphoneKind.BLUETOOTH, decoded.kind)
    }

    @Test
    fun invalidVolumeHistogramsAreClearedWithoutLosingTheSession() {
        val valid = histogramSession()

        // Wrong length: array no longer matches maxIndex + 1.
        val wrongLength = decodeMutatedSession(valid) { o ->
            o.getJSONArray("volumeStepMs").put(0L)
        }
        // Negative step.
        val negativeStep = decodeMutatedSession(valid) { o ->
            o.getJSONArray("volumeStepMs").put(0, -1L)
        }
        // Sum differs from countedMs (3000).
        val sumMismatch = decodeMutatedSession(valid) { o ->
            val arr = o.getJSONArray("volumeStepMs")
            arr.put(0, arr.getLong(0) + 1L)
        }
        // Device type must be positive.
        val zeroType = decodeMutatedSession(valid) { o ->
            o.put("volumeDeviceType", 0)
        }

        for (decoded in listOf(wrongLength, negativeStep, sumMismatch, zeroType)) {
            assertTrue(decoded.volumeStepMs.isEmpty())
            assertEquals(0, decoded.volumeMaxIndex)
            assertEquals(0, decoded.volumeDeviceType)
            assertEquals("a", decoded.id)
            assertEquals(1000L, decoded.startMs)
            assertEquals(4000L, decoded.endMs)
            assertEquals(3000L, decoded.countedMs)
            assertEquals(HeadphoneKind.BLUETOOTH, decoded.kind)
            assertEquals(1000L, decoded.correctedMs)
            assertEquals("没在听", decoded.correctionReason)
        }
    }
}
