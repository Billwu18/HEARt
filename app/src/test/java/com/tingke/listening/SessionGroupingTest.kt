package com.tingke.listening

import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.ListeningSession
import com.tingke.listening.data.SessionGrouping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionGroupingTest {

    private fun s(
        id: String,
        startMs: Long,
        endMs: Long? = startMs + 60_000L,
        countedMs: Long = 60_000L,
        kind: HeadphoneKind = HeadphoneKind.BLUETOOTH,
        name: String? = null,
        correctedMs: Long = 0L,
    ) = ListeningSession(
        id = id,
        startMs = startMs,
        endMs = endMs,
        countedMs = countedMs,
        kind = kind,
        correctedMs = correctedMs,
        deviceName = name,
    )

    @Test
    fun namesGroupByModelAndUnnamedGroupByKind() {
        val groups = SessionGrouping.group(
            listOf(
                s("a", 1_000L, name = "Moondrop Golden Ages 2"),
                s("b", 2_000L, kind = HeadphoneKind.WIRED, name = "Buds Pro"),
                s("c", 3_000L, kind = HeadphoneKind.BLUETOOTH, name = "Moondrop Golden Ages 2"),
                s("d", 4_000L),
                s("e", 5_000L, kind = HeadphoneKind.WIRED),
            )
        )
        assertEquals(4, groups.size)
        assertEquals(listOf("Moondrop Golden Ages 2", "Buds Pro", "蓝牙耳机", "有线耳机"), groups.map { it.title })
        assertEquals(2, groups[0].count)
        assertEquals(120_000L, groups[0].effectiveMs)
        assertTrue(groups[0].named)
        assertFalse(groups[2].named)
        assertEquals("蓝牙耳机", groups[2].kindLabel)
    }

    @Test
    fun sameNameSessionsAreSummedAndSortedChronologically() {
        val groups = SessionGrouping.group(
            listOf(
                s("late", 3_000L, countedMs = 90_000L, name = "Model X"),
                s("early", 1_000L, countedMs = 30_000L, name = "Model X"),
            )
        )
        assertEquals(1, groups.size)
        assertEquals(listOf("early", "late"), groups[0].sessions.map { it.id })
        assertEquals(120_000L, groups[0].effectiveMs)
        assertEquals("Model X", groups[0].title)
        assertEquals("蓝牙耳机", groups[0].kindLabel)
    }

    @Test
    fun effectiveMsUsesUserCorrectionAndOpenSessionIsFlagged() {
        val groups = SessionGrouping.group(
            listOf(
                s("closed", 1_000L, countedMs = 120_000L, correctedMs = 20_000L, name = "Model X"),
                s("open", 2_000L, endMs = null, countedMs = 45_000L, name = "Model X"),
            )
        )
        assertEquals(1, groups.size)
        assertEquals(145_000L, groups[0].effectiveMs)
        assertTrue(groups[0].hasOpenSession)
    }

    @Test
    fun blankOrWhitespaceNamesFallBackToKindAndAreTrimmed() {
        val groups = SessionGrouping.group(
            listOf(
                s("blank", 1_000L, name = "   "),
                s("padded", 2_000L, name = "  Buds  "),
            )
        )
        assertEquals(listOf("蓝牙耳机", "Buds"), groups.map { it.title })
        assertEquals("kind:bluetooth", groups[0].key)
        assertEquals("name:Buds", groups[1].key)
    }

    @Test
    fun groupsOrderByFirstSessionStartAndEmptyInputHasNoGroups() {
        val groups = SessionGrouping.group(
            listOf(
                s("b1", 5_000L, name = "B"),
                s("a1", 1_000L, name = "A"),
                s("b2", 6_000L, name = "B"),
            )
        )
        assertEquals(listOf("A", "B"), groups.map { it.title })
        assertTrue(SessionGrouping.group(emptyList()).isEmpty())
    }

    @Test
    fun todayNewestFirstOrdersGroupsAndMembersDescendingWhileDefaultStaysChronological() {
        val sessions = listOf(
            s("a-early", 1_000L, name = "A"),
            s("b-mid", 5_000L, name = "B"),
            s("a-late", 9_000L, name = "A"),
            s("b-late", 10_000L, name = "B"),
        )
        // Calendar/historical default: oldest group/member first.
        val chronological = SessionGrouping.group(sessions)
        assertEquals(listOf("A", "B"), chronological.map { it.title })
        assertEquals(listOf("a-early", "a-late"), chronological[0].sessions.map { it.id })
        // Today: the group with the freshest session is first and its members are newest-first.
        val newestFirst = SessionGrouping.group(sessions, newestFirst = true)
        assertEquals(listOf("B", "A"), newestFirst.map { it.title })
        assertEquals(listOf("a-late", "a-early"), newestFirst[1].sessions.map { it.id })
        assertEquals(listOf("b-late", "b-mid"), newestFirst[0].sessions.map { it.id })
        assertEquals(120_000L, newestFirst[1].effectiveMs)
    }
}
