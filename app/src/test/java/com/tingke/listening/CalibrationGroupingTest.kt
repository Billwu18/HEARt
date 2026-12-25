package com.tingke.listening

import com.tingke.listening.data.HeadphoneKind
import com.tingke.listening.data.VolumeCalibrationProfile
import com.tingke.listening.ui.CalibrationGrouping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationGroupingTest {

    private fun profile(
        key: String,
        label: String,
        createdAtMs: Long,
        kind: HeadphoneKind = HeadphoneKind.BLUETOOTH,
    ) = VolumeCalibrationProfile(
        deviceKey = key,
        label = label,
        kind = kind,
        deviceType = 8,
        maxIndex = 5,
        anchorIndex = 3,
        anchorSplDb = 65.0,
        anchorDigitalDbfs = -23.0,
        gainDb = listOf(null, -30.0, -24.0, -18.0, -10.0, 0.0),
        createdAtMs = createdAtMs,
        method = VolumeCalibrationProfile.METHOD_VOICE_REF,
    )

    @Test
    fun groupsByDeviceKeyKeepsLatestAndShowsCurrentThenNewest() {
        val profiles = listOf(
            profile("v1|8|moondrop", "Moondrop Golden Ages 2", 100L),
            profile("v1|8|moondrop", "Moondrop Golden Ages 2", 500L),
            profile("v1|8|buds", "LinkBuds Open", 400L),
            profile("v1|2|unnamed", "蓝牙耳机", 300L, HeadphoneKind.WIRED),
        )
        val groups = CalibrationGrouping.group(profiles, currentDeviceKey = "v1|8|buds")
        assertEquals(listOf("v1|8|buds", "v1|8|moondrop", "v1|2|unnamed"), groups.map { it.deviceKey })
        assertTrue(groups[0].isCurrentDevice)
        assertFalse(groups[1].isCurrentDevice)
        // Duplicate deviceKey keeps the newest profile only.
        assertEquals(500L, groups[1].profile.createdAtMs)
        assertEquals("LinkBuds Open", groups[0].profile.label)
    }

    @Test
    fun groupsProfilesWithoutCurrentDeviceByNewestFirst() {
        val profiles = listOf(
            profile("v1|8|a", "A", 100L),
            profile("v1|8|b", "B", 300L),
            profile("v1|8|c", "C", 200L),
        )
        val groups = CalibrationGrouping.group(profiles, currentDeviceKey = null)
        assertEquals(listOf("B", "C", "A"), groups.map { it.profile.label })
        assertTrue(groups.none { it.isCurrentDevice })
    }

    @Test
    fun emptyProfilesProduceEmptyGroups() {
        assertTrue(CalibrationGrouping.group(emptyList(), currentDeviceKey = "v1|8|a").isEmpty())
    }
}
