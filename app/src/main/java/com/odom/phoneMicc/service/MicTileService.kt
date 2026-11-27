package com.odom.phoneMicc.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.odom.phoneMicc.MainActivity

/**
 * 빠른 설정 타일.
 * - 꺼짐 → 앱을 열면서 자동으로 켜기 (Android 14+는 백그라운드에서 마이크 FGS를 직접 시작할 수 없음)
 * - 켜짐 → 음소거 / 음소거 해제
 */
class MicTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    override fun onClick() {
        super.onClick()
        if (MicService.running.value) {
            try {
                startService(MicService.toggleMuteIntent(this))
            } catch (e: IllegalStateException) {
                Log.w(TAG, "음소거 전환 실패", e)
            }
        } else {
            openAppAndStart()
        }
        render()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openAppAndStart() {
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_AUTO_START, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun render() {
        val tile = qsTile ?: return
        val on = MicService.running.value
        val muted = MicService.muted.value
        tile.state = if (on && !muted) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            !on -> "꺼짐"
            muted -> "음소거"
            else -> "켜짐"
        }
        tile.updateTile()
    }

    private companion object {
        const val TAG = "MicTileService"
    }
}
