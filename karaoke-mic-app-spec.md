# 실시간 노래방 마이크 앱 — 개발 명세서 (Android / Jetpack Compose)

> 최종 갱신: 2026-11-26 · 상태: M1~M7, M9~M14 구현 완료(유닛 테스트 46개 통과, 디버그/릴리스 빌드 성공) · **실기기 검증 전**

## 1. 개요

폰 마이크로 들어온 목소리를 **실시간으로** 스피커/이어폰으로 크게 출력하는 앱.
유튜브 등 다른 앱의 음악을 틀어 놓은 상태에서 노래방 마이크처럼 사용할 수 있어야 한다.

### 출시 방향 (2026-11-26 확정)
| 항목 | 결정 |
|------|------|
| 대상 | 플레이스토어 공개 |
| 수익 | 무료 + 하단 배너 광고 (광고 제거 결제 없음) |
| 사용 자세 | 폰을 손에 들고 마이크처럼 |
| 반주/가사 | 유튜브 노래방 영상 (앱은 마이크 담당) |

### 핵심 기능
| # | 기능 | 설명 |
|---|------|------|
| F1 | 실시간 마이크 출력 | 마이크 입력 → 저지연 스피커/이어폰 출력. 이어폰 연결 시에도 **폰 내장 마이크** 사용 |
| F2 | 볼륨(게인) 조절 | 마이크 증폭 0% ~ 400% (폰 스피커 출력 시 기본 상한 200%) |
| F3 | 내 목소리 톤 | -12 ~ +12 반음 (내 목소리만 변경, 반주 키는 그대로) |
| F4 | 에코 / 리버브 | 노래방 울림 효과, 세기 조절 |
| F5 | 백그라운드 동작 | 유튜브가 화면 앞에 있어도 마이크 유지 (포그라운드 서비스) |
| F6 | 다른 앱 소리와 공존 | 오디오 포커스 미요청 → 유튜브 재생을 멈추지 않음 |
| F7 | 설정 저장 | 마지막 설정값 자동 저장/복원 |
| F8 | 안전장치 | 이어폰 분리 시 자동 정지, 노이즈 게이트, 켤 때 페이드인 |
| F9 | 추가 이펙트 | 3밴드 EQ, 컴프레서, 코러스, 목소리 변조(헬륨/저음괴물/로봇/전화기) |
| F10 | 화면 안 보는 조작 | 알림 [음소거]/[끄기], 오터치 방지 잠금 모드, 빠른 설정 타일 |
| F11 | 유튜브 보조 | "유튜브에서 찾기"(곡명 + 노래방 검색), 분할 화면 사용 안내 |
| F12 | 광고 | 하단 배너만, 마이크 ON 중 신규 로드 금지, 잠금 모드에서 숨김 |
| F13 | 라이트 테마 고정 | 시스템 다크 모드·삼성 강제 다크 무시 |

### 범위 밖 (하지 않음)
- 동물 소리 / 효과음
- 녹음 및 저장
- 유튜브 소리 캡처 (→ 반주 키 변경 불가)
- 1차 제외(차기 후보): 오토튠, 하울링 자동 감지, MR 파일 재생, 광고 제거 결제, 앱 PiP

---

## 2. 기술 스택

| 항목 | 선택 |
|------|------|
| 언어 | Kotlin 2.2.10 (+ Sonic은 Java) |
| UI | Jetpack Compose (Material 3, BOM 2026.02.01) |
| 최소 SDK | 29 (Android 10) — `VOICE_PERFORMANCE` 입력 소스 사용 |
| 타깃 / 컴파일 SDK | 36 / 37 (lifecycle 2.11.1이 compileSdk 37 요구) |
| 오디오 I/O | `AudioRecord` + `AudioTrack` (1차) → 지연이 크면 Oboe(C++)로 교체 (M8) |
| 피치 시프트 | **Sonic** 라이브러리 (Java 단일 파일, Apache 2.0) — github.com/waywardgeek/sonic |
| 이펙트 | 직접 구현 (Kotlin): 리버브, 에코, 게이트, EQ(Biquad), 컴프레서, 코러스, 변조 |
| 설정 저장 | Jetpack DataStore Preferences 1.1.7 |
| 상태 관리 | ViewModel + StateFlow |
| 광고 | Google Mobile Ads (AdMob) 25.5.0 |
| 빌드 JDK | JBR 21 (`C:/Users/User/.jdks/jbr-21.0.11`) — Android Studio 내장 JBR이 손상되어 있음 |

