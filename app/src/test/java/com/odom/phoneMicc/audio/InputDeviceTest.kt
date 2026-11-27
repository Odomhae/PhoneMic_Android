package com.odom.phoneMicc.audio

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class InputDeviceTest {

    @Test
    fun wiredHeadsetConnected_stillPicksBuiltInMic() {
        val types = listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_BUILTIN_MIC)
        assertEquals(1, builtInMicIndex(types))
    }

    @Test
    fun bluetoothHeadsetConnected_stillPicksBuiltInMic() {
        val types = listOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BUILTIN_MIC, AudioDeviceInfo.TYPE_USB_HEADSET)
        assertEquals(1, builtInMicIndex(types))
    }

    @Test
    fun noBuiltInMic_returnsMinusOne() {
        assertEquals(-1, builtInMicIndex(listOf(AudioDeviceInfo.TYPE_USB_HEADSET)))
    }
}
