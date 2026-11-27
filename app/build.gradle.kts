plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// AdMob: 디버그는 구글 공식 테스트 ID, 릴리스는 gradle 속성(admobAppId / admobBannerId)에서 읽는다.
// 예) ~/.gradle/gradle.properties 에 admobAppId=ca-app-pub-xxx~yyy, admobBannerId=ca-app-pub-xxx/zzz
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testAdmobBannerId = "ca-app-pub-3940256099942544/9214589741"
val releaseAdmobAppId = providers.gradleProperty("admobAppId").orNull
val releaseAdmobBannerId = providers.gradleProperty("admobBannerId").orNull
if (releaseAdmobAppId == null || releaseAdmobBannerId == null) {
    logger.warn("⚠️ admobAppId/admobBannerId 미설정: 릴리스 빌드도 테스트 광고 ID를 사용합니다 (수익 없음).")
}

android {
    namespace = "com.odom.phoneMicc"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.odom.phoneMicc"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["admobAppId"] = testAdmobAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$testAdmobBannerId\"")
    }

    buildTypes {
        release {
            manifestPlaceholders["admobAppId"] = releaseAdmobAppId ?: testAdmobAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${releaseAdmobBannerId ?: testAdmobBannerId}\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.play.services.ads)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}