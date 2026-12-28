import tagline from "./tagline.json";

const en = {
  title: tagline.en.main.split(/(?<=\.) /),
  sub: tagline.en.sub,
  what: "Declarative haptics library for Kotlin Multiplatform",
  invite: "Change the code and the wave follows.",
  start: "Get started",
  recipes: "Recipes",
  docs: "Docs",
  api: "API",
  skip: "Skip to content",
  dark: "Dark theme",
  menu: "Menu",
  siteLinks: "Site",
  footerLinks: "More",
  presetsLabel: "Example patterns",
  presets: ["Double tap", "Success", "Error", "Fade out"],
  installTitle: "Add one line",
  installBody: "Works on Android 8.0 (API 26) or later and iOS 14 or later.",
  installMore: "Setup for each platform",
  copy: "Copy",
  copied: "Copied",
  demoTitle: "See it in an app",
  demoBody: "A pattern you edit in the app, a slider that ticks, and a spring you can feel. The sand jumps at every haptic.",
  demoAlt: "Sample app with a volume slider. Beside it is the code, Jindong(notch) { Haptic(20.ms) }, which plays one haptic each time the slider passes a notch.",
  demoPlay: "Play video",
  demoPause: "Pause video",
  demoNote: ["The code in the video also plays once when the screen opens. Add ", "playOnInitialComposition = false", " to turn that off."],
  phonesTitle: "The same pattern on two phones",
  phonesBody:
    "Jindong turns your code into one timeline, then converts it to the format each platform expects. Timing and strength stay the same, but the motors differ, so it won't feel exactly the same on both.",
  androidTitle: "Android gets a list of times and strengths",
  androidBody: "Each entry says how long to vibrate and how hard. If the motor can vary its strength, the first few milliseconds of the pause after a haptic play softly so that the motor doesn't keep ringing.",
  iosTitle: "iOS gets Core Haptics events",
  iosBody: "Each haptic becomes one event with the same start time, length, and strength.",
  stateTitle: "It plays when your state changes",
  stateBody:
    "Like LaunchedEffect, Jindong watches the values you pass as keys and plays the pattern when one changes. When you leave the screen, the haptic stops too.",
  stateButton: "Like",
  stateLink: "When a pattern plays",
  stateCount: (count: number) => `likes = ${count}`,
  recipesTitle: "Start from a recipe",
  recipesAll: "All recipes",
  footer: "Jindong (진동) is the Korean word for vibration.",
  license: "Apache License 2.0",
};

export type HomeCopy = typeof en;

const ko: HomeCopy = {
  title: tagline.ko.main.split(/(?<=대로) /),
  sub: tagline.ko.sub,
  what: "Kotlin Multiplatform 선언형 햅틱 라이브러리",
  invite: "숫자를 고치면 파동이 따라 움직입니다.",
  start: "시작하기",
  recipes: "레시피",
  docs: "문서",
  api: "API",
  skip: "본문으로 건너뛰기",
  dark: "어두운 화면",
  menu: "메뉴",
  siteLinks: "사이트",
  footerLinks: "더 보기",
  presetsLabel: "예제 패턴",
  presets: ["두 번 톡톡", "성공", "오류", "잦아들기"],
  installTitle: "한 줄만 추가하면 됩니다",
  installBody: "Android 8.0(API 26)과 iOS 14 이상에서 울립니다.",
  installMore: "플랫폼별 설정 보기",
  copy: "복사",
  copied: "복사했습니다",
  demoTitle: "앱에서는 이렇게 울립니다",
  demoBody: "앱에서 코드의 숫자를 고치고, 슬라이더를 끌고, 스프링을 미는 영상입니다. 진동이 울릴 때마다 모래가 튑니다.",
  demoAlt: "음량 슬라이더가 있는 샘플 앱. 옆에는 슬라이더가 눈금을 지날 때마다 한 번 울리는 코드 Jindong(notch) { Haptic(20.ms) }가 있습니다.",
  demoPlay: "영상 재생",
  demoPause: "영상 멈춤",
  demoNote: ["영상의 코드는 화면이 열릴 때도 한 번 울립니다. ", "playOnInitialComposition = false", "를 넣으면 울리지 않습니다."],
  phonesTitle: "두 휴대폰에서 같은 패턴이 울립니다",
  phonesBody:
    "Jindong은 코드로 적은 패턴을 시간표 하나로 만든 다음 Android와 iOS에 맞는 형태로 바꿔 전합니다. 시간과 세기는 그대로지만 모터가 서로 달라서 느낌이 완전히 같지는 않습니다.",
  androidTitle: "Android에는 시간과 세기의 목록으로",
  androidBody: "구간마다 시간과 세기를 차례로 적은 목록을 건넵니다. 세기를 조절할 수 있는 모터에서는 진동 뒤에 오는 쉬는 시간의 처음 몇 밀리초를 약하게 울려서 떨림이 남지 않게 합니다.",
  iosTitle: "iOS에는 Core Haptics 이벤트로",
  iosBody: "진동 하나를 이벤트 하나로 만들고 시작 시각과 길이, 세기를 그대로 담습니다.",
  stateTitle: "상태가 바뀌면 울립니다",
  stateBody: "Jindong은 LaunchedEffect처럼 키로 넣은 값을 지켜보다가 값이 바뀌면 패턴을 울립니다. 화면을 떠나면 울리던 진동도 멈춥니다.",
  stateButton: "좋아요",
  stateLink: "언제 울리는지 알아보기",
  stateCount: (count) => `likes = ${count}`,
  recipesTitle: "레시피로 시작하기",
  recipesAll: "레시피 모두 보기",
  footer: "Jindong은 ‘진동’을 로마자로 적은 이름입니다.",
  license: "Apache License 2.0",
};

export const homeCopy = (lang: string): HomeCopy => (lang === "ko" ? ko : en);

export const patterns = {
  doubleTap: `Jindong(taps) {
    Haptic(100.ms)
    Delay(50.ms)
    Haptic(50.ms, HapticIntensity.STRONG)
}`,
  success: `Jindong(saved) {
    Haptic(50.ms, HapticIntensity.MEDIUM)
    Delay(50.ms)
    Haptic(100.ms, HapticIntensity.STRONG)
}`,
  error: `Jindong(errors) {
    Repeat(3) {
        Haptic(80.ms, HapticIntensity.HIGH)
        Delay(50.ms)
    }
}`,
  fadeOut: `Jindong(closed) {
    RepeatWithIndex(5) { index ->
        val fade = 1f - index * 0.2f
        Haptic(50.ms, HapticIntensity.Custom(fade))
        Delay(30.ms)
    }
}`,
};
