package com.tingke.listening.ui

import com.tingke.listening.data.VolumeCalibrationProfile

/**
 * Pure grouping for the saved-calibration list on the volume calibration page.
 * One entry per calibrated deviceKey (latest wins if imported data ever carries duplicates);
 * the currently connected headphone is listed first, then the most recently saved profiles.
 */
internal data class CalibrationDeviceEntry(
    val deviceKey: String,
    val profile: VolumeCalibrationProfile,
    val isCurrentDevice: Boolean,
)

internal object CalibrationGrouping {
    fun group(
        profiles: List<VolumeCalibrationProfile>,
        currentDeviceKey: String?,
    ): List<CalibrationDeviceEntry> {
        val latestByKey = LinkedHashMap<String, VolumeCalibrationProfile>()
        for (profile in profiles) {
            val existing = latestByKey[profile.deviceKey]
            if (existing == null || profile.createdAtMs > existing.createdAtMs) {
                latestByKey[profile.deviceKey] = profile
            }
        }
        return latestByKey.values
            .sortedWith(
                compareByDescending<VolumeCalibrationProfile> { it.deviceKey == currentDeviceKey }
                    .thenByDescending { it.createdAtMs }
                    .thenBy { it.deviceKey }
            )
            .map { profile ->
                CalibrationDeviceEntry(
                    deviceKey = profile.deviceKey,
                    profile = profile,
                    isCurrentDevice = profile.deviceKey == currentDeviceKey,
                )
            }
    }
}
