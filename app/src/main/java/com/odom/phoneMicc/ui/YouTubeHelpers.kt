package com.odom.phoneMicc.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

private const val TAG = "YouTubeHelpers"
private const val YOUTUBE_PACKAGE = "com.google.android.youtube"
private const val MAX_QUERY = 100
private val KARAOKE_WORDS = listOf("노래방", "karaoke", "mr", "inst")

/** 곡명 → 유튜브 노래방 검색어 (공백 정리, 길이 제한, 키워드 중복 방지) */
fun karaokeQuery(song: String): String {
    val clean = song.trim().replace(Regex("\\s+"), " ").take(MAX_QUERY)
    if (clean.isEmpty()) return "노래방"
    val hasKeyword = KARAOKE_WORDS.any { clean.contains(it, ignoreCase = true) }
    return if (hasKeyword) clean else "$clean 노래방"
}

/** 유튜브 앱에서 검색, 앱이 없으면 브라우저로 */
fun openYouTubeSearch(context: Context, song: String) {
    val query = karaokeQuery(song)
    val app = Intent(Intent.ACTION_SEARCH)
        .setPackage(YOUTUBE_PACKAGE)
        .putExtra("query", query)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(app)
    } catch (e: ActivityNotFoundException) {
        Log.i(TAG, "유튜브 앱 없음, 브라우저로 검색", e)
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(web) }.onFailure { Log.w(TAG, "검색 화면을 열 수 없음", it) }
    }
}

@Composable
fun YouTubeSearchRow(onShowGuide: () -> Unit) {
    val ctx = LocalContext.current
    var song by rememberSaveable { mutableStateOf("") }
    val search = { openYouTubeSearch(ctx, song) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = song,
                onValueChange = { song = it.take(MAX_QUERY) },
                label = { Text("노래 제목") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search() }),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = search) { Text("유튜브에서 찾기") }
        }
        TextButton(onClick = onShowGuide, modifier = Modifier.align(Alignment.End)) {
            Text("유튜브와 같이 쓰는 법")
        }
    }
}

/** 분할 화면 사용 안내 (첫 실행 시 1회 + 버튼으로 다시 보기) */
@Composable
fun SplitScreenGuideDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("알겠어요") } },
        title = { Text("유튜브와 나란히 쓰기") },
        text = {
            Text(
                "1. 여기서 마이크를 먼저 켜세요.\n" +
                    "2. 최근 앱 버튼(|||)을 누르고 이 앱 아이콘을 눌러 '분할 화면으로 열기'를 선택하세요.\n" +
                    "3. 나머지 칸에 유튜브를 열어 노래방 영상을 재생하세요.\n\n" +
                    "분할 화면에서는 유튜브 프리미엄이 없어도 재생이 멈추지 않아요.\n" +
                    "※ '내 목소리 톤'은 내 목소리만 바꿔요. 유튜브 반주의 키는 바뀌지 않아요."
            )
        },
    )
}
