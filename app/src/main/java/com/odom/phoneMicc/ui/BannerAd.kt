package com.odom.phoneMicc.ui

import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.odom.phoneMicc.BuildConfig

data class BannerPolicy(val visible: Boolean, val allowLoad: Boolean)

/**
 * 광고 규칙 (스토어 1차 범위 확정안):
 * - 하단 배너만 사용 (전면/동영상 광고 없음)
 * - 마이크가 켜져 있는 동안은 새 광고 로드·갱신 금지
 * - 잠금 모드에서는 숨김 (손바닥 오클릭 = AdMob 정책 위반 위험)
 */
fun bannerPolicy(micOn: Boolean, locked: Boolean): BannerPolicy =
    BannerPolicy(visible = !locked, allowLoad = !micOn && !locked)

@Composable
fun BannerAd(micOn: Boolean, locked: Boolean) {
    val policy = bannerPolicy(micOn, locked)
    if (!policy.visible) return

    val context = LocalContext.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    var loaded by remember { mutableStateOf(false) }
    val adView = remember(widthDp) {
        AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.i("BannerAd", "배너 로드 실패: ${error.code} ${error.message}")
                }
            }
        }
    }

    LaunchedEffect(adView, policy.allowLoad) {
        if (policy.allowLoad) {
            adView.resume()
            if (!loaded) {
                adView.loadAd(AdRequest.Builder().build())
                loaded = true
            }
        } else {
            adView.pause() // 자동 갱신(새 광고 로드) 중지
        }
    }
    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }

    AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth().navigationBarsPadding())
}
