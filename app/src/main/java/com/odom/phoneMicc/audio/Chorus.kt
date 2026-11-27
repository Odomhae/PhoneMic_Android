package com.odom.phoneMicc.audio

import kotlin.math.PI
import kotlin.math.sin

/**
 * 코러스: LFO로 흔들리는 짧은 딜레이(15~30ms)를 원음에 섞어 목소리를 두껍게 한다.
 * 원음은 즉시 통과하므로 추가 지연 없음. 오디오 스레드 전용.
 */
class Chorus(private val sampleRate: Int) {
    private val buf = FloatArray(sampleRate * 40 / 1000)
    private var w = 0
    private var phase = 0f
    private val phaseInc = (2 * PI * LFO_HZ / sampleRate).toFloat()

    fun process(x: Float, mix: Float): Float {
        if (mix <= 0f) return x
        buf[w] = x
        val delayMs = BASE_MS + DEPTH_MS * sin(phase)
        phase += phaseInc
        if (phase > 2 * PI) phase -= (2 * PI).toFloat()

        val wet = readFractional(delayMs * sampleRate / 1000f)
        w = (w + 1) % buf.size
        return x * (1f - 0.3f * mix) + wet * 0.7f * mix
    }

    private fun readFractional(delaySamples: Float): Float {
        var pos = w - delaySamples
        if (pos < 0) pos += buf.size
        val i0 = pos.toInt() % buf.size
        val i1 = (i0 + 1) % buf.size
        val frac = pos - pos.toInt()
        return buf[i0] * (1 - frac) + buf[i1] * frac
    }

    private companion object {
        const val LFO_HZ = 0.8
        const val BASE_MS = 22f
        const val DEPTH_MS = 7f
    }
}
