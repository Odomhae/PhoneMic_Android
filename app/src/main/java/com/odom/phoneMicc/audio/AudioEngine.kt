package com.odom.phoneMicc.audio

import android.Manifest
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import android.util.Log
import androidx.annotation.RequiresPermission
import kotlin.math.abs

/**
 * 마이크 → 이펙트 → 스피커 실시간 루프.
 * 오디오 포커스는 요청하지 않는다 (유튜브 등 다른 앱 재생 유지).
 */
class AudioEngine(
    private val context: Context,
    private val onError: (String) -> Unit,
) {
    @Volatile private var running = false
    private var thread: Thread? = null
    val effects = EffectChain()

    /** 최근 입력 블록 피크 레벨 0.0 ~ 1.0 (UI 레벨 미터용) */
    @Volatile var inputLevel = 0f
        private set

    val isRunning: Boolean get() = running

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    @Synchronized
    fun start() {
        if (running) return
        val am = context.getSystemService(AudioManager::class.java)
        val sampleRate = am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
            ?.toIntOrNull() ?: 48000
        val framesPerBuffer = am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
            ?.toIntOrNull() ?: 256

        val record = try {
            buildRecord(sampleRate)
        } catch (e: Exception) {
            Log.e(TAG, "AudioRecord 생성 실패", e)
            onError("마이크를 열 수 없어요. 다른 앱(통화 등)이 사용 중인지 확인하세요.")
            return
        }
        val track = try {
            buildTrack(sampleRate)
        } catch (e: Exception) {
            Log.e(TAG, "AudioTrack 생성 실패", e)
            record.release()
            onError("스피커 출력을 열 수 없어요.")
            return
        }

        effects.prepare(sampleRate)
        running = true
        thread = Thread({ loop(record, track, framesPerBuffer) }, "AudioEngine").apply { start() }
    }

    @Synchronized
    fun stop() {
        running = false
        thread?.join(500)
        thread = null
        inputLevel = 0f
    }

    private fun loop(record: AudioRecord, track: AudioTrack, framesPerBuffer: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val inBuf = ShortArray(framesPerBuffer)
        val outBuf = ShortArray(framesPerBuffer * 4) // 피치 처리 후 길이 변동 대비
        var failure: String? = null
        try {
            record.startRecording()
            track.play()
            while (running) {
                val n = record.read(inBuf, 0, inBuf.size)
                if (n < 0) {
                    failure = "마이크 입력이 중단됐어요 (통화 등으로 마이크 점유). 다시 켜 주세요."
                    break
                }
                if (n == 0) continue
                inputLevel = peak(inBuf, n)
                val outN = effects.process(inBuf, n, outBuf)
                if (outN > 0) track.write(outBuf, 0, outN)
            }
        } catch (e: Exception) {
            Log.e(TAG, "오디오 루프 오류", e)
            failure = "오디오 처리 중 오류가 발생했어요."
        } finally {
            runCatching { record.stop() }
            record.release()
            runCatching { track.stop() }
            track.release()
            inputLevel = 0f
        }
        if (failure != null && running) {
            running = false
            onError(failure)
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun buildRecord(sampleRate: Int): AudioRecord {
        val minIn = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.VOICE_PERFORMANCE)
            .setAudioFormat(pcmFormat(sampleRate, AudioFormat.CHANNEL_IN_MONO))
            .setBufferSizeInBytes(recordBufferBytes(minIn))
            .build()
        check(record.state == AudioRecord.STATE_INITIALIZED) {
            record.release()
            "AudioRecord not initialized"
        }
        preferBuiltInMic(record)
        return record
    }

    private fun buildTrack(sampleRate: Int): AudioTrack {
        val minOut = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(pcmFormat(sampleRate, AudioFormat.CHANNEL_OUT_MONO))
            .setBufferSizeInBytes(trackBufferBytes(minOut))
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        check(track.state == AudioTrack.STATE_INITIALIZED) {
            track.release()
            "AudioTrack not initialized"
        }
        return track
    }

    /**
     * 이어폰(유선/USB/블루투스) 연결 시 안드로이드는 녹음 입력을 이어폰 마이크로 바꾼다.
     * 이어폰은 '듣기'용으로만 쓰고 노래는 폰 마이크로 받도록 내장 마이크를 고정한다.
     */
    private fun preferBuiltInMic(record: AudioRecord) {
        val am = context.getSystemService(AudioManager::class.java)
        val inputs = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        val idx = builtInMicIndex(inputs.map { it.type })
        if (idx < 0) {
            Log.w(TAG, "내장 마이크를 찾지 못함, 시스템 기본 입력 사용")
            return
        }
        if (!record.setPreferredDevice(inputs[idx])) {
            Log.w(TAG, "내장 마이크 고정 실패, 시스템 기본 입력 사용")
        }
    }

    private fun pcmFormat(sampleRate: Int, channelMask: Int): AudioFormat =
        AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setChannelMask(channelMask)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

    private fun peak(buf: ShortArray, n: Int): Float {
        var max = 0
        for (i in 0 until n) {
            val v = abs(buf[i].toInt())
            if (v > max) max = v
        }
        return max / 32768f
    }

    private companion object {
        const val TAG = "AudioEngine"
    }
}

/** 녹음 버퍼 크기(바이트): 최소값의 4배. 스레드가 잠깐 밀려도 입력이 넘치지(overrun) 않게 한다 */
fun recordBufferBytes(minBytes: Int): Int = minBytes * 4

/** 재생 버퍼 크기(바이트): 최소값의 2배. 출력이 비어(underrun) 지직거리는 것을 막는다 */
fun trackBufferBytes(minBytes: Int): Int = minBytes * 2

/** 입력 장치 타입 목록에서 폰 내장 마이크 위치 (없으면 -1) */
fun builtInMicIndex(inputTypes: List<Int>): Int =
    inputTypes.indexOfFirst { it == AudioDeviceInfo.TYPE_BUILTIN_MIC }
