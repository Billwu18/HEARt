package com.tingke.listening

import com.tingke.listening.data.I18n
import com.tingke.listening.ui.CalendarDayFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CalendarDayFormatTest {

    @Before
    fun chineseDefault() = I18n.setLanguage("zh")

    @After
    fun restoreChinese() = I18n.setLanguage("zh")

    @Test
    fun durationLabelsCoverEmptyUnderOneMinuteMinutesAndHours() {
        assertEquals("", CalendarDayFormat.durationLabel(0L))
        assertEquals("", CalendarDayFormat.durationLabel(-1_000L))
        assertEquals("<1分", CalendarDayFormat.durationLabel(30_000L))
        assertEquals("11分", CalendarDayFormat.durationLabel(11 * 60_000L))
        assertEquals("1时30分", CalendarDayFormat.durationLabel(90 * 60_000L))
        assertEquals("23时59分", CalendarDayFormat.durationLabel((23 * 60 + 59) * 60_000L))
    }

    @Test
    fun accessibilityLabelSpellsOutTodayEmptySelectionAndDurationInChinese() {
        assertEquals(
            "12月23日, 今天, 软件记录 11分, 已选中",
            CalendarDayFormat.accessibilityLabel(12, 23, 11 * 60_000L, isToday = true, selected = true),
        )
        assertEquals(
            "12月1日, 无记录",
            CalendarDayFormat.accessibilityLabel(12, 1, 0L, isToday = false, selected = false),
        )
    }

    @Test
    fun accessibilityLabelAndDurationTranslateToEnglish() {
        I18n.setLanguage("en")
        assertEquals("<1 min", I18n.translate(CalendarDayFormat.durationLabel(30_000L)))
        assertEquals("11 min", I18n.translate(CalendarDayFormat.durationLabel(11 * 60_000L)))
        assertEquals("1h 30m", I18n.translate(CalendarDayFormat.durationLabel(90 * 60_000L)))
        assertEquals(
            "12/23, Today, Software-recorded time 11 min, Selected",
            CalendarDayFormat.accessibilityLabel(12, 23, 11 * 60_000L, isToday = true, selected = true),
        )
        assertEquals(
            "12/1, No record",
            CalendarDayFormat.accessibilityLabel(12, 1, 0L, isToday = false, selected = false),
        )
    }
}
