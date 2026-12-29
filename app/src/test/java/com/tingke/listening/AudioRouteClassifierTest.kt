package com.tingke.listening

import android.media.AudioDeviceInfo
import com.tingke.listening.data.AudioRouteClassifier
import com.tingke.listening.data.HeadphoneKind
import org.junit.Assert.*
import org.junit.Test

class AudioRouteClassifierTest {
    @Test fun classifiesBluetoothWiredUsbAndHearingAidAsHeadphoneCandidates() {
        val cases = listOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP to HeadphoneKind.BLUETOOTH,
            AudioDeviceInfo.TYPE_BLE_HEADSET to HeadphoneKind.BLUETOOTH,
            AudioDeviceInfo.TYPE_WIRED_HEADSET to HeadphoneKind.WIRED,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES to HeadphoneKind.WIRED,
            AudioDeviceInfo.TYPE_USB_HEADSET to HeadphoneKind.USB,
            AudioDeviceInfo.TYPE_HEARING_AID to HeadphoneKind.HEARING_AID,
        )
        cases.forEach { (type, kind) ->
            val result = AudioRouteClassifier.classify(listOf(type))
            assertEquals(listOf(kind), result.headphoneKinds)
            assertFalse(result.hasCompetingExternalOutput)
            assertEquals(type, result.uniqueHeadphoneType)
        }
    }

    @Test fun competingExternalOutputsMakeRouteAmbiguous() {
        val competing = listOf(
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_DOCK,
        )
        competing.forEach { type ->
            val result = AudioRouteClassifier.classify(listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, type))
            assertTrue(result.hasCompetingExternalOutput)
            assertNull(result.uniqueHeadphoneType)
        }
    }

    @Test fun multipleHeadphoneDevicesAreAmbiguousEvenWhenTypesMatch() {
        val result = AudioRouteClassifier.classify(
            listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP),
        )
        assertEquals(2, result.headphoneKinds.size)
        assertNull(result.uniqueHeadphoneType)
    }

    @Test fun classificationDoesNotDependOnEnumerationOrder() {
        val first = AudioRouteClassifier.classify(
            listOf(AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP),
        )
        val second = AudioRouteClassifier.classify(
            listOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_HDMI),
        )
        assertEquals(first, second)
    }
}
