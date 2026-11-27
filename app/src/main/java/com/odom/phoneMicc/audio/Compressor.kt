package com.odom.phoneMicc.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow

/**
 * 피드포워드 컴프레서 (look-ahead 없음 → 추가 지연 없음). 오디오 스레드 전용.
 * 손에 든 폰과 입 사이 거리 변화로 생기는 크기 차이를 고르게 한다.
 * [amount] 하나로 문턱값·비율·메이크업 게인을 함께 조절한다 (0 = 바이패스).
 */
class Compressor(sampleRate: Int) {
    private val attack = exp(-1f / (sampleRate * 0.005f))   // 5 ms
    private val release = exp(-1f / (sampleRate * 0.120f))  // 120 ms
    private var env = 0f

    fun process(x: Float, amount: Float): Float {
        if (amount <= 0f) return x
        val a = abs(x)
        env = if (a > env) attack * env + (1 - attack) * a else release * env + (1 - release) * a

        val thresholdDb = -6f - 24f * amount     // -6 ~ -30 dBFS
        val ratio = 1f + 5f * amount             // 1:1 ~ 6:1
        val slope = 1f - 1f / ratio
        val levelDb = 20f * log10(env.coerceAtLeast(1e-6f))
        val reductionDb = if (levelDb > thresholdDb) (levelDb - thresholdDb) * slope else 0f
        val makeupDb = -thresholdDb * slope * 0.5f
        return x * 10f.pow((makeupDb - reductionDb) / 20f)
    }
}