---

## 3. 프로젝트 구조

```
app/src/main/java/com/odom/phoneMicc/
├── MainActivity.kt            // 권한 게이트 + 화면 + 하단 배너, 타일 자동 시작 처리
├── ui/
│   ├── MicScreen.kt           // 메인 화면 (ON/OFF, 슬라이더, 프리셋, 음소거/잠금 버튼)
│   ├── EffectsSection.kt      // 목소리 변조 칩, 고급 설정(EQ·컴프레서·코러스) 접기
│   ├── LockOverlay.kt         // 오터치 방지 잠금 모드
│   ├── YouTubeHelpers.kt      // 유튜브 노래방 검색, 분할 화면 안내 다이얼로그
│   ├── PermissionGate.kt      // 마이크/알림 권한 요청 + 거부 안내
│   ├── BannerAd.kt            // AdMob 배너 + 광고 규칙(bannerPolicy)
│   └── theme/                 // 라이트 테마 고정
├── viewmodel/
│   └── MicViewModel.kt        // 설정·서비스 바인딩·출력 장치·음소거/잠금·안내 상태
├── service/
│   ├── MicService.kt          // 포그라운드 서비스, AudioEngine 소유, 음소거, 이어폰 분리 감지
│   └── MicTileService.kt      // 빠른 설정 타일
├── audio/
│   ├── AudioEngine.kt         // 입출력 루프, 내장 마이크 고정, 오류 처리
│   ├── EffectChain.kt         // 전체 처리 순서 (6장)
│   ├── PitchShifter.kt        // Sonic 래퍼
│   ├── NoiseGate.kt / Biquad.kt / Equalizer3Band.kt / Compressor.kt / Chorus.kt
│   ├── VoiceChanger.kt        // VoiceEffect enum + 로봇/전화기 처리
│   ├── Echo.kt / Reverb.kt
│   ├── OutputDeviceMonitor.kt // 출력 장치(스피커/유선/블루투스) 감지
│   └── Sonic.java             // 외부 라이브러리 파일 복사 (패키지명만 변경)
└── data/
    ├── MicSettings.kt         // 설정 data class, 프리셋, 출력 경로별 게인 상한
    └── SettingsRepository.kt  // DataStore (설정 + 안내 표시 여부)

docs/
├── privacy-policy.md          // 개인정보처리방침 초안
└── play-console-checklist.md  // 스토어 제출 체크리스트 + 실기기 확인 항목
```

---

## 4. 권한 & Manifest

```xml
<uses-permission android:name="android.permission.RECORD_AUDIO" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.MODIFY_AUDIO_SETTINGS" />
<!-- AD_ID 권한은 AdMob SDK가 자동 병합 -->

<application ...>
    <meta-data android:name="com.google.android.gms.ads.APPLICATION_ID"
               android:value="${admobAppId}" />
    <service android:name=".service.MicService" android:exported="false"
             android:foregroundServiceType="microphone" />
    <service android:name=".service.MicTileService" android:exported="true"
             android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"> ... QS_TILE ... </service>
    <activity android:name=".MainActivity" android:launchMode="singleTop" ... />
</application>
```

### 권한 흐름 (`PermissionGate`)
1. 앱 첫 실행 → `RECORD_AUDIO` (+ Android 13+ `POST_NOTIFICATIONS`) 요청
2. 거부 시 → "마이크 권한이 필요합니다" 안내 + [권한 허용] / [설정에서 허용하기]
3. 설정에서 허용하고 돌아오면(onResume) 자동 반영

> ⚠️ Android 14+: 마이크 포그라운드 서비스는 **앱이 화면 앞에 있을 때만 시작 가능**.
> 따라서 백그라운드 조작(알림·타일·잠금 모드)은 '끄기→켜기'가 아니라 **음소거/해제**로 설계했다.
> 타일에서 꺼진 마이크를 켤 때는 앱을 열면서(onResume) 시작한다.

