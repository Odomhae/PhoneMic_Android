package com.odom.phoneMicc.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.odom.phoneMicc.audio.VoiceEffect
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.micDataStore: DataStore<Preferences> by preferencesDataStore(name = "mic_settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.micDataStore

    suspend fun load(): MicSettings = store.data
        .catch { e ->
            if (e is IOException) {
                Log.w(TAG, "설정 읽기 실패, 기본값 사용", e)
                emit(emptyPreferences())
            } else {
                throw e
            }
        }
        .map { p ->
            val d = MicSettings()
            MicSettings(
                gain = p[GAIN] ?: d.gain,
                pitch = p[PITCH] ?: d.pitch,
                echo = p[ECHO] ?: d.echo,
                reverb = p[REVERB] ?: d.reverb,
                speakerLimitOff = p[SPEAKER_LIMIT_OFF] ?: d.speakerLimitOff,
                eqLow = p[EQ_LOW] ?: d.eqLow,
                eqMid = p[EQ_MID] ?: d.eqMid,
                eqHigh = p[EQ_HIGH] ?: d.eqHigh,
                compressor = p[COMPRESSOR] ?: d.compressor,
                chorus = p[CHORUS] ?: d.chorus,
                voice = p[VOICE]?.let { name -> VoiceEffect.entries.firstOrNull { it.name == name } } ?: d.voice,
            ).sanitized()
        }
        .first()

    /** 분할 화면 안내를 이미 봤는지 (읽기 실패 시 봤다고 간주해 반복 노출 방지) */
    suspend fun isGuideShown(): Boolean =
        runCatching { store.data.first()[GUIDE_SHOWN] ?: false }.getOrDefault(true)

    suspend fun markGuideShown() {
        try {
            store.edit { it[GUIDE_SHOWN] = true }
        } catch (e: IOException) {
            Log.w(TAG, "안내 표시 기록 실패", e)
        }
    }

    suspend fun save(s: MicSettings) {
        try {
            store.edit { p ->
                p[GAIN] = s.gain
                p[PITCH] = s.pitch
                p[ECHO] = s.echo
                p[REVERB] = s.reverb
                p[SPEAKER_LIMIT_OFF] = s.speakerLimitOff
                p[EQ_LOW] = s.eqLow
                p[EQ_MID] = s.eqMid
                p[EQ_HIGH] = s.eqHigh
                p[COMPRESSOR] = s.compressor
                p[CHORUS] = s.chorus
                p[VOICE] = s.voice.name
            }
        } catch (e: IOException) {
            Log.w(TAG, "설정 저장 실패", e)
        }
    }

    private companion object {
        const val TAG = "SettingsRepository"
        val GAIN = floatPreferencesKey("gain")
        val PITCH = floatPreferencesKey("pitch")
        val ECHO = floatPreferencesKey("echo")
        val REVERB = floatPreferencesKey("reverb")
        val SPEAKER_LIMIT_OFF = booleanPreferencesKey("speaker_limit_off")
        val EQ_LOW = floatPreferencesKey("eq_low")
        val EQ_MID = floatPreferencesKey("eq_mid")
        val EQ_HIGH = floatPreferencesKey("eq_high")
        val COMPRESSOR = floatPreferencesKey("compressor")
        val CHORUS = floatPreferencesKey("chorus")
        val VOICE = stringPreferencesKey("voice")
        val GUIDE_SHOWN = booleanPreferencesKey("split_guide_shown")
    }
}
