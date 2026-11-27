package com.odom.phoneMicc.audio

/**
 * 3밴드 EQ: 저음(로우 셸프 200Hz) · 중음(피킹 1kHz) · 고음(하이 셸프 5kHz). 각 ±12dB.
 * 값이 바뀔 때만 계수를 다시 계산한다. 오디오 스레드 전용.
 */
class Equalizer3Band(sampleRate: Int) {
    private val low = Biquad(sampleRate)
    private val mid = Biquad(sampleRate)
    private val high = Biquad(sampleRate)
    private var curLow = Float.NaN
    private var curMid = Float.NaN
    private var curHigh = Float.NaN

    fun process(x: Float, lowDb: Float, midDb: Float, highDb: Float): Float {
        if (lowDb == 0f && midDb == 0f && highDb == 0f) return x
        if (lowDb != curLow) { curLow = lowDb; low.setLowShelf(LOW_HZ, lowDb) }
        if (midDb != curMid) { curMid = midDb; mid.setPeaking(MID_HZ, midDb, MID_Q) }
        if (highDb != curHigh) { curHigh = highDb; high.setHighShelf(HIGH_HZ, highDb) }
        return high.process(mid.process(low.process(x)))
    }

    private companion object {
        const val LOW_HZ = 200f
        const val MID_HZ = 1000f
        const val MID_Q = 0.8f
        const val HIGH_HZ = 5000f
    }
}
