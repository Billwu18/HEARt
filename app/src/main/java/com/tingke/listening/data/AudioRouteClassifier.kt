package com.tingke.listening.data

import android.media.AudioDeviceInfo

/** Conservative classification of Android's currently available output devices. */
data class AudioRouteSnapshot(
    val headphoneKinds: List<HeadphoneKind>,
    val hasCompetingExternalOutput: Boolean,
    /** Non-null only when exactly one headphone candidate and no competing route exist. */
    val uniqueHeadphoneType: Int?,
)

object AudioRouteClassifier {
    fun classify(outputDeviceTypes: Iterable<Int>): AudioRouteSnapshot {
        val kinds = mutableListOf<HeadphoneKind>()
        var competing = false
        var onlyHeadphoneType: Int? = null
        var headphoneCount = 0

        outputDeviceTypes.forEach { type ->
            val kind = when (type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET -> HeadphoneKind.BLUETOOTH
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> HeadphoneKind.WIRED
                AudioDeviceInfo.TYPE_USB_HEADSET -> HeadphoneKind.USB
                AudioDeviceInfo.TYPE_HEARING_AID -> HeadphoneKind.HEARING_AID
                else -> null
            }
            if (kind != null) {
                kinds += kind
                headphoneCount += 1
                if (headphoneCount == 1) onlyHeadphoneType = type
            } else if (isCompetingOutput(type)) {
                competing = true
            }
        }

        val uniqueType = onlyHeadphoneType.takeIf { headphoneCount == 1 && !competing }
        return AudioRouteSnapshot(
            headphoneKinds = kinds.sortedBy { it.ordinal },
            hasCompetingExternalOutput = competing,
            uniqueHeadphoneType = uniqueType,
        )
    }

    private fun isCompetingOutput(type: Int): Boolean = when (type) {
        AudioDeviceInfo.TYPE_HDMI,
        AudioDeviceInfo.TYPE_HDMI_ARC,
        AudioDeviceInfo.TYPE_HDMI_EARC,
        AudioDeviceInfo.TYPE_LINE_ANALOG,
        AudioDeviceInfo.TYPE_LINE_DIGITAL,
        AudioDeviceInfo.TYPE_AUX_LINE,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_ACCESSORY,
        AudioDeviceInfo.TYPE_DOCK,
        AudioDeviceInfo.TYPE_DOCK_ANALOG -> true
        else -> false
    }
}
