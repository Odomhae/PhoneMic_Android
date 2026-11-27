package com.odom.phoneMicc.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class NewEffectsTest {

    private val sr = 48000

    /** 사인파를 [fx]에 통과시켜 정상 상태 이득(dB) 측정 */
    private fun gainDb(freq: Double, amp: Float = 0.1f, fx: (Float) -> Float): Double {
        val n = sr / 2
        var inSq = 0.0
        var outSq = 0.0
        for (i in 0 until n) {
            val x = (amp * sin(2 * PI * freq * i / sr)).toFloat()
            val y = fx(x)
            if (i > n / 2) {
                inSq += x * x; outSq += y * y
            }
        }
        return 20 * log10(sqrt(outSq / inSq))
    }

    @Test
    fun eq_flat_isTransparent() {
        val eq = Equalizer3Band(sr)
        assertEquals(0.0, gainDb(1000.0) { eq.process(it, 0f, 0f, 0f) }, 0.1)
    }

    @Test
    fun eq_lowShelfBoost_affectsBassNotTreble() {
        val eqA = Equalizer3Band(sr)
        val eqB = Equalizer3Band(sr)
        assertTrue(gainDb(80.0) { eqA.process(it, 12f, 0f, 0f) } > 9.0)
        assertEquals(0.0, gainDb(8000.0) { eqB.process(it, 12f, 0f, 0f) }, 1.0)
    }

    @Test
    fun eq_midCut_and_highBoost() {
        val eqA = Equalizer3Band(sr)
        val eqB = Equalizer3Band(sr)
        assertTrue(gainDb(1000.0) { eqA.process(it, 0f, -12f, 0f) } < -10.0)
        assertTrue(gainDb(12000.0) { eqB.process(it, 0f, 0f, 12f) } > 9.0)
    }

    @Test
    fun compressor_amountZero_isBypass() {
        val c = Compressor(sr)
        assertEquals(0.3f, c.process(0.3f, 0f), 0f)
    }

    @Test
    fun compressor_reducesDynamicRange() {
        val cLoud = Compressor(sr)
        val cQuiet = Compressor(sr)
        val loudGain = gainDb(440.0, amp = 0.5f) { cLoud.process(it, 0.8f) }
        val quietGain = gainDb(440.0, amp = 0.05f) { cQuiet.process(it, 0.8f) }
        assertTrue("loud gets less gain than quiet: $loudGain vs $quietGain", loudGain < quietGain - 6)
    }

    @Test
    fun chorus_mixZero_isBypass_andNoLatencyWhenOn() {
        val c = Chorus(sr)
        assertEquals(0.4f, c.process(0.4f, 0f), 0f)
        val c2 = Chorus(sr)
        val first = c2.process(1f, 1f)
        assertTrue("dry path must be immediate: $first", first > 0.5f)
        var tail = 0f
        repeat(sr / 20) { tail += abs(c2.process(0f, 1f)) }
        assertTrue("wet path must appear later", tail > 0.1f)
    }

    @Test
    fun voice_pitchOffsets_combineAndClamp() {
        assertEquals(0f, VoiceEffect.NONE.effectivePitch(0f), 0f)
        assertEquals(8f, VoiceEffect.HELIUM.effectivePitch(0f), 0f)
        assertEquals(12f, VoiceEffect.HELIUM.effectivePitch(10f), 0f)
        assertEquals(-12f, VoiceEffect.MONSTER.effectivePitch(-8f), 0f)
    }

    @Test
    fun voice_phone_isBandLimited() {
        val low = VoiceChanger(sr)
        val mid = VoiceChanger(sr)
        val high = VoiceChanger(sr)
        val lowDb = gainDb(100.0) { low.process(it, VoiceEffect.PHONE) }
        val midDb = gainDb(1000.0) { mid.process(it, VoiceEffect.PHONE) }
        val highDb = gainDb(9000.0) { high.process(it, VoiceEffect.PHONE) }
        assertTrue("mid passes: $midDb", midDb > -3.0)
        assertTrue("low cut: $lowDb", lowDb < midDb - 9)
        assertTrue("high cut: $highDb", highDb < midDb - 9)
    }

    @Test
    fun voice_robot_modulates_none_bypasses() {
        val v = VoiceChanger(sr)
        assertEquals(0.5f, v.process(0.5f, VoiceEffect.NONE), 0f)
        assertEquals(0.5f, v.process(0.5f, VoiceEffect.HELIUM), 0f) // 피치 변조는 피치 단계에서 처리
        val outs = FloatArray(sr / 10) { v.process(0.5f, VoiceEffect.ROBOT) }
        assertTrue(outs.any { it < 0f } && outs.any { it > 0.3f })
    }
}
