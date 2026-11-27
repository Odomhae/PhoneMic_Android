package com.odom.phoneMicc.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SafetyTest {

    private val sr = 48000

    @Test
    fun noiseGate_quietNoise_isAttenuated() {
        val g = NoiseGate(sr)
        var last = 1f
        repeat(sr / 2) { i -> last = g.process(if (i % 2 == 0) 0.001f else -0.001f) } // -60 dBFS
        assertTrue("quiet noise should be gated, got $last", abs(last) < 0.0002f)
    }

    @Test
    fun noiseGate_voice_passesAfterAttack() {
        val g = NoiseGate(sr)
        var last = 0f
        repeat(sr / 50) { last = g.process(0.1f) } // 20 ms of -20 dBFS
        assertEquals(0.1f, last, 0.005f)
    }

    @Test
    fun noiseGate_holdsBriefly_thenCloses() {
        val g = NoiseGate(sr)
        repeat(sr / 10) { g.process(0.1f) }
        // 직후 50ms 동안 조용해져도 단어 끝이 잘리지 않아야 함 (hold)
        var afterShortPause = 0f
        repeat(sr / 20) { afterShortPause = g.process(0.0005f) }
        assertTrue(afterShortPause > 0.0004f)
        var afterLongPause = 1f
        repeat(sr) { afterLongPause = g.process(0.0005f) }
        assertTrue(afterLongPause < 0.0001f)
    }

    @Test
    fun effectChain_fadesIn_over300ms() {
        val c = EffectChain().apply {
            reverbMix = 0f; echoMix = 0f; gain = 1f
            prepare(sr)
        }
        val input = ShortArray(sr / 2) { 8000 }
        val out = ShortArray(sr / 2)
        c.process(input, input.size, out)
        val first = abs(out[0].toInt())
        val at150ms = abs(out[sr * 150 / 1000].toInt())
        val at400ms = abs(out[sr * 400 / 1000].toInt())
        assertTrue("start must be near silent: $first", first < 200)
        assertTrue("mid-fade must be between: $at150ms vs $at400ms", at150ms in (first + 1) until at400ms)
    }
}
