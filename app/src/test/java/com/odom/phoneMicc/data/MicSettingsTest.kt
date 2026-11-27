package com.odom.phoneMicc.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Test

class MicSettingsTest {

    @Test
    fun presets_matchSpecTable() {
        val byName = Preset.entries.associateBy { it.label }
        assertEquals(MicSettings(1.5f, 0f, 0f, 0f), byName.getValue("기본").applyTo(MicSettings()))
        assertEquals(MicSettings(1.8f, 0f, 0.15f, 0.30f), byName.getValue("노래방").applyTo(MicSettings()))
        assertEquals(MicSettings(1.6f, 0f, 0.05f, 0.60f), byName.getValue("콘서트홀").applyTo(MicSettings()))
    }

    @Test
    fun preset_keepsSpeakerLimitFlag_andDoesNotMutate() {
        val base = MicSettings(speakerLimitOff = true)
        val next = Preset.KARAOKE.applyTo(base)
        assertEquals(true, next.speakerLimitOff)
        assertNotSame(base, next)
        assertEquals(MicSettings(speakerLimitOff = true), base)
    }

    @Test
    fun sanitized_clampsOutOfRangeValues() {
        val s = MicSettings(gain = 9f, pitch = -40f, echo = 2f, reverb = -1f).sanitized()
        assertEquals(MicSettings(gain = 4f, pitch = -12f, echo = 1f, reverb = 0f), s)
    }

    @Test
    fun sanitized_clampsAdvancedEffects() {
        val s = MicSettings(eqLow = 30f, eqMid = -30f, eqHigh = 5f, compressor = 3f, chorus = -1f).sanitized()
        assertEquals(12f, s.eqLow, 0f)
        assertEquals(-12f, s.eqMid, 0f)
        assertEquals(5f, s.eqHigh, 0f)
        assertEquals(1f, s.compressor, 0f)
        assertEquals(0f, s.chorus, 0f)
    }

    @Test
    fun preset_keepsVoiceAndAdvancedSettings() {
        val base = MicSettings(eqLow = 3f, compressor = 0.5f, voice = com.odom.phoneMicc.audio.VoiceEffect.ROBOT)
        val next = Preset.CONCERT_HALL.applyTo(base)
        assertEquals(base.voice, next.voice)
        assertEquals(3f, next.eqLow, 0f)
        assertEquals(0.5f, next.compressor, 0f)
    }

    @Test
    fun maxGain_cappedOnSpeaker_unlessUnlocked() {
        assertEquals(2f, maxGainFor(OutputRoute.SPEAKER, speakerLimitOff = false), 0f)
        assertEquals(4f, maxGainFor(OutputRoute.SPEAKER, speakerLimitOff = true), 0f)
        assertEquals(4f, maxGainFor(OutputRoute.WIRED, speakerLimitOff = false), 0f)
        assertEquals(4f, maxGainFor(OutputRoute.BLUETOOTH, speakerLimitOff = false), 0f)
    }
}
