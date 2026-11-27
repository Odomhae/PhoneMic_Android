package com.odom.phoneMicc.audio

import kotlin.math.pow

/** Sonic 래퍼. 속도는 1.0 유지, 피치만 변경. 오디오 스레드 전용. */
class PitchShifter(sampleRate: Int) {
    private val sonic = Sonic(sampleRate, 1)
    private var current = 0f

    fun setSemitones(st: Float) {
        if (st == current) return
        current = st
        sonic.pitch = ratio(st)
    }

    fun process(input: ShortArray, n: Int, out: ShortArray): Int {
        sonic.writeShortToStream(input, n)
        return sonic.readShortFromStream(out, out.size)
    }

    companion object {
        /** 반음 → 주파수 배율 (평균율) */
        fun ratio(semitones: Float): Float = 2f.pow(semitones / 12f)
    }
}
