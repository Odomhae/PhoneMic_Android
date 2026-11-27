package com.odom.phoneMicc.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.service.quicksettings.TileService
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.odom.phoneMicc.MainActivity
import com.odom.phoneMicc.R
import com.odom.phoneMicc.audio.AudioEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 마이크 포그라운드 서비스. AudioEngine을 소유하고 앱이 백그라운드여도 마이크를 유지한다. */
class MicService : Service() {

    inner class LocalBinder : Binder() {
        val service: MicService get() = this@MicService
    }

    private val binder = LocalBinder()
    private val mainHandler = Handler(Looper.getMainLooper())
    lateinit var engine: AudioEngine
        private set

    /** 이어폰(유선/블루투스)이 빠지면 출력이 폰 스피커로 넘어가 하울링이 터지므로 즉시 정지 */
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && engine.isRunning) {
                stopMic(error = "이어폰이 분리되어 마이크를 껐어요. (스피커 하울링 방지)")
            }
        }
    }
    private var noisyRegistered = false

    override fun onCreate() {
        super.onCreate()
        engine = AudioEngine(this) { message ->
            mainHandler.post { stopMic(error = message) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMic(error = null)
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MUTE -> {
                if (engine.isRunning) setMuted(!_muted.value) else stopSelf()
                return START_NOT_STICKY
            }
        }
        if (!startMic()) stopSelf()
        return START_NOT_STICKY
    }

    private fun startMic(): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _errors.value = "마이크 권한이 필요합니다."
            return false
        }
        try {
            ServiceCompat.startForeground(
                this, NOTI_ID, buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } catch (e: Exception) {
            // Android 14+: 앱이 화면 앞에 없으면 마이크 FGS 시작 불가
            Log.e(TAG, "startForeground 실패", e)
            _errors.value = "앱 화면에서 마이크를 켜 주세요."
            return false
        }
        _errors.value = null
        setMuted(false, refreshNotification = false)
        engine.start()
        _running.value = engine.isRunning
        if (engine.isRunning) registerNoisyReceiver()
        requestTileUpdate(this)
        return engine.isRunning
    }

    private fun stopMic(error: String?) {
        unregisterNoisyReceiver()
        engine.stop()
        _running.value = false
        setMuted(false, refreshNotification = false)
        if (error != null) _errors.value = error
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        requestTileUpdate(this)
    }

    /** 마이크는 살려둔 채 출력만 0으로 (Android 14+에서 백그라운드 재시작이 막히므로 '끄기' 대신 사용) */
    fun setMuted(muted: Boolean, refreshNotification: Boolean = true) {
        engine.effects.muted = muted
        _muted.value = muted
        if (refreshNotification && engine.isRunning) {
            getSystemService(NotificationManager::class.java).notify(NOTI_ID, buildNotification())
            requestTileUpdate(this)
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        unregisterNoisyReceiver()
        engine.stop()
        _running.value = false
        super.onDestroy()
    }

    private fun registerNoisyReceiver() {
        if (noisyRegistered) return
        ContextCompat.registerReceiver(
            this, noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        noisyRegistered = true
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyRegistered) return
        unregisterReceiver(noisyReceiver)
        noisyRegistered = false
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "마이크", NotificationManager.IMPORTANCE_LOW)
        )
        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val mute = PendingIntent.getService(
            this, 2, toggleMuteIntent(this),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, stopIntent(this),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle(if (_muted.value) "🔇 음소거 중" else "🎤 마이크 켜짐")
            .setContentText("탭하면 설정 화면을 엽니다")
            .setContentIntent(openApp)
            .addAction(0, if (_muted.value) "음소거 해제" else "음소거", mute)
            .addAction(0, "끄기", stop)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        private const val TAG = "MicService"
        const val ACTION_STOP = "com.odom.phoneMicc.action.STOP"
        const val ACTION_TOGGLE_MUTE = "com.odom.phoneMicc.action.TOGGLE_MUTE"
        private const val NOTI_ID = 1
        private const val CHANNEL_ID = "mic"

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()

        private val _muted = MutableStateFlow(false)
        val muted: StateFlow<Boolean> = _muted.asStateFlow()

        private val _errors = MutableStateFlow<String?>(null)
        val errors: StateFlow<String?> = _errors.asStateFlow()

        fun clearError() {
            _errors.value = null
        }

        fun startIntent(context: Context) = Intent(context, MicService::class.java)

        fun toggleMuteIntent(context: Context) =
            Intent(context, MicService::class.java).setAction(ACTION_TOGGLE_MUTE)

        fun requestTileUpdate(context: Context) {
            runCatching {
                TileService.requestListeningState(context, ComponentName(context, MicTileService::class.java))
            }.onFailure { Log.w(TAG, "타일 갱신 요청 실패", it) }
        }

        fun stopIntent(context: Context) =
            Intent(context, MicService::class.java).setAction(ACTION_STOP)
    }
}
