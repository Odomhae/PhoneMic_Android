package com.odom.phoneMicc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.odom.phoneMicc.R
import com.odom.phoneMicc.data.OutputRoute
import com.odom.phoneMicc.data.PITCH_RANGE
import com.odom.phoneMicc.data.Preset
import com.odom.phoneMicc.viewmodel.MicViewModel

@Composable
fun MicScreen(modifier: Modifier = Modifier, vm: MicViewModel = viewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val on by vm.isOn.collectAsStateWithLifecycle()
    val route by vm.route.collectAsStateWithLifecycle()
    val maxGain by vm.maxGain.collectAsStateWithLifecycle()
    val level by vm.inputLevel.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val muted by vm.isMuted.collectAsStateWithLifecycle()
    val locked by vm.locked.collectAsStateWithLifecycle()
    val showGuide by vm.showGuide.collectAsStateWithLifecycle()

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🎤 노래방 마이크", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))

            FilledIconToggleButton(checked = on, onCheckedChange = { vm.toggle() }, modifier = Modifier.size(160.dp)) {
                Icon(painterResource(R.drawable.ic_mic), contentDescription = if (on) "마이크 끄기" else "마이크 켜기", Modifier.size(72.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("상태: ${statusLabel(on, muted)} · ${routeLabel(route)}")
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { if (on && !muted) level.coerceIn(0f, 1f) else 0f }, modifier = Modifier.fillMaxWidth(0.6f))
            if (on) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = vm::toggleMute) { Text(if (muted) "🔊 음소거 해제" else "🔇 음소거") }
                    OutlinedButton(onClick = vm::lock) { Text("🔒 잠금 모드") }
                }
            }

            error?.let { NoticeCard(it, isError = true) }
            routeNotice(route)?.let { NoticeCard(it, isError = false) }
            Spacer(Modifier.height(16.dp))
            YouTubeSearchRow(onShowGuide = vm::openGuide)

            LabeledSlider("마이크 볼륨", s.gain, 0f..maxGain, "${(s.gain * 100).toInt()}%") { vm.setGain(it) }
            if (route == OutputRoute.SPEAKER) {
                SwitchRow("스피커 볼륨 상한(200%) 해제", s.speakerLimitOff) { vm.setSpeakerLimitOff(it) }
            }
            LabeledSlider(
                "내 목소리 톤", s.pitch, -PITCH_RANGE..PITCH_RANGE, "%+d".format(s.pitch.toInt()),
                steps = (PITCH_RANGE * 2).toInt() - 1,
            ) { vm.setPitch(it) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "내 목소리만 바뀌어요 (유튜브 반주 키는 그대로)",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = vm::resetPitch) { Text("0으로 초기화") }
            }
            LabeledSlider("에코", s.echo, 0f..1f, "${(s.echo * 100).toInt()}%") { vm.setEcho(it) }
            LabeledSlider("리버브", s.reverb, 0f..1f, "${(s.reverb * 100).toInt()}%") { vm.setReverb(it) }

            Spacer(Modifier.height(8.dp))
            PresetRow(s.let { cur -> Preset.entries.firstOrNull { it.applyTo(cur) == cur } }) { vm.applyPreset(it) }
            VoiceEffectRow(s.voice, vm::setVoice)
            Spacer(Modifier.height(8.dp))
            AdvancedSection(s, vm)
            Spacer(Modifier.height(16.dp))
            Text("⚠️ 스피커 사용 시 하울링 주의 — 이어폰 사용을 권장해요", style = MaterialTheme.typography.bodySmall)
        }
        if (showGuide) SplitScreenGuideDialog(onDismiss = vm::dismissGuide)
        if (locked) LockOverlay(muted, level, onToggleMute = vm::toggleMute, onUnlock = vm::unlock)
    }
}

private fun statusLabel(on: Boolean, muted: Boolean) = when {
    !on -> "꺼짐"
    muted -> "음소거"
    else -> "켜짐"
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text(label, Modifier.weight(1f))
            Text(display)
        }
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun PresetRow(selected: Preset?, onSelect: (Preset) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("프리셋")
        Preset.entries.forEach { p ->
            FilterChip(selected = p == selected, onClick = { onSelect(p) }, label = { Text(p.label) })
        }
    }
}

@Composable
private fun NoticeCard(text: String, isError: Boolean) {
    val colors = if (isError) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    } else {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    }
    Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = colors) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun routeLabel(route: OutputRoute) = when (route) {
    OutputRoute.SPEAKER -> "폰 스피커"
    OutputRoute.WIRED -> "이어폰 연결됨"
    OutputRoute.BLUETOOTH -> "블루투스 연결됨"
}

private fun routeNotice(route: OutputRoute): String? = when (route) {
    OutputRoute.SPEAKER -> "폰 스피커로 출력 중이에요. 하울링을 막기 위해 볼륨이 200%로 제한됩니다."
    OutputRoute.BLUETOOTH -> "블루투스는 지연이 커서 목소리가 늦게 들릴 수 있어요."
    OutputRoute.WIRED -> null
}
