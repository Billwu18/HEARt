package com.tingke.listening

import com.tingke.listening.data.I18n
import com.tingke.listening.data.TransferLog
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

class TransferLogTest {

    private val zone = ZoneOffset.UTC
    private lateinit var before: String

    @Before
    fun rememberLanguage() {
        before = I18n.language
    }

    @After
    fun restoreLanguage() {
        I18n.setLanguage(if (before == "en") "en" else "zh")
    }

    @Test
    fun timeLabelFollowsCurrentLanguageAndKeepsTodaySpecialCase() {
        val at = Instant.parse("2026-12-20T14:40:00Z").toEpochMilli()
        val sameDay = Instant.parse("2026-12-20T18:00:00Z").toEpochMilli()
        val laterDay = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()

        I18n.setLanguage("zh")
        assertEquals("今天 14:40", TransferLog.timeLabel(at, sameDay, zone))
        assertEquals("12月20日 14:40", TransferLog.timeLabel(at, laterDay, zone))

        I18n.setLanguage("en")
        assertEquals("Today 14:40", TransferLog.timeLabel(at, sameDay, zone))
        assertEquals("Dec 20 14:40", TransferLog.timeLabel(at, laterDay, zone))
    }

    @Test
    fun importAndExportReceiptsUseLocalizedDateAndNaturalPlurals() {
        val at = Instant.parse("2026-12-20T14:40:00Z").toEpochMilli()
        val now = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
        val sameDayNow = Instant.parse("2026-12-20T18:00:00Z").toEpochMilli()

        I18n.setLanguage("zh")
        assertEquals(
            "上次导入：12月20日 14:40 · 1 段记录 · 0 条听后感",
            TransferLog.importReceiptText(TransferLog.Entry(at, sessions = 1, feelings = 0), now, zone),
        )
        assertEquals(
            "上次导出：12月20日 14:40 · 2 段记录",
            TransferLog.exportReceiptText(TransferLog.Entry(at, sessions = 2), now, zone),
        )

        I18n.setLanguage("en")
        assertEquals(
            "Last import: Dec 20 14:40 · 1 session · 0 check-ins",
            TransferLog.importReceiptText(TransferLog.Entry(at, sessions = 1, feelings = 0), now, zone),
        )
        assertEquals(
            "Last import: Today 14:40 · 2 sessions · 1 check-in",
            TransferLog.importReceiptText(TransferLog.Entry(at, sessions = 2, feelings = 1), sameDayNow, zone),
        )
        assertEquals(
            "Last export: Dec 20 14:40 · 1 session",
            TransferLog.exportReceiptText(TransferLog.Entry(at, sessions = 1), now, zone),
        )
        assertEquals(
            "Last export: Dec 20 14:40 · 3 sessions",
            TransferLog.exportReceiptText(TransferLog.Entry(at, sessions = 3), now, zone),
        )
    }
}
