package com.odom.phoneMicc.audio

import kotlin.math.abs
import kotlin.math.tanh

/**
 * 처리 순서: 피치(+변조 오프셋) → 노이즈 게이트 → 게인(+페이드인·음소거) → EQ → 컴프레서
 *          → 코러스 → 변조(로봇/전화기) → 에코 → 리버브 → 리미터.
 * 게이트는 게인과 무관하게 원 입력 레벨로 판단하도록 게인 앞에 둔다.
 * 피치를 제외한 모든 단계는 추가 지연이 없다.
 * 파라미터는 UI 스레드에서 @Volatile 필드로 쓰고, 오디오 스레드에서 읽는다.
 */
class EffectChain {
    @Volatile var gain = 1.5f          // 0.0 ~ 4.0
    @Volatile var pitchSemitones = 0f  // -12 ~ +12
    @Volatile var echoMix = 0f         // 0.0 ~ 1.0
    @Volatile var reverbMix = 0.25f    // 0.0 ~ 1.0
    @Volatile var eqLowDb = 0f         // -12 ~ +12
    @Volatile var eqMidDb = 0f
    @Volatile var eqHighDb = 0f
    @Volatile var compAmount = 0f      // 0.0 ~ 1.0
    @Volatile var chorusMix = 0f       // 0.0 ~ 1.0
    @Volatile var voice = VoiceEffect.NONE
    @Volatile var muted = false

    private lateinit var pitch: PitchShifter
    private lateinit var gate: NoiseGate
    private lateinit var eq: Equalizer3Band
    private lateinit var comp: Compressor
    private lateinit var chorus: Chorus
    private lateinit var changer: VoiceChanger
    private lateinit var echo: Echo
    private lateinit var reverb: Reverb

    // 켤 때 팝 노이즈 방지: 0 → 1 선형 페이드인
    private var fade = 1f
    private var fadeStep = 1f

    // 슬라이더 조작·음소거 시 '지글거림/딸깍' 방지용 게인 스무딩
    private var smoothedGain = gain

    fun prepare(sampleRate: Int) {
        pitch = PitchShifter(sampleRate)
        gate = NoiseGate(sampleRate)
        eq = Equalizer3Band(sampleRate)
        comp = Compressor(sampleRate)
        chorus = Chorus(sampleRate)
        changer = VoiceChanger(sampleRate)
        echo = Echo(sampleRate, delayMs = 280, feedback = 0.35f)
        reverb = Reverb(sampleRate)
        smoothedGain = gain
        fade = 0f
        fadeStep = 1f / (sampleRate * FADE_IN_MS / 1000f)
    }

    /** 테스트용: 게인 스무딩·페이드인·게이트 열림 과도구간을 건너뛴다 */
    internal fun skipRamps() {
        smoothedGain = gain
        fade = 1f
        gate.open()
    }

    /** @return 출력 샘플 수 (out.size 이하) */
    fun process(input: ShortArray, n: Int, out: ShortArray): Int {
        val fx = voice
        val semis = fx.effectivePitch(pitchSemitones)
        val count: Int
        val src: ShortArray
        if (semis == 0f) {
            // 0 반음이면 바이패스 → 피치 시프터 지연 없음
            src = input
            count = minOf(n, out.size)
        } else {
            pitch.setSemitones(semis)
            count = pitch.process(input, n, out)
            src = out
        }

        val target = if (muted) 0f else gain
        val low = eqLowDb
        val mid = eqMidDb
        val high = eqHighDb
        val compAmt = compAmount
        val chorusAmt = chorusMix
        val echoAmt = echoMix
        val reverbAmt = reverbMix
        for (i in 0 until count) {
            smoothedGain += (target - smoothedGain) * GAIN_SMOOTHING
            if (fade < 1f) fade = minOf(1f, fade + fadeStep)
            var x = gate.process(src[i] / 32768f) * smoothedGain * fade
            x = eq.process(x, low, mid, high)
            x = comp.process(x, compAmt)
            x = chorus.process(x, chorusAmt)
            x = changer.process(x, fx)
            x = echo.process(x, echoAmt)
            x = reverb.process(x, reverbAmt)
            x = softClip(x)
            out[i] = (x * 32767f).toInt().toShort()
        }
        return count
    }

    companion object {
        private const val GAIN_SMOOTHING = 0.002f
        private const val FADE_IN_MS = 300f

        private const val CLIP_KNEE = 0.8f

        /**
         * 소프트 클리퍼: |x| ≤ 0.8은 그대로 통과(무왜곡), 그 위만 tanh로 부드럽게 눌러 ±1 이내로 제한.
         * 무릎 지점에서 기울기 1로 이어져 경계에서 꺾임이 없다.
         */
        fun softClip(x: Float): Float {
            val a = abs(x)
            if (a <= CLIP_KNEE) return x
            val range = 1f - CLIP_KNEE
            val y = CLIP_KNEE + range * tanh((a - CLIP_KNEE) / range)
            return if (x < 0f) -y else y
        }
    }
}
