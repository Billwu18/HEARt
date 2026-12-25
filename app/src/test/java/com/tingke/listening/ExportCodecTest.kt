package com.tingke.listening

import com.tingke.listening.data.BreakRecord
import com.tingke.listening.data.DayRecord
import com.tingke.listening.data.ExportCodec
import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.HearingFeeling
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.PersistedState
import com.tingke.listening.data.ThemeMode
import com.tingke.listening.data.VolumeCalibrationProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportCodecTest {

    private fun sample() = PersistedState(
        onboardingSeen = true,
        trackingEnabled = true,
        pauseInviteOn = true,
        sessions = listOf(
            ListeningSession(
                "a", 1000L, 61000L, 60000L, HeadphoneKind.BLUETOOTH, 15000L, "没戴耳机", "Moondrop Golden Ages 2",
                volumePctMs = 1_500_000L, volumeMs = 30_000L,
            ),
            ListeningSession("open", 120000L, null, 30000L, HeadphoneKind.WIRED),
        ),
        days = mapOf("1970-01-01" to DayRecord(1000L, 120000L, 55000L, 8000L)),
        breaks = listOf(BreakRecord("b1", 3000L, 30)),
        weeklyAnchor = "午休前",
        weeklyAnchorWeek = "2026-12-14",
        weeklyOptOutWeek = null,
        feelings = listOf(HearingFeeling("feel-a", "a", 70000L, ringing = 1, muffled = 2, fullness = 0)),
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

    private fun sampleCalibration(): VolumeCalibrationProfile {
        val gains = List(16) { i -> if (i == 0) null else (-2.0 * (15 - i)) }
        return VolumeCalibrationProfile(
            deviceKey = "v1|8|test headphone",
            label = "Test Headphone",
            kind = HeadphoneKind.BLUETOOTH,
            deviceType = 8,
            maxIndex = 15,
            anchorIndex = 8,
            anchorSplDb = 65.0,
            anchorDigitalDbfs = -30.0,
            gainDb = gains,
            createdAtMs = 1700000000000L,
        )
    }

    @Test
    fun exportV2IncludesFeelingsOptInNamesAndSettingsAndRoundTrips() {
        val now = 1700000000000L
        val text = ExportCodec.build(sample(), now)
        val root = JSONObject(text)
        assertEquals("tingke", root.getString("app"))
        assertEquals("tingke-export", root.getString("format"))
        assertEquals(3, root.getInt("schemaVersion"))
        assertEquals("90d-detail-12mo-daily", root.getString("retention"))
        assertTrue(root.has("exportedAt"))
        assertTrue(root.has("feelings"))
        assertTrue(text.contains("Moondrop Golden Ages 2"))
        assertFalse(text.contains("address"))
        assertFalse(text.contains("MAC"))
        assertFalse(text.contains("Golden Ages 2\", \"mac"))

        val payload = ExportCodec.parse(text)
        assertNotNull(payload)
        payload!!
        assertEquals(2, payload.sessions.size)
        assertEquals(1, payload.breaks.size)
        assertEquals(1, payload.feelings.size)
        assertEquals("feel-a", payload.feelings[0].id)
        assertEquals("a", payload.feelings[0].sessionId)
        assertEquals(3, payload.feelings[0].symptomScore)
        assertEquals("Moondrop Golden Ages 2", payload.sessions.first { it.id == "a" }.deviceName)
        assertEquals(50, payload.sessions.first { it.id == "a" }.avgVolumePercent)
        assertNull(payload.sessions.first { it.id == "open" }.deviceName)
        assertEquals("午休前", payload.weeklyAnchor)
        assertEquals("2026-12-14", payload.weeklyAnchorWeek)
        assertTrue(payload.pauseInviteOn)
        assertTrue(payload.showFeelingEstimate)
        assertTrue(payload.captureDeviceNames)
        assertFalse(payload.autoResumeOnBoot)
        assertTrue(payload.showVolumeEstimate)
        assertEquals(420, payload.weeklyBudgetMinutes)
        assertTrue(payload.weeklyReminderEnabled)
        assertEquals(3, payload.weeklyReminderDay)
        assertEquals(20, payload.weeklyReminderHour)
        assertTrue(payload.liveUpdateEnabled)
        assertEquals(90, payload.liveUpdateThresholdMinutes)
        assertTrue(payload.showMultiFactorEstimate)
        assertEquals("custom", payload.themeMode)
        assertEquals("#0061A4", payload.themeSeedHex)
        assertEquals(1, payload.volumeCalibrations.size)
        assertEquals("Test Headphone", payload.volumeCalibrations[0].label)
        assertNull(payload.volumeCalibrations[0].gainDb[0])
        assertEquals(0.0, payload.volumeCalibrations[0].gainDb[15]!!, 0.0001)
        assertEquals(-30.0, payload.volumeCalibrations[0].anchorDigitalDbfs, 0.0001)
        // Imported open sessions become closed historical records, never a resumed timer.
        val importedOpen = payload.sessions.first { it.id == "open" }
        assertEquals(120000L + 30000L, importedOpen.endMs)
        assertEquals(30000L, importedOpen.countedMs)
        assertFalse(payload.sessions.any { it.endMs == null })
    }

    @Test
    fun noDeviceNameIsWrittenWhenCaptureWasNotEnabled() {
        val text = ExportCodec.build(sample().copy(captureDeviceNames = false, sessions = sample().sessions.map { it.copy(deviceName = null) }), 0L)
        assertFalse(text.contains("Moondrop"))
        assertFalse(text.contains("Golden Ages"))
        val payload = ExportCodec.parse(text)!!
        assertTrue(payload.sessions.all { it.deviceName == null })
    }

    @Test
    fun importingPausesTrackingAndReplacesLedgerAndFeelings() {
        val payload = ExportCodec.parse(ExportCodec.build(sample(), 0L))!!
        val after = ExportCodec.applyImport(PersistedState(onboardingSeen = true, trackingEnabled = true), payload)
        assertTrue(after.statsPaused)
        assertFalse(after.sessions.any { it.endMs == null })
        assertEquals(payload.sessions, after.sessions)
        assertEquals(payload.days, after.days)
        assertEquals(payload.feelings, after.feelings)
        assertTrue(after.showFeelingEstimate)
        assertTrue(after.captureDeviceNames)
        assertFalse(after.autoResumeOnBoot)
        assertTrue(after.showVolumeEstimate)
        assertEquals(420, after.weeklyBudgetMinutes)
        assertTrue(after.weeklyReminderEnabled)
        assertEquals(3, after.weeklyReminderDay)
        assertEquals(20, after.weeklyReminderHour)
        assertTrue(after.liveUpdateEnabled)
        assertEquals(90, after.liveUpdateThresholdMinutes)
        assertTrue(after.showMultiFactorEstimate)
        assertEquals(ThemeMode.CUSTOM, after.themeMode)
        assertEquals("#0061A4", after.themeSeedHex)
        assertTrue(after.onboardingSeen)
        assertTrue(after.trackingEnabled)
        assertNull(after.lastObservedAt)
    }

    @Test
    fun acceptsVersionOneExportsWithoutNewFields() {
        val v1 = """
            {"app":"tingke","format":"tingke-export","schemaVersion":1,"exportedAt":"2026-12-18T00:00:00Z",
             "sessions":[{"id":"old","startMs":1000,"endMs":61000,"countedMs":60000,"kind":"wired","correctedMs":0,"correctionReason":null}],
             "days":{},"breaks":[],"pauseInviteOn":true,"weeklyAnchor":null,"weeklyAnchorWeek":null,"weeklyOptOutWeek":null,
             "retention":"90d-detail-12mo-daily"}
        """.trimIndent()
        val payload = ExportCodec.parse(v1)
        assertNotNull(payload)
        payload!!
        assertEquals(1, payload.sessions.size)
        assertNull(payload.sessions[0].deviceName)
        assertTrue(payload.feelings.isEmpty())
        assertFalse(payload.showFeelingEstimate)
        assertFalse(payload.captureDeviceNames)
        assertTrue(payload.autoResumeOnBoot)
        assertTrue(payload.pauseInviteOn)
        assertFalse(payload.liveUpdateEnabled)
        assertEquals(60, payload.liveUpdateThresholdMinutes)
        assertFalse(payload.showMultiFactorEstimate)
        assertEquals("fixed", payload.themeMode)
        assertEquals("#006A60", payload.themeSeedHex)
        assertTrue(payload.volumeCalibrations.isEmpty())
    }

    @Test
    fun rejectsForeignOrUnsupportedFiles() {
        assertNull(ExportCodec.parse("not json"))
        assertNull(ExportCodec.parse("{}"))
        assertNull(ExportCodec.parse("""{"app":"other","format":"tingke-export","schemaVersion":1}"""))
        assertNull(ExportCodec.parse("""{"app":"tingke","format":"tingke-export","schemaVersion":0,"sessions":[]}"""))
        assertNull(ExportCodec.parse("""{"app":"tingke","format":"tingke-export","schemaVersion":4,"sessions":[]}"""))
    }

    @Test
    fun rejectsMalformedSessions() {
        val valid = ExportCodec.build(sample(), 0L)
        assertNull(ExportCodec.parse(valid.replace("\"kind\": \"wired\"", "\"kind\": \"speaker\"")))
        assertNull(ExportCodec.parse(valid.replace("\"countedMs\": 60000", "\"countedMs\": -5")))
    }

    @Test
    fun rejectsMalformedOrOrphanFeelings() {
        val valid = ExportCodec.build(sample(), 0L)
        assertNull(ExportCodec.parse(valid.replace("\"sessionId\": \"a\"", "\"sessionId\": \"ghost\"")))
        assertNull(ExportCodec.parse(valid.replace("\"ringing\": 1", "\"ringing\": 9")))
        assertNull(ExportCodec.parse(valid.replace("\"atMs\": 70000", "\"atMs\": -1")))
    }

    @Test
    fun unknownWeeklyAnchorFallsBackToNullInsteadOfTrustingIt() {
        val text = ExportCodec.build(sample(), 0L).replace("\"weeklyAnchor\": \"午休前\"", "\"weeklyAnchor\": \"随便\"")
        val payload = ExportCodec.parse(text)
        assertNotNull(payload)
        assertNull(payload!!.weeklyAnchor)
        assertNull(payload.weeklyAnchorWeek)
    }

    @Test
    fun volumeStepHistogramSurvivesExportAndImportRoundTrip() {
        val steps = listOf(10_000L, 0L, 20_000L, 30_000L)
        val original = sample().copy(
            sessions = listOf(
                sample().sessions[0].copy(
                    volumeMs = 60_000L,
                    volumePctMs = 2_400_000L,
                    volumeStepMs = steps,
                    volumeMaxIndex = 3,
                    volumeDeviceType = 8,
                ),
                sample().sessions[1],
            ),
        )
        val text = ExportCodec.build(original, 0L)
        val payload = ExportCodec.parse(text)!!
        val exported = payload.sessions.first { it.id == "a" }
        assertEquals(steps, exported.volumeStepMs)
        assertEquals(3, exported.volumeMaxIndex)
        assertEquals(8, exported.volumeDeviceType)
        assertEquals(original.sessions[0], exported)

        // A legacy session without histogram data still imports with empty defaults.
        val legacy = payload.sessions.first { it.id == "open" }
        assertTrue(legacy.volumeStepMs.isEmpty())
        assertEquals(0, legacy.volumeMaxIndex)
        assertEquals(0, legacy.volumeDeviceType)

        // Importing keeps the histogram on the replaced ledger.
        val after = ExportCodec.applyImport(PersistedState(onboardingSeen = true), payload)
        assertEquals(steps, after.sessions.first { it.id == "a" }.volumeStepMs)
        assertEquals(8, after.sessions.first { it.id == "a" }.volumeDeviceType)
    }

    @Test
    fun malformedExportedHistogramIsClearedButSessionStillImports() {
        val valid = ExportCodec.build(sample(), 0L)
        val root = JSONObject(valid)
        val sessions = root.getJSONArray("sessions")
        val target = (0 until sessions.length())
            .map { sessions.getJSONObject(it) }
            .first { it.getString("id") == "a" }
            .apply {
                put(
                    "volumeStepMs",
                    org.json.JSONArray().put(1000L).put(2000L),
                )
                put("volumeMaxIndex", 3)
                put("volumeDeviceType", 8)
            }
        val payload = ExportCodec.parse(root.toString())
        assertNotNull(payload)
        val imported = payload!!.sessions.first { it.id == "a" }
        assertTrue(imported.volumeStepMs.isEmpty())
        assertEquals(0, imported.volumeMaxIndex)
        assertEquals(0, imported.volumeDeviceType)
        assertEquals(60_000L, imported.countedMs)
    }
}
