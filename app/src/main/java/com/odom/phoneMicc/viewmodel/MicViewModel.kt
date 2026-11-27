package com.odom.phoneMicc.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.odom.phoneMicc.audio.OutputDeviceMonitor
import com.odom.phoneMicc.audio.VoiceEffect
import com.odom.phoneMicc.data.MicSettings
import com.odom.phoneMicc.data.OutputRoute
import com.odom.phoneMicc.data.Preset
import com.odom.phoneMicc.data.SettingsRepository
import com.odom.phoneMicc.data.maxGainFor
import com.odom.phoneMicc.service.MicService
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
class MicViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = SettingsRepository(app)
    private val deviceMonitor = OutputDeviceMonitor(app).also { it.start() }
    private var service: MicService? = null

    private val _settings = MutableStateFlow(MicSettings())
    val settings: StateFlow<MicSettings> = _settings.asStateFlow()

    val isOn: StateFlow<Boolean> = MicService.running
    val isMuted: StateFlow<Boolean> = MicService.muted

    /** 오터치 방지 잠금 모드 (화면 회전 등에도 유지되도록 ViewModel에 보관) */
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private val _showGuide = MutableStateFlow(false)
    val showGuide: StateFlow<Boolean> = _showGuide.asStateFlow()
    val error: StateFlow<String?> = MicService.errors
    val route: StateFlow<OutputRoute> = deviceMonitor.route

    val maxGain: StateFlow<Float> = combine(route, _settings) { r, s -> maxGainFor(r, s.speakerLimitOff) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, maxGainFor(route.value, false))

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = (binder as? MicService.LocalBinder)?.service
            applyToEngine(_settings.value)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
        }
    }

    init {
        app.bindService(MicService.startIntent(app), connection, Context.BIND_AUTO_CREATE)
        viewModelScope.launch {
            if (!repo.isGuideShown()) _showGuide.value = true
        }
        viewModelScope.launch {
            update(repo.load())
            // 로드 이후의 변경만 300ms 디바운스로 저장
            _settings.drop(1).debounce(SAVE_DEBOUNCE_MS).collect { repo.save(it) }
        }
        viewModelScope.launch {
            // 스피커로 전환되면 게인을 상한 이내로 즉시 낮춘다 (하울링 방지)
            route.collect { update(_settings.value) }
        }
        viewModelScope.launch {
            // 마이크가 꺼지면(이어폰 분리·오류 등) 잠금 모드 자동 해제 → 사용자가 갇히지 않게
            isOn.collect { on -> if (!on) _locked.value = false }
        }
        viewModelScope.launch {
            while (true) {
                _inputLevel.value = service?.engine?.inputLevel ?: 0f
                delay(LEVEL_POLL_MS)
            }
        }
    }

    fun toggle() {
        val ctx = getApplication<Application>()
        MicService.clearError()
        if (isOn.value) {
            ctx.startService(MicService.stopIntent(ctx))
        } else {
            ContextCompat.startForegroundService(ctx, MicService.startIntent(ctx))
        }
    }

    fun toggleMute() {
        val svc = service ?: return
        if (isOn.value) svc.setMuted(!isMuted.value)
    }

    fun openGuide() {
        _showGuide.value = true
    }

    fun dismissGuide() {
        _showGuide.value = false
        viewModelScope.launch { repo.markGuideShown() }
    }

    fun lock() {
        if (isOn.value) _locked.value = true
    }

    fun unlock() {
        _locked.value = false
    }

    fun setGain(v: Float) = update(_settings.value.copy(gain = v))
    fun setPitch(v: Float) = update(_settings.value.copy(pitch = Math.round(v).toFloat()))
    fun resetPitch() = setPitch(0f)
    fun setEcho(v: Float) = update(_settings.value.copy(echo = v))
    fun setReverb(v: Float) = update(_settings.value.copy(reverb = v))
    fun setSpeakerLimitOff(off: Boolean) = update(_settings.value.copy(speakerLimitOff = off))
    fun setEqLow(db: Float) = update(_settings.value.copy(eqLow = Math.round(db).toFloat()))
    fun setEqMid(db: Float) = update(_settings.value.copy(eqMid = Math.round(db).toFloat()))
    fun setEqHigh(db: Float) = update(_settings.value.copy(eqHigh = Math.round(db).toFloat()))
    fun setCompressor(v: Float) = update(_settings.value.copy(compressor = v))
    fun setChorus(v: Float) = update(_settings.value.copy(chorus = v))
    fun setVoice(v: VoiceEffect) = update(_settings.value.copy(voice = v))

    fun applyPreset(p: Preset) = update(p.applyTo(_settings.value))

    /** 모든 변경의 단일 진입점: 범위 정규화 + 출력 장치별 게인 상한 적용 후 엔진 반영 */
    private fun update(s: MicSettings) {
        val sane = s.sanitized()
        val clean = sane.copy(gain = sane.gain.coerceAtMost(maxGainFor(route.value, sane.speakerLimitOff)))
        _settings.value = clean
        applyToEngine(clean)
    }

    private fun applyToEngine(s: MicSettings) {
        val fx = service?.engine?.effects ?: return
        fx.gain = s.gain
        fx.pitchSemitones = s.pitch
        fx.echoMix = s.echo
        fx.reverbMix = s.reverb
        fx.eqLowDb = s.eqLow
        fx.eqMidDb = s.eqMid
        fx.eqHighDb = s.eqHigh
        fx.compAmount = s.compressor
        fx.chorusMix = s.chorus
        fx.voice = s.voice
    }

    override fun onCleared() {
        deviceMonitor.stop()
        runCatching { getApplication<Application>().unbindService(connection) }
        super.onCleared()
    }

    private companion object {
        const val SAVE_DEBOUNCE_MS = 300L
        const val LEVEL_POLL_MS = 50L
    }
}
