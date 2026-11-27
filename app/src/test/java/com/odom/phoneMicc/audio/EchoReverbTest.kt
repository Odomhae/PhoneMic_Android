package com.odom.phoneMicc.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

class EchoReverbTest {

    @Test
    fun echo_mixZero_isBypass() {
        val e = Echo(48000, delayMs = 10, feedback = 0.5f)
        assertEquals(0.3f, e.process(0.3f, 0f), 0f)
    }

    @Test
    fun echo_impulse_repeatsAfterDelay() {
        val sr = 1000
        val e = Echo(sr, delayMs = 10, feedback = 0.5f) // 10 samples
        val out = FloatArray(40) { i -> e.process(if (i == 0) 1f else 0f, 1f) }
        assertEquals(1f, out[0], 1e-6f)
        assertEquals(1f, out[10], 1e-6f)
        assertEquals(0.5f, out[20], 1e-6f)
        assertEquals(0.25f, out[30], 1e-6f)
        assertEquals(0f, out[5], 1e-6f)
    }

    @Test
    fun reverb_mixZero_isBypass() {
        val r = Reverb(48000)
        assertEquals(0.7f, r.process(0.7f, 0f), 0f)
    }

    @Test
    fun reverb_impulse_hasTail_andDecays() {
        val r = Reverb(48000)
        val n = 48000 * 3
        var earlyEnergy = 0.0
        var lateEnergy = 0.0
        for (i in 0 until n) {
            val y = r.process(if (i == 0) 1f else 0f, 1f).toDouble()
            assertTrue("unstable at $i", abs(y) < 2.0)
            if (i in 2000 until 12000) earlyEnergy += y.pow(2)
            if (i in n - 10000 until n) lateEnergy += y.pow(2)
        }
        assertTrue(earlyEnergy > 0.0)
        assertTrue(lateEnergy < earlyEnergy)
    }

    @Test
    fun semitoneRatio_matchesEqualTemperament() {
        assertEquals(2f, PitchShifter.ratio(12f), 1e-5f)
        assertEquals(0.5f, PitchShifter.ratio(-12f), 1e-5f)
        assertEquals(1f, PitchShifter.ratio(0f), 0f)
    }
}
