package com.odom.phoneMicc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 오터치 방지 잠금 화면: 폰을 손에 들고 노래할 때 손바닥이 슬라이더를 건드리지 않도록 모든 터치를 막는다.
 * - 화면 아무 데나 길게 누르기(롱프레스) → 음소거 / 해제
 * - 아래에서 위로 밀기 → 잠금 해제
 */
@Composable
fun LockOverlay(muted: Boolean, level: Float, onToggleMute: () -> Unit, onUnlock: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val unlockDistancePx = with(LocalDensity.current) { 160.dp.toPx() }
    val view = LocalView.current

    // 잠금 중에는 화면이 꺼지지 않게 (레벨 미터·음소거 상태 확인용)
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { /* 뒤로 가기로 실수 해제 방지: 위로 밀어서만 해제 */ }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xF0101010))
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleMute()
                })
            }
            .pointerInput(Unit) {
                var dragged = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = { if (dragged < -unlockDistancePx) onUnlock() },
                    onVerticalDrag = { _, dy -> dragged += dy },
                )
            }
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🔒 잠금 모드", color = Color.White, fontSize = 20.sp)
        Spacer(Modifier.height(32.dp))
        Text(
            if (muted) "🔇 음소거 중" else "🎤 노래하세요",
            color = if (muted) Color(0xFFFF8A80) else Color.White,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(24.dp))
        LinearProgressIndicator(
            progress = { if (muted) 0f else level.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(0.7f),
        )
        Spacer(Modifier.height(48.dp))
        Text(
            "길게 누르기: 음소거 / 해제\n위로 밀기: 잠금 해제",
            color = Color(0xFFBDBDBD),
            textAlign = TextAlign.Center,
        )
    }
}
