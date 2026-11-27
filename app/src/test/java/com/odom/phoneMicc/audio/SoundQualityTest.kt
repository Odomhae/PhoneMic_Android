package com.odom.phoneMicc.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 음질 회귀 테스트: 리버브 과증폭 · 클리퍼 상시 왜곡 · 게이트 과차단 · 버퍼 과소 */
class SoundQualityTest {

    private val sr = 48000

    @Test
    fun reverb_wetGain_isNormalized_atLowFrequency() {
        val r = Reverb(sr)
        var last = 0f
        repeat(sr * 2) { last = r.process(0.5f, 1f) }
        // dry 0.5배 + wet(≈1배) → 0.75 근처. 정규화 전에는 wet이 ~6.25배라 3 이상
        assertTrue("reverb DC output too hot: $last", abs(last) < 0.5f * 1.5f * 1.1f)
    }

    @Test
    fun softClip_isTransparent_belowKnee() {
        for (x in listOf(0f, 0.1f, -0.3f, 0.5f, -0.79f)) {
            assertEquals(x, EffectChain.softClip(x), 1e-6f)
        }
    }

    @Test
    fun softClip_isContinuous_atKnee_andNeverExceedsOne() {
        val below = EffectChain.softClip(0.8f - 1e-4f)
        val above = EffectChain.softClip(0.8f + 1e-4f)
        assertEquals(below, above, 1e-3f)
        assertTrue(EffectChain.softClip(100f) <= 1f)
        assertTrue(EffectChain.softClip(-100f) >= -1f)
    }

    @Test
    fun noiseGate_quietVoice_at50dBFS_passes() {
        val g = NoiseGate(sr)
        var last = 0f
        repeat(sr / 10) { last = g.process(0.00316f) } // -50 dBFS (멀리서/작게 부른 목소리)
        assertEquals(0.00316f, last, 0.0003f)
    }

    @Test
    fun audioBuffers_haveHeadroom_overMinimum() {
        assertEquals(4000, recordBufferBytes(1000))
        assertEquals(2000, trackBufferBytes(1000))
    }
}
