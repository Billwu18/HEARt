package com.tingke.listening

import com.tingke.listening.data.ElapsedTimePolicy
import com.tingke.listening.data.TingkeTime
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class ElapsedTimePolicyTest {
    @Test
    fun validMonotonicIntervalIsCounted() {
        assertEquals(1_000L, ElapsedTimePolicy.deltaOrZero(10_000L, 11_000L, 2_500L))
    }

    @Test
    fun monotonicClockRollbackDoesNotCreateNegativeOrWrappedDuration() {
        assertEquals(0L, ElapsedTimePolicy.deltaOrZero(11_000L, 10_000L, 2_500L))
        assertEquals(0L, ElapsedTimePolicy.deltaOrZero(Long.MAX_VALUE - 5L, Long.MIN_VALUE + 5L, 2_500L))
    }

    @Test
    fun longSchedulingGapIsNotCountedAsContinuousListening() {
        assertEquals(0L, ElapsedTimePolicy.deltaOrZero(10_000L, 13_000L, 2_500L))
    }

    @Test
    fun oneInstantCanBelongToDifferentLocalDatesWithoutChangingElapsedTime() {
        val instant = Instant.parse("2026-12-28T18:30:00Z")
        assertEquals("2026-12-28", TingkeTime.dayKey(instant.toEpochMilli(), ZoneOffset.UTC))
        assertEquals("2026-12-29", TingkeTime.dayKey(instant.toEpochMilli(), ZoneId.of("Asia/Kuala_Lumpur")))
        // The monotonic interval remains valid and unchanged regardless of the display timezone.
        assertEquals(1_000L, ElapsedTimePolicy.deltaOrZero(50_000L, 51_000L, 2_500L))
    }

    @Test
    fun localCalendarWindowUsesCalendarDaysAcrossDstTransition() {
        val zone = ZoneId.of("America/New_York")
        val now = LocalDateTime.of(2026, 3, 9, 12, 0).atZone(zone).toInstant().toEpochMilli()
        val dates = TingkeTime.lastNDates(now, 3, zone)

        assertEquals(listOf("2026-03-07", "2026-03-08", "2026-03-09"), dates.map { it.toString() })
    }
}