---

## 5. 오디오 엔진 (`AudioEngine.kt`)

### 5.1 설정값
| 항목 | 값 | 이유 |
|------|----|------|
| 샘플레이트 | 기기 기본값 (`PROPERTY_OUTPUT_SAMPLE_RATE`, 보통 48000) | 리샘플링 지연 방지 |
| 채널 / 포맷 | 모노 / PCM 16bit | 처리량 절감, Sonic 호환 |
| 버퍼 | `getMinBufferSize`, 처리 단위 `PROPERTY_OUTPUT_FRAMES_PER_BUFFER` | 저지연 |
| 입력 소스 | `VOICE_PERFORMANCE` | 노래방/라이브용 저지연 소스 |
| 입력 장치 | **`TYPE_BUILTIN_MIC` 고정** (`setPreferredDevice`) | 이어폰 연결 시 이어폰 마이크로 바뀌는 것 방지 |
| 출력 용도 | `USAGE_MEDIA`, `CONTENT_TYPE_MUSIC` | 유튜브와 같은 미디어 볼륨 |
| 출력 모드 | `PERFORMANCE_MODE_LOW_LATENCY` | 저지연 |

### 5.2 동작
- 오디오 스레드(`THREAD_PRIORITY_URGENT_AUDIO`)에서 read → `EffectChain.process` → write 반복
- 블록마다 입력 피크 레벨을 계산해 UI 레벨 미터에 제공 (50ms 폴링)
- `AudioRecord`/`AudioTrack` 생성 실패, `read()` 음수(통화 등으로 마이크 점유) → 엔진 정지 + 화면 안내

### 5.3 오디오 포커스 (중요)
- **`requestAudioFocus()`를 호출하지 않는다.** 통화 모드(`setMode`)·SCO도 사용하지 않는다.
- 다른 앱 소리와 내 출력은 시스템 믹서가 자동으로 섞어 준다.

---

## 6. 이펙트 체인 (`EffectChain.kt`)

처리 순서:
**피치(+변조 오프셋) → 노이즈 게이트 → 게인(+페이드인·음소거) → EQ → 컴프레서 → 코러스 → 변조(로봇/전화기) → 에코 → 리버브 → 소프트 리미터**

- 노이즈 게이트는 게인과 무관하게 **원 입력 레벨**로 판단하도록 게인 앞에 둔다.
- 피치를 제외한 모든 단계는 **추가 지연 없음** (look-ahead 없음, 원음 즉시 통과).
- 파라미터는 UI 스레드에서 `@Volatile` 필드로 쓰고 오디오 스레드에서 읽는다.
- 게인은 샘플 단위 스무딩(슬라이더/음소거 시 잡음 방지).

| 단계 | 파일 | 내용 |
|------|------|------|
| 피치 | `PitchShifter.kt` | Sonic, 반음→배율 `2^(st/12)`. **0 반음이면 바이패스** |
| 노이즈 게이트 | `NoiseGate.kt` | 문턱 -45 dBFS, attack 2ms, hold 120ms, release 150ms |
| 페이드인 | `EffectChain.kt` | 켤 때 0→1, 300ms 선형 |
| 3밴드 EQ | `Equalizer3Band.kt` | 로우 셸프 200Hz / 피킹 1kHz / 하이 셸프 5kHz, ±12dB (RBJ Biquad) |
| 컴프레서 | `Compressor.kt` | 세기 1개로 문턱(-6~-30dB)·비율(1~6:1)·메이크업 연동, attack 5ms / release 120ms |
| 코러스 | `Chorus.kt` | 22±7ms LFO 0.8Hz 딜레이를 원음에 혼합 |
| 목소리 변조 | `VoiceChanger.kt` | 헬륨 +8 / 저음괴물 -8 반음(톤과 합산, ±12 제한), 로봇 = 55Hz 링 모듈레이션, 전화기 = 400~3000Hz 대역 + 약한 포화 |
| 에코 | `Echo.kt` | 280ms, 피드백 0.35 |
| 리버브 | `Reverb.kt` | Schroeder: 콤 4 + 올패스 2 |
| 리미터 | `EffectChain.softClip` | 3차 소프트 클리퍼 `x(1.5-0.5x²)`, [-1,1] |

