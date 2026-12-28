<picture>
  <source media="(max-width: 600px) and (prefers-reduced-motion: reduce) and (prefers-color-scheme: dark)" srcset="public/readme-narrow-dark.svg#still">
  <source media="(max-width: 600px) and (prefers-reduced-motion: reduce)" srcset="public/readme-narrow-light.svg#still">
  <source media="(prefers-reduced-motion: reduce) and (prefers-color-scheme: dark)" srcset="public/readme-wide-dark.svg#still">
  <source media="(prefers-reduced-motion: reduce)" srcset="public/readme-wide-light.svg#still">
  <source media="(max-width: 600px) and (prefers-color-scheme: dark)" srcset="public/readme-narrow-dark.svg">
  <source media="(max-width: 600px)" srcset="public/readme-narrow-light.svg">
  <source media="(prefers-color-scheme: dark)" srcset="public/readme-wide-dark.svg">
  <img src="public/readme-wide-light.svg" width="100%" alt="Pattern code and the wave they make: 100 ms at medium strength, a pause of 50 ms, then 50 ms at strong strength.">
</picture>

# Jindong

**Write it. Feel it.** One haptic pattern that brings Android and iOS closer.

Jindong is a declarative haptics library for Kotlin Multiplatform. Write a vibration as Compose code, and it plays when your state changes. The wave above is drawn from the code next to it: height is strength, width is time.

[Change the code and feel it on the site](https://compose-jindong.github.io/jindong) · [Documentation](https://compose-jindong.github.io/jindong/docs) · [한국어](README.ko.md)

[![Maven Central](https://img.shields.io/maven-central/v/io.github.compose-jindong/jindong-compose?label=Maven%20Central&color=63289a&filter=%21%2A-%2A)](https://central.sonatype.com/artifact/io.github.compose-jindong/jindong-compose)
[![Apache License 2.0](https://img.shields.io/badge/license-Apache%202.0-63289a)](LICENSE)

A pattern can follow any value that changes, such as a slider or a spring:

https://github.com/user-attachments/assets/4b33042a-a55c-4413-813f-b0f32710e21e

## Install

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

Jindong works on Android 8.0 (API 26) or later and iOS 14 or later. There is nothing to set up on either platform, because the library already declares the Android vibration permission.

## Your first haptic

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
            Text("Tap me")
        }
    }
}
```

Simulators and emulators don't vibrate, so run this on a real phone and tap the button.

Like `LaunchedEffect`, `Jindong` watches `taps` and plays the pattern when it changes. Without `playOnInitialComposition = false`, it also plays once when the screen opens.

## What you can write

| Code | What it does |
|---|---|
| `Haptic(50.ms, HapticIntensity.LIGHT)` | Vibrates once, for the time and at the strength you set |
| `Delay(30.ms)` | Pauses for the time you set |
| `Repeat(3) { }` | Repeats the same haptic |
| `RepeatWithIndex(5) { index -> }` | Repeats, and can get stronger or softer each time |
| `Clip(pattern)` | Plays a pattern you built earlier |

You can also [slow a pattern down, soften it, or play it backward](https://compose-jindong.github.io/jindong/docs/api/jindong-core/pattern-transforms). To use Jindong without Compose, add only [`jindong-core`](https://compose-jindong.github.io/jindong/docs/api/jindong-core/core-api).

Jindong sends the same timing and strength to Android and iOS, but every phone has a different motor, so a pattern won't feel exactly the same on all of them. Some Android phones can't vary the strength at all.

## 2.0 alpha

2.0 adds short taps and curves (`Transient`, `Continuous`), ready-made patterns, haptics for sliders and animations, a real-time player, and a test module. You can [try the alpha](https://compose-jindong.github.io/jindong/docs/guide/alpha-2) now. It can still change, so stay on 1.x for apps you ship.

## Learn more

- [Get started](https://compose-jindong.github.io/jindong/docs/guide/getting-started)
- [When a pattern plays](https://compose-jindong.github.io/jindong/docs/guide/reactive-contract)
- [API reference](https://compose-jindong.github.io/jindong/docs/api/jindong-compose/jindong)

Jindong was featured in [Kotlin Weekly](https://kotlinweekly.net/) #493 and #496, and in [Android Weekly #710](https://androidweekly.net/issues/issue-710).

*Jindong* (진동, [tɕindoŋ]) is the Korean word for vibration.

## License

[Apache License 2.0](LICENSE). Copyright 2026 compose-jindong.
