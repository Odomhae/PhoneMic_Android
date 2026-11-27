package com.odom.phoneMicc.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** 목소리 변조 프리셋. 헬륨/저음괴물은 피치 단계에서, 로봇/전화기는 [VoiceChanger]에서 처리 */
enum class VoiceEffect(val label: String, private val pitchOffset: Float) {
    NONE("없음", 0f),
    HELIUM("헬륨", 8f),
    MONSTER("저음괴물", -8f),
    ROBOT("로봇", 0f),
    PHONE("전화기", 0f);

    /** 사용자 톤 + 변조 오프셋, ±12 반음으로 제한 */
    fun effectivePitch(userSemitones: Float): Float =
        (userSemitones + pitchOffset).coerceIn(-12f, 12f)
}

/** 로봇(링 모듈레이터)·전화기(대역 제한 + 약한 왜곡). 추가 지연 없음. 오디오 스레드 전용. */
class VoiceChanger(sampleRate: Int) {
    private val robotInc = (2 * PI * ROBOT_HZ / sampleRate).toFloat()
    private var robotPhase = 0f
    private val phoneHp = Biquad(sampleRate).apply { setHighPass(PHONE_LOW_HZ) }
    private val phoneHp2 = Biquad(sampleRate).apply { setHighPass(PHONE_LOW_HZ) }
    private val phoneLp = Biquad(sampleRate).apply { setLowPass(PHONE_HIGH_HZ) }
    private val phoneLp2 = Biquad(sampleRate).apply { setLowPass(PHONE_HIGH_HZ) }

    fun process(x: Float, effect: VoiceEffect): Float = when (effect) {
        VoiceEffect.ROBOT -> robot(x)
        VoiceEffect.PHONE -> phone(x)
        else -> x
    }

    private fun robot(x: Float): Float {
        robotPhase += robotInc
        if (robotPhase > 2 * PI) robotPhase -= (2 * PI).toFloat()
        // 링 모듈레이션 + 원음 약간 → 금속성 로봇 톤 (명료도 유지)
        return x * (0.25f + 0.75f * sin(robotPhase)) * 1.3f
    }

    private fun phone(x: Float): Float {
        val band = phoneLp2.process(phoneLp.process(phoneHp2.process(phoneHp.process(x))))
        val driven = band * 1.6f
        return driven / (1f + abs(driven)) * 1.4f  // 약한 포화로 '수화기' 질감
    }

    private companion object {
        const val ROBOT_HZ = 55.0
        const val PHONE_LOW_HZ = 400f
        const val PHONE_HIGH_HZ = 3000f
    }
}
