package com.odom.phoneMicc.audio

import kotlin.math.abs
import kotlin.math.exp

/**
 * 노이즈 게이트: 노래하지 않을 때(입력이 문턱값 미만) 출력을 줄여
 * 증폭된 배경 잡음과 하울링 고리를 끊는다. 지연 없음(look-ahead 없음). 오디오 스레드 전용.
 */
class NoiseGate(
    sampleRate: Int,
    thresholdDb: Float = -55f,  // 작게/멀리서 부른 목소리(-50dBFS 안팎)도 통과
    attackMs: Float = 2f,
    holdMs: Float = 200f,       // 말끝·숨 고르기에서 잘리지 않게
    releaseMs: Float = 250f,
) {
    private val threshold = dbToLinear(thresholdDb)
    private val envCoef = coef(sampleRate, 5f)
    private val attackCoef = coef(sampleRate, attackMs)
    private val releaseCoef = coef(sampleRate, releaseMs)
    private val holdSamples = (sampleRate * holdMs / 1000f).toInt()

    private var env = 0f
    private var gateGain = 0f
    private var holdLeft = 0

    /** 테스트용: 게이트를 즉시 연 상태로 */
    internal fun open() {
        gateGain = 1f
        holdLeft = holdSamples
        env = threshold * 2
    }

    fun process(x: Float): Float {
        val a = abs(x)
        env = if (a > env) a else env * envCoef + a * (1 - envCoef)
        val target = if (env >= threshold) {
            holdLeft = holdSamples
            1f
        } else if (holdLeft > 0) {
            holdLeft--
            1f
        } else {
            0f
        }
        val c = if (target > gateGain) attackCoef else releaseCoef
        gateGain = target + (gateGain - target) * c
        return x * gateGain
    }

    private companion object {
        fun dbToLinear(db: Float): Float = Math.pow(10.0, db / 20.0).toFloat()
        fun coef(sampleRate: Int, ms: Float): Float = exp(-1f / (sampleRate * ms / 1000f))
    }
}
