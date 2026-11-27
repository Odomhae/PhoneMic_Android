package com.odom.phoneMicc.audio

/** Schroeder 리버브: 병렬 콤 필터 4개 + 직렬 올패스 2개. 오디오 스레드 전용. */
class Reverb(sampleRate: Int) {
    private val scale = sampleRate / 44100f
    private val combs = intArrayOf(1116, 1188, 1277, 1356)
        .map { Comb((it * scale).toInt(), fb = COMB_FB, damp = 0.2f) }
    private val allpasses = intArrayOf(556, 441)
        .map { AllPass((it * scale).toInt(), g = 0.5f) }

    fun process(x: Float, mix: Float): Float {
        if (mix <= 0f) return x
        var wet = 0f
        for (c in combs) wet += c.process(x)
        // 콤 하나의 저역 이득은 1/(1-fb) ≈ 6.25배 → (1-fb)를 곱해 1배로 정규화 (안 하면 금속성 울림·클리핑)
        wet *= 0.25f * (1f - COMB_FB)
        for (a in allpasses) wet = a.process(wet)
        return x * (1f - mix * 0.5f) + wet * mix
    }

    private class Comb(size: Int, val fb: Float, val damp: Float) {
        private val buf = FloatArray(size.coerceAtLeast(1))
        private var i = 0
        private var store = 0f

        fun process(x: Float): Float {
            val y = buf[i]
            store = y * (1 - damp) + store * damp
            buf[i] = x + store * fb
            i = (i + 1) % buf.size
            return y
        }
    }

    private class AllPass(size: Int, val g: Float) {
        private val buf = FloatArray(size.coerceAtLeast(1))
        private var i = 0

        fun process(x: Float): Float {
            val b = buf[i]
            val y = -x + b
            buf[i] = x + b * g
            i = (i + 1) % buf.size
            return y
        }
    }

    private companion object {
        const val COMB_FB = 0.84f
    }
}
