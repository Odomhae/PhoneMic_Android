package com.odom.phoneMicc.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 2차 IIR 필터 (RBJ Audio EQ Cookbook, Transposed Direct Form II). 오디오 스레드 전용.
 * 계수는 설정 메서드로 바꾸고, 필터 상태(z1, z2)는 유지해 파라미터 변경 시 끊김을 줄인다.
 */
class Biquad(private val sampleRate: Int) {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var z1 = 0f
    private var z2 = 0f

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun setPeaking(freq: Float, gainDb: Float, q: Float) {
        val a = 10f.pow(gainDb / 40f)
        val (c, alpha) = cosAlpha(freq, q)
        set(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
    }

    fun setLowShelf(freq: Float, gainDb: Float) {
        val a = 10f.pow(gainDb / 40f)
        val (c, alpha) = cosAlpha(freq, SHELF_Q)
        val k = 2 * sqrt(a) * alpha
        set(
            a * ((a + 1) - (a - 1) * c + k), 2 * a * ((a - 1) - (a + 1) * c), a * ((a + 1) - (a - 1) * c - k),
            (a + 1) + (a - 1) * c + k, -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - k,
        )
    }

    fun setHighShelf(freq: Float, gainDb: Float) {
        val a = 10f.pow(gainDb / 40f)
        val (c, alpha) = cosAlpha(freq, SHELF_Q)
        val k = 2 * sqrt(a) * alpha
        set(
            a * ((a + 1) + (a - 1) * c + k), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - k),
            (a + 1) - (a - 1) * c + k, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - k,
        )
    }

    fun setLowPass(freq: Float, q: Float = BUTTERWORTH_Q) {
        val (c, alpha) = cosAlpha(freq, q)
        set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    fun setHighPass(freq: Float, q: Float = BUTTERWORTH_Q) {
        val (c, alpha) = cosAlpha(freq, q)
        set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    private fun cosAlpha(freq: Float, q: Float): Pair<Float, Float> {
        val w0 = 2 * PI.toFloat() * freq.coerceAtMost(sampleRate * 0.45f) / sampleRate
        return cos(w0) to sin(w0) / (2 * q)
    }

    private fun set(nb0: Float, nb1: Float, nb2: Float, a0: Float, na1: Float, na2: Float) {
        b0 = nb0 / a0; b1 = nb1 / a0; b2 = nb2 / a0
        a1 = na1 / a0; a2 = na2 / a0
    }

    private companion object {
        const val SHELF_Q = 0.7071f
        const val BUTTERWORTH_Q = 0.7071f
    }
}
