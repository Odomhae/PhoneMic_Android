package com.odom.phoneMicc.audio

/** 단순 피드백 딜레이 에코. 오디오 스레드 전용 (thread-confined). */
class Echo(sampleRate: Int, delayMs: Int, private val feedback: Float) {
    private val buf = FloatArray((sampleRate * delayMs / 1000).coerceAtLeast(1))
    private var idx = 0

    fun process(x: Float, mix: Float): Float {
        if (mix <= 0f) return x
        val delayed = buf[idx]
        buf[idx] = x + delayed * feedback
        idx = (idx + 1) % buf.size
        return x + delayed * mix
    }
}
