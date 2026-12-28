<picture>
  <source media="(max-width: 600px) and (prefers-reduced-motion: reduce) and (prefers-color-scheme: dark)" srcset="public/readme-narrow-dark.svg#still">
  <source media="(max-width: 600px) and (prefers-reduced-motion: reduce)" srcset="public/readme-narrow-light.svg#still">
  <source media="(prefers-reduced-motion: reduce) and (prefers-color-scheme: dark)" srcset="public/readme-wide-dark.svg#still">
  <source media="(prefers-reduced-motion: reduce)" srcset="public/readme-wide-light.svg#still">
  <source media="(max-width: 600px) and (prefers-color-scheme: dark)" srcset="public/readme-narrow-dark.svg">
  <source media="(max-width: 600px)" srcset="public/readme-narrow-light.svg">
  <source media="(prefers-color-scheme: dark)" srcset="public/readme-wide-dark.svg">
  <img src="public/readme-wide-light.svg" width="100%" alt="패턴 코드와 그 코드가 만드는 파동. 중간 세기로 100ms 울리고 50ms 쉰 다음, 강하게 50ms 울립니다.">
</picture>

# 진동 Jindong

**적은 대로 느낄 수 있게.** Android와 iOS의 거리를 좁히는 하나의 진동 패턴.

Jindong은 Kotlin Multiplatform 선언형 햅틱 라이브러리입니다. 진동을 Compose 코드로 적어 두면 상태가 바뀔 때 울립니다. 위 그림의 파동은 함께 적힌 코드를 실제로 계산해서 그린 것으로 높이는 세기를, 너비는 시간을 나타냅니다.

[사이트에서 직접 고치며 느껴 보기](https://compose-jindong.github.io/jindong/ko) · [문서](https://compose-jindong.github.io/jindong/ko/docs) · [English](README.md)

[![Maven Central](https://img.shields.io/maven-central/v/io.github.compose-jindong/jindong-compose?label=Maven%20Central&color=63289a&filter=%21%2A-%2A)](https://central.sonatype.com/artifact/io.github.compose-jindong/jindong-compose)
[![Apache License 2.0](https://img.shields.io/badge/license-Apache%202.0-63289a)](LICENSE)

슬라이더나 스프링처럼 값이 바뀌는 것이면 무엇이든 따라 울릴 수 있습니다.

https://github.com/user-attachments/assets/4b33042a-a55c-4413-813f-b0f32710e21e

## 설치

```kotlin
// build.gradle.kts
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.compose-jindong:jindong-compose:1.3.0")
        }
    }
}
```

Android 8.0(API 26)과 iOS 14 이상에서 울립니다. Android에 필요한 진동 권한은 라이브러리에 들어 있으므로 두 플랫폼 모두 따로 설정할 것이 없습니다.

## 첫 진동 울리기

```kotlin
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import io.github.compose.jindong.Jindong
import io.github.compose.jindong.JindongProvider
import io.github.compose.jindong.core.model.HapticIntensity
import io.github.compose.jindong.core.ms
import io.github.compose.jindong.dsl.*

@Composable
fun App() {
    var taps by remember { mutableStateOf(0) }

    JindongProvider {
        Jindong(taps, playOnInitialComposition = false) {
            Haptic(100.ms)
            Delay(50.ms)
            Haptic(50.ms, HapticIntensity.STRONG)
        }

        Button(onClick = { taps++ }) {
            Text("눌러 보세요")
        }
    }
}
```

시뮬레이터와 에뮬레이터는 진동하지 않으니 실제 휴대폰에서 실행하고 버튼을 눌러 보세요.

`Jindong`은 `LaunchedEffect`처럼 `taps` 값을 지켜보다가 값이 바뀌면 패턴을 울립니다. `playOnInitialComposition = false`를 빼면 화면이 열릴 때도 한 번 울립니다.

## 패턴 적기

| 코드 | 하는 일 |
|---|---|
| `Haptic(50.ms, HapticIntensity.LIGHT)` | 정한 길이와 세기로 한 번 울립니다 |
| `Delay(30.ms)` | 정한 시간만큼 쉽니다 |
| `Repeat(3) { }` | 같은 진동을 되풀이합니다 |
| `RepeatWithIndex(5) { index -> }` | 되풀이하면서 점점 세지거나 잦아들게 할 수 있습니다 |
| `Clip(pattern)` | 미리 만들어 둔 패턴을 넣습니다 |

만들어 둔 패턴을 [더 느리게, 더 약하게 바꾸거나 거꾸로 뒤집을 수도 있습니다](https://compose-jindong.github.io/jindong/ko/docs/api/jindong-core/pattern-transforms). Compose 없이 쓰려면 `jindong-compose` 대신 [`jindong-core`](https://compose-jindong.github.io/jindong/ko/docs/api/jindong-core/core-api)를 추가하세요.

Jindong은 시간과 세기를 Android와 iOS에 똑같이 전하지만 휴대폰마다 모터가 달라서 느낌까지 똑같지는 않습니다. Android 휴대폰 가운데는 모터의 세기를 조절하지 못하는 것도 있습니다.

## 2.0 알파

2.0에는 짧은 탭과 곡선(`Transient`, `Continuous`), 바로 쓰는 패턴, 슬라이더와 애니메이션에 맞춘 햅틱, 실시간 재생, 테스트 모듈이 새로 들어갑니다. 지금 [알파로 먼저 써 볼 수 있습니다](https://compose-jindong.github.io/jindong/ko/docs/guide/alpha-2). 다만 아직 바뀔 수 있으니 출시하는 앱에는 1.x를 쓰세요.

## 더 알아보기

- [시작하기](https://compose-jindong.github.io/jindong/ko/docs/guide/getting-started)
- [언제 울리는지](https://compose-jindong.github.io/jindong/ko/docs/guide/reactive-contract)
- [API 레퍼런스](https://compose-jindong.github.io/jindong/ko/docs/api/jindong-compose/jindong)

Jindong은 [Kotlin Weekly](https://kotlinweekly.net/) #493, #496과 [Android Weekly #710](https://androidweekly.net/issues/issue-710)에 소개되었습니다.

## 라이선스

[Apache License 2.0](LICENSE). Copyright 2026 compose-jindong.