> 피치 시프트는 구조상 수십 ms 지연이 추가된다. 0 반음(변조 없음)일 때는 반드시 바이패스.

---

## 7. 포그라운드 서비스

### MicService
- `startForeground(..., FOREGROUND_SERVICE_TYPE_MICROPHONE)` 후 엔진 시작. 실패 시 안내 문구.
- 인텐트 액션: 시작(기본) / `ACTION_STOP` / `ACTION_TOGGLE_MUTE`
- 알림(채널 "mic", IMPORTANCE_LOW): 제목 "🎤 마이크 켜짐" 또는 "🔇 음소거 중", 버튼 **[음소거|음소거 해제] [끄기]**, 탭하면 앱 열기
- `ACTION_AUDIO_BECOMING_NOISY` 수신(유선/블루투스 이어폰 분리) → 즉시 정지 + "이어폰이 분리되어 마이크를 껐어요" 안내
- 상태는 companion `StateFlow`로 노출: `running`, `muted`, `errors`
- ViewModel ↔ Service는 `bindService`로 연결해 설정값을 `engine.effects`에 실시간 반영

### MicTileService (빠른 설정 타일)
| 상태 | 탭 동작 | 타일 표시 |
|------|---------|-----------|
| 꺼짐 | 앱을 열면서 자동 시작 (`EXTRA_AUTO_START`, Android 14+는 `startActivityAndCollapse(PendingIntent)`) | 비활성 · "꺼짐" |
| 켜짐 | 음소거 | 활성 · "켜짐" |
| 음소거 | 음소거 해제 | 비활성 · "음소거" |

---

## 8. UI (Compose)

### 8.1 메인 화면 구성

```
┌───────────────────────────────┐
│        🎤 노래방 마이크           │
│      ( 큰 원형 ON/OFF )          │
│  상태: 켜짐 · 이어폰 연결됨        │
│  [입력 레벨 미터 ▮▮▮▮▯▯]         │
│  [🔇 음소거] [🔒 잠금 모드]  (켜짐일 때) │
│  (오류/출력 장치 안내 카드)         │
│                               │
│  [노래 제목____] [유튜브에서 찾기]  │
│               유튜브와 같이 쓰는 법 │
│  마이크 볼륨   ━━━━●━━  150%      │
│  (스피커일 때) 상한(200%) 해제 ⏻   │
│  내 목소리 톤  ━━━●━━━━   +2      │
│  내 목소리만 바뀌어요 [0으로 초기화] │
│  에코        ━●━━━━━━   15%      │
│  리버브      ━━●━━━━━   25%      │
│  프리셋: [기본][노래방][콘서트홀]    │
│  목소리 변조: [없음][헬륨][저음괴물][로봇][전화기] │
│  ▼ 고급 설정 (EQ · 컴프레서 · 코러스) │
│  ⚠️ 스피커 사용 시 하울링 주의       │
├───────────────────────────────┤
│         [ 하단 배너 광고 ]          │
└───────────────────────────────┘
```

### 8.2 잠금 모드 (`LockOverlay`)
- 화면 전체를 어둡게 덮고 모든 터치 차단, 화면 꺼짐 방지, 뒤로 가기 무시
- **길게 누르기 → 음소거/해제** (진동 피드백), **위로 밀기(160dp) → 잠금 해제**
- 마이크가 꺼지면 자동 해제 (사용자가 갇히지 않게)

### 8.3 프리셋 (`Preset`) — 게인·톤·에코·리버브만 변경 (변조·EQ 등은 유지)
| 이름 | 게인 | 톤 | 에코 | 리버브 |
|------|------|----|------|--------|
| 기본 | 150% | 0 | 0% | 0% |
| 노래방 | 180% | 0 | 15% | 30% |
| 콘서트홀 | 160% | 0 | 5% | 60% |

