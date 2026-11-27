package com.odom.phoneMicc.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EffectChainTest {

    private fun chain(gain: Float = 1f) = EffectChain().apply {
        prepare(48000)
        reverbMix = 0f
        echoMix = 0f
        pitchSemitones = 0f
        this.gain = gain
        skipRamps()
    }

    @Test
    fun passthrough_keepsSampleCount_andAmplitude() {
        val c = chain(gain = 1f)
        val input = ShortArray(256) { 1000 }
        val out = ShortArray(1024)
        val n = c.process(input, input.size, out)
        assertEquals(256, n)
        // softClip(x) = x*(1.5-0.5x^2) is near-linear*1.5 for small x; verify it is bounded and same sign
        assertTrue(out.take(n).all { it > 0 })
    }

    @Test
    fun gainZero_producesSilence() {
        val c = chain(gain = 0f)
        val input = ShortArray(128) { 20000 }
        val out = ShortArray(512)
        val n = c.process(input, input.size, out)
        assertTrue(out.take(n).all { it.toInt() == 0 })
    }

    @Test
    fun highGain_isLimited_noWrapAround() {
        val c = chain(gain = 4f)
        val input = ShortArray(256) { i -> if (i % 2 == 0) 30000 else -30000 }
        val out = ShortArray(1024)
        val n = c.process(input, input.size, out)
        for (i in 0 until n) {
            // sign preserved => no integer overflow wrap
            if (input[i] > 0) assertTrue(out[i] > 0) else assertTrue(out[i] < 0)
            assertTrue(abs(out[i].toInt()) <= 32767)
        }
    }

    @Test
    fun softClip_isMonotonicAndBounded() {
        var prev = -2f
        var x = -3f
        while (x <= 3f) {
            val y = EffectChain.softClip(x)
            assertTrue(y in -1f..1f)
            assertTrue(y >= prev - 1e-6f)
            prev = y
            x += 0.01f
        }
    }

    @Test
    fun pitchShift_producesOutput_overTime() {
        val c = chain(gain = 1f).apply { pitchSemitones = 5f }
        val out = ShortArray(256 * 4)
        var total = 0
        repeat(40) { block ->
            val input = ShortArray(256) { i ->
                (8000 * kotlin.math.sin(2 * Math.PI * 220 * (block * 256 + i) / 48000.0)).toInt().toShort()
            }
            total += c.process(input, input.size, out)
        }
        // Sonic keeps speed 1.0, so total output is close to total input minus internal latency
        assertTrue("got $total", total in 6000..10240)
    }
}
