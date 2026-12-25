package com.tingke.listening

import com.tingke.listening.data.HealthListeningTips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HealthListeningTipsTest {

    @Test
    fun containsExactlyThe36ProvidedHealthTipsWithoutDuplicates() {
        val tips = HealthListeningTips.all
        assertEquals(36, tips.size)
        assertEquals("耳机音量不宜超过最高音量的六成。", tips.first())
        assertEquals("横过道路时应摘下耳机，避免音乐分心。", tips.last())
        assertEquals(36, tips.toSet().size)
        assertTrue(tips.all { it.isNotBlank() && it.endsWith("。") })
        assertTrue(tips.all { it.length in 16..18 })
    }

    @Test
    fun nextIndexCyclesThroughAllTipsAndRecoversFromBadIndex() {
        assertEquals(1, HealthListeningTips.nextIndex(0))
        assertEquals(35, HealthListeningTips.nextIndex(34))
        assertEquals(0, HealthListeningTips.nextIndex(35))
        assertEquals(0, HealthListeningTips.nextIndex(-1))
        assertEquals(0, HealthListeningTips.nextIndex(36))
        // Walking from any start must visit each tip exactly once before wrapping.
        val visited = mutableSetOf<Int>()
        var i = 17
        repeat(36) {
            assertTrue(visited.add(i))
            i = HealthListeningTips.nextIndex(i)
        }
        assertEquals(17, i)
        assertEquals(36, visited.size)
    }

    @Test
    fun initialIndexStaysInRangeAndCanStartAnywhere() {
        repeat(100) { seed ->
            val i = HealthListeningTips.initialIndex(Random(seed))
            assertTrue(i in HealthListeningTips.all.indices)
        }
        val starts = (0..200).map { HealthListeningTips.initialIndex(Random(it)) }.toSet()
        assertTrue(starts.size > 1)
    }
}