### 8.4 유튜브 보조
- "유튜브에서 찾기": 곡명 + "노래방" 검색어로 유튜브 앱 검색(없으면 브라우저). 이미 노래방/karaoke/MR/inst 포함 시 중복 추가 안 함, 100자 제한
- 분할 화면 안내 다이얼로그: 첫 실행 1회 자동 표시 + "유튜브와 같이 쓰는 법"으로 다시 보기

### 8.5 테마
- 항상 라이트 (`dynamicLightColorScheme` / `lightColorScheme`), 상태바·내비바 아이콘 어둡게, `forceDarkAllowed=false`

---

## 9. 설정 저장 (DataStore)

```kotlin
data class MicSettings(
    val gain: Float = 1.5f,
    val pitch: Float = 0f,
    val echo: Float = 0f,
    val reverb: Float = 0.25f,
    val speakerLimitOff: Boolean = false,
    val eqLow: Float = 0f, val eqMid: Float = 0f, val eqHigh: Float = 0f,   // ±12 dB
    val compressor: Float = 0.3f,
    val chorus: Float = 0f,
    val voice: VoiceEffect = VoiceEffect.NONE,
)
```
- 모든 변경은 `MicViewModel.update()` 한 곳을 거친다: 범위 정규화(`sanitized`) → 출력 장치별 게인 상한 → 엔진 즉시 반영
- DataStore 저장은 300ms 디바운스, 앱 시작 시 로드 후 엔진에 적용
- 별도 키: `split_guide_shown` (분할 화면 안내 표시 여부)

---

## 10. 하울링 / 출력 장치 처리

| 상황 | 처리 |
|------|------|
| 폰 스피커 출력 | 안내 카드 + 게인 상한 200% (스위치로 해제 가능). 스피커로 바뀌는 순간 즉시 상한 적용 |
| 유선 이어폰 | 최적. 상한 해제 |
| 블루투스 | "블루투스는 지연이 커서 목소리가 늦게 들릴 수 있어요" 안내 |
| 이어폰 분리 | **마이크 자동 정지** + 안내 (스피커 하울링 방지) |
| 무음 구간 | 노이즈 게이트로 출력 차단 → 잡음·하울링 고리 차단 |

- `registerAudioDeviceCallback`으로 출력 장치 변경 감지 (판정 우선순위: 유선 > 블루투스 > 스피커)
- 하울링 자동 감지는 1차 범위에서 제외 (긴 고음 오탐 위험)

---

## 11. 개발 단계 (마일스톤)

| 단계 | 내용 | 완료 기준 | 상태 |
|------|------|-----------|------|
| M1 | 권한 + AudioEngine (패스스루) | 말하면 이어폰에서 들림 | ✅ 구현 · 실기기 확인 필요 |
| M2 | 게인 + 리미터 + Compose 메인 화면 | 볼륨 슬라이더 동작, 소리 찢어짐 없음 | ✅ 구현 · 유닛 테스트 |
| M3 | 포그라운드 서비스 + 알림 끄기 버튼 | 유튜브 화면에서도 계속 동작 | ✅ 구현 · 실기기 확인 필요 |
| M4 | 유튜브 공존 검증 | 유튜브 재생 유지, 두 소리 동시 출력 | ⏳ 실기기 확인 필요 |
| M5 | 에코 / 리버브 | 노래방 울림 확인 | ✅ 구현 · 유닛 테스트 |
| M6 | 피치 시프트 (Sonic) | ±12 반음 동작, 0일 때 바이패스 | ✅ 구현 · 유닛 테스트 |
| M7 | DataStore + 프리셋 + 출력 장치 안내 | 재실행 시 설정 유지 | ✅ 구현 · 유닛 테스트 |
| M8 | (선택) 지연 개선: Oboe로 엔진 교체 | 지연 체감 감소 | ⬜ 미착수 |
| M9 | 안전장치: 이어폰 분리 자동 정지, 노이즈 게이트, 페이드인 | 하울링·잡음·팝 노이즈 없음 | ✅ 구현 · 유닛 테스트 |
| M10 | 이펙트: EQ, 컴프레서, 코러스, 목소리 변조 4종 | 추가 지연 없음 | ✅ 구현 · 유닛 테스트 |
| M11 | 무시선 조작: 알림 음소거, 잠금 모드, 빠른 설정 타일 | 유튜브 화면에서 음소거/해제 | ✅ 구현 · 실기기 확인 필요 |
| M12 | 유튜브 보조: 검색, 분할 화면 안내, '내 목소리 톤' 명칭 | 반주 키 오해 방지 | ✅ 구현 · 유닛 테스트 |
| M13 | 광고: 하단 배너, 마이크 ON 중 로드 금지, 잠금 시 숨김 | 전면/동영상 광고 없음 | ✅ 구현 (테스트 광고 ID) |
| M14 | 스토어 준비: 아이콘, 개인정보처리방침, 제출 체크리스트 | Play Console 제출 가능 | 🟡 문서 완료 · AdMob ID/연락처/서명 키 입력 필요 |

