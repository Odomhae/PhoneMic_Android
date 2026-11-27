package com.odom.phoneMicc

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.ads.MobileAds
import com.odom.phoneMicc.ui.BannerAd
import com.odom.phoneMicc.viewmodel.MicViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import com.odom.phoneMicc.service.MicService
import com.odom.phoneMicc.ui.MicScreen
import com.odom.phoneMicc.ui.PermissionGate
import com.odom.phoneMicc.ui.theme.PhoneMicTheme

class MainActivity : ComponentActivity() {
    /** 빠른 설정 타일에서 열린 경우: 화면이 앞에 온 뒤(onResume) 마이크 자동 시작 */
    private var pendingAutoStart = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingAutoStart = savedInstanceState == null && intent.getBooleanExtra(EXTRA_AUTO_START, false)
        // 다크 모드 기기에서도 상태바/내비게이션바 아이콘을 어둡게 (라이트 배경용)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        initAds()
        setContent {
            PhoneMicTheme {
                val vm: MicViewModel = viewModel()
                val micOn by vm.isOn.collectAsStateWithLifecycle()
                val locked by vm.locked.collectAsStateWithLifecycle()
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = { BannerAd(micOn = micOn, locked = locked) },
                ) { innerPadding ->
                    PermissionGate(Modifier.padding(innerPadding)) {
                        MicScreen(Modifier.padding(innerPadding), vm)
                    }
                }
            }
        }
    }

    /** 광고 SDK 초기화 (백그라운드 스레드). 광고 소리는 항상 음소거 → 노래/유튜브 방해 금지 */
    private fun initAds() {
        lifecycleScope.launch(Dispatchers.IO) {
            MobileAds.initialize(this@MainActivity) {
                MobileAds.setAppMuted(true)
                MobileAds.setAppVolume(0f)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_AUTO_START, false)) pendingAutoStart = true
    }

    override fun onResume() {
        super.onResume()
        if (!pendingAutoStart) return
        pendingAutoStart = false
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted && !MicService.running.value) {
            ContextCompat.startForegroundService(this, MicService.startIntent(this))
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "com.odom.phoneMicc.extra.AUTO_START"
    }
}
