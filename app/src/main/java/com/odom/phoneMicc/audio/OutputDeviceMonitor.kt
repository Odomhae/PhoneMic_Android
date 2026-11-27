package com.odom.phoneMicc.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.odom.phoneMicc.data.OutputRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val WIRED_TYPES = setOf(
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
)

private val BLUETOOTH_TYPES = setOf(
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_HEARING_AID,
    26, // TYPE_BLE_HEADSET (API 31)
    27, // TYPE_BLE_SPEAKER (API 31)
)

/** 연결된 출력 장치 타입 목록 → 미디어가 실제로 나갈 경로 추정 (유선 > 블루투스 > 스피커) */
fun classifyRoute(outputTypes: List<Int>): OutputRoute = when {
    outputTypes.any { it in WIRED_TYPES } -> OutputRoute.WIRED
    outputTypes.any { it in BLUETOOTH_TYPES } -> OutputRoute.BLUETOOTH
    else -> OutputRoute.SPEAKER
}

/** AudioDeviceCallback으로 출력 장치 연결/해제를 감지해 StateFlow로 노출 */
class OutputDeviceMonitor(context: Context) {
    private val am = context.getSystemService(AudioManager::class.java)
    private val _route = MutableStateFlow(currentRoute())
    val route: StateFlow<OutputRoute> = _route.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            _route.value = currentRoute()
        }

        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            _route.value = currentRoute()
        }
    }

    fun start() = am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))

    fun stop() = am.unregisterAudioDeviceCallback(callback)

    private fun currentRoute(): OutputRoute =
        classifyRoute(am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type })
}