### 유닛 테스트 (46개, `app/src/test`)
EffectChain 5 · Echo/Reverb/피치배율 5 · 안전장치 4 · 새 이펙트 9 · 출력 경로 5 · 입력 장치 3 · 설정/프리셋 6 · 유튜브 검색어 5 · 광고 규칙 3 · 기본 1

---

## 12. 테스트 체크리스트 (실기기)

- [ ] 권한 거부 → 안내 화면 정상 표시, 설정에서 허용 후 복귀 시 반영
- [ ] 마이크 ON → 유튜브로 전환(또는 분할 화면) → 노래 + 목소리 동시 출력
- [ ] 유튜브가 일시정지/볼륨 줄어듦 없이 계속 재생
- [ ] 이어폰 꽂고 노래 → 폰 내장 마이크로 입력
- [ ] 유선 이어폰 분리 → 자동 정지 + 안내, 크래시 없음
- [ ] 알림 [음소거]/[끄기] 동작
- [ ] 잠금 모드: 길게 눌러 음소거, 위로 밀어 해제, 손바닥 오터치 무시
- [ ] 빠른 설정 타일: 꺼짐→앱 열리며 켜짐, 켜짐→음소거 (Android 14+)
- [ ] 조용할 때 잡음 없음, 켤 때 '퍽' 소리 없음
- [ ] 목소리 변조 4종, EQ·컴프레서·코러스 조작 중 끊김/잡음 없음
- [ ] 마이크 켜진 동안 배너가 새로 바뀌지 않음, 잠금 모드에서 배너 숨김
- [ ] 다크 모드 기기에서도 밝은 화면
- [ ] 전화 수신 시 동작 (마이크 점유 충돌 → 엔진 정지 후 안내)
- [ ] 화면 꺼짐 상태에서도 유지
- [ ] 30분 연속 사용 시 메모리/발열 확인
- [ ] 기기 3종 이상 지연 체감 테스트 (삼성, 픽셀 등)

> 스토어 제출 절차는 `docs/play-console-checklist.md` 참고.

---

## 13. 알려진 한계 / 남은 일

- **지연**: Java `AudioRecord/AudioTrack`는 기기에 따라 지연이 체감될 수 있다 → M8에서 Oboe 적용.
- **블루투스**: 코덱 특성상 150~300ms 지연, 실시간 노래용으로 부적합.
- **피치 시프트 / 헬륨·저음괴물**: 추가 지연 발생 + 큰 폭(±7반음 이상)에서는 음질 저하.
- **유튜브 소리 캡처 불가**: 반주 키 변경·녹음 불가 (범위 외).
- **유튜브 백그라운드 재생**: 프리미엄이 없으면 유튜브가 백그라운드에서 멈춤 → 분할 화면 사용 안내.
- **광고**: AdMob ID 미설정 시 릴리스도 테스트 광고(수익 없음, 빌드 로그 경고). EU 동의(UMP) 미적용 — 한국 출시 기준.
- **빠른 설정 타일**: Android 14+에서 꺼진 마이크는 타일에서 직접 못 켜고 앱을 열어 시작.
- **AdMob API 경고**: `getCurrentOrientationAnchoredAdaptiveBannerAdSize` deprecated 경고 (동작 정상).
