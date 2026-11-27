package com.odom.phoneMicc.audio

import android.media.AudioDeviceInfo
import com.odom.phoneMicc.data.OutputRoute
import org.junit.Assert.assertEquals
import org.junit.Test

class OutputRouteTest {

    @Test
    fun builtInOnly_isSpeaker() {
        val types = listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
        assertEquals(OutputRoute.SPEAKER, classifyRoute(types))
    }

    @Test
    fun wiredHeadset_isWired_evenWithBluetooth() {
        val types = listOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        )
        assertEquals(OutputRoute.WIRED, classifyRoute(types))
    }

    @Test
    fun usbHeadset_isWired() {
        assertEquals(OutputRoute.WIRED, classifyRoute(listOf(AudioDeviceInfo.TYPE_USB_HEADSET)))
    }

    @Test
    fun a2dp_isBluetooth() {
        val types = listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        assertEquals(OutputRoute.BLUETOOTH, classifyRoute(types))
    }

    @Test
    fun empty_isSpeaker() {
        assertEquals(OutputRoute.SPEAKER, classifyRoute(emptyList()))
    }
}
