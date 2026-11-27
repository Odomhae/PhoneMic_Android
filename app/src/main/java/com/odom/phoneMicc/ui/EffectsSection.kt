package com.odom.phoneMicc.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.odom.phoneMicc.audio.VoiceEffect
import com.odom.phoneMicc.data.EQ_RANGE_DB
import com.odom.phoneMicc.data.MicSettings
import com.odom.phoneMicc.viewmodel.MicViewModel

/** 목소리 변조 칩 (노래방 프리셋과 별도 영역) */
@Composable
fun VoiceEffectRow(selected: VoiceEffect, onSelect: (VoiceEffect) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("목소리 변조")
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VoiceEffect.entries.forEach { v ->
                FilterChip(selected = v == selected, onClick = { onSelect(v) }, label = { Text(v.label) })
            }
        }
    }
}

/** 고급 설정 (접기): 3밴드 EQ, 컴프레서, 코러스 */
@Composable
fun AdvancedSection(s: MicSettings, vm: MicViewModel) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.align(Alignment.Start)) {
            Text(if (expanded) "▲ 고급 설정 접기" else "▼ 고급 설정 (EQ · 컴프레서 · 코러스)")
        }
        AnimatedVisibility(visible = expanded) {
            Column {
                val eqRange = -EQ_RANGE_DB..EQ_RANGE_DB
                val eqSteps = (EQ_RANGE_DB * 2).toInt() - 1
                LabeledSlider("저음", s.eqLow, eqRange, dbText(s.eqLow), eqSteps, vm::setEqLow)
                LabeledSlider("중음", s.eqMid, eqRange, dbText(s.eqMid), eqSteps, vm::setEqMid)
                LabeledSlider("고음", s.eqHigh, eqRange, dbText(s.eqHigh), eqSteps, onChange = vm::setEqHigh)
                LabeledSlider("컴프레서 (크기 고르게)", s.compressor, 0f..1f, percent(s.compressor), onChange = vm::setCompressor)
                LabeledSlider("코러스 (목소리 두껍게)", s.chorus, 0f..1f, percent(s.chorus), onChange = vm::setChorus)
                Text(
                    "컴프레서는 폰을 입에서 멀리/가까이 할 때 생기는 크기 차이를 줄여 줘요.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun dbText(db: Float) = "%+d dB".format(db.toInt())
private fun percent(v: Float) = "${(v * 100).toInt()}%"
