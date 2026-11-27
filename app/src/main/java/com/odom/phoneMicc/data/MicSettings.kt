package com.odom.phoneMicc.data

import com.odom.phoneMicc.audio.VoiceEffect

const val GAIN_MAX = 4f
const val SPEAKER_GAIN_MAX = 2f
const val PITCH_RANGE = 12f
const val EQ_RANGE_DB = 12f

data class MicSettings(
    val gain: Float = 1.5f,
    val pitch: Float = 0f,
    val echo: Float = 0f,
    val reverb: Float = 0.25f,
    /** true면 폰 스피커에서도 게인 상한(200%) 해제 */
    val speakerLimitOff: Boolean = false,
    val eqLow: Float = 0f,
    val eqMid: Float = 0f,
    val eqHigh: Float = 0f,
    /** 기본 30%: 손에 든 폰의 거리 변화로 생기는 크기 차이 완화 */
    val compressor: Float = 0.3f,
    val chorus: Float = 0f,
    val voice: VoiceEffect = VoiceEffect.NONE,
) {
    /** 저장소/외부 입력값을 허용 범위로 정규화한 새 객체 */
    fun sanitized(): MicSettings = copy(
        gain = gain.coerceIn(0f, GAIN_MAX),
        pitch = pitch.coerceIn(-PITCH_RANGE, PITCH_RANGE),
        echo = echo.coerceIn(0f, 1f),
        reverb = reverb.coerceIn(0f, 1f),
        eqLow = eqLow.coerceIn(-EQ_RANGE_DB, EQ_RANGE_DB),
        eqMid = eqMid.coerceIn(-EQ_RANGE_DB, EQ_RANGE_DB),
        eqHigh = eqHigh.coerceIn(-EQ_RANGE_DB, EQ_RANGE_DB),
        compressor = compressor.coerceIn(0f, 1f),
        chorus = chorus.coerceIn(0f, 1f),
    )
}

enum class Preset(val label: String, val gain: Float, val pitch: Float, val echo: Float, val reverb: Float) {
    BASIC("기본", 1.5f, 0f, 0f, 0f),
    KARAOKE("노래방", 1.8f, 0f, 0.15f, 0.30f),
    CONCERT_HALL("콘서트홀", 1.6f, 0f, 0.05f, 0.60f);

    fun applyTo(s: MicSettings): MicSettings =
        s.copy(gain = gain, pitch = pitch, echo = echo, reverb = reverb)
}

enum class OutputRoute { SPEAKER, WIRED, BLUETOOTH }

fun maxGainFor(route: OutputRoute, speakerLimitOff: Boolean): Float =
    if (route == OutputRoute.SPEAKER && !speakerLimitOff) SPEAKER_GAIN_MAX else GAIN_MAX
