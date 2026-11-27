package com.odom.phoneMicc.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private fun requiredPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    } else {
        arrayOf(Manifest.permission.RECORD_AUDIO)
    }

private fun hasMicPermission(ctx: Context) =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** RECORD_AUDIO (+ Android 13+ 알림) 권한을 확보한 뒤에만 [content]를 보여준다. */
@Composable
fun PermissionGate(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasMicPermission(ctx)) }
    var askedOnce by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        askedOnce = true
        granted = result[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission(ctx)
    }

    // 설정 화면에서 권한을 켜고 돌아온 경우 반영
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasMicPermission(ctx) }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(requiredPermissions()) }

    if (granted) {
        content()
    } else {
        PermissionDenied(
            modifier = modifier,
            showRetry = !askedOnce,
            onRequest = { launcher.launch(requiredPermissions()) },
            onOpenSettings = {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
        )
    }
}

@Composable
private fun PermissionDenied(
    modifier: Modifier,
    showRetry: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("마이크 권한이 필요합니다", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            "목소리를 스피커로 내보내려면 마이크 권한을 허용해 주세요.",
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        if (showRetry) {
            Button(onClick = onRequest) { Text("권한 허용") }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(onClick = onOpenSettings) { Text("설정에서 허용하기") }
    }
}
