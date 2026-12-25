package com.tingke.listening

import com.tingke.listening.data.WeeklyReminderTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class WeeklyReminderTimeTest {

    private val zone = ZoneOffset.UTC

    private fun ts(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Long =
        LocalDateTime.of(y, m, d, h, min).toInstant(zone).toEpochMilli()

    @Test
    fun nextTriggerForLaterThisWeek() {
        // Friday 15:00 -> next Monday 09:00
        assertEquals(
            ts(2026, 12, 21, 9, 0),
            WeeklyReminderTime.nextTriggerMs(ts(2026, 12, 18, 15), 1, 9, zone),
        )
    }

    @Test
    fun sameWeekdayLaterTodayIsUsed() {
        // Friday 08:00 -> Friday 09:00 same day
        assertEquals(
            ts(2026, 12, 18, 9, 0),
            WeeklyReminderTime.nextTriggerMs(ts(2026, 12, 18, 8), 5, 9, zone),
        )
    }

    @Test
    fun sameExactTimeMovesToNextWeek() {
        assertEquals(
            ts(2026, 12, 25, 9, 0),
            WeeklyReminderTime.nextTriggerMs(ts(2026, 12, 18, 9, 0), 5, 9, zone),
        )
    }

    @Test
    fun sundayToMondayRollsOverWeekend() {
        assertEquals(
            ts(2026, 12, 21, 9, 0),
            WeeklyReminderTime.nextTriggerMs(ts(2026, 12, 20, 23, 0), 1, 9, zone),
        )
    }

    @Test
    fun invalidInputsAreClampedToValidDayAndHour() {
        assertEquals(
            ts(2026, 12, 20, 23, 0),
            WeeklyReminderTime.nextTriggerMs(ts(2026, 12, 18, 15), 99, 99, zone),
        )
        assertEquals("周一 09:00", WeeklyReminderTime.describe(1, 9))
        assertEquals("周日 23:00", WeeklyReminderTime.describe(7, 23))
        assertEquals("周日 00:00", WeeklyReminderTime.describe(7, 0))
    }
}
