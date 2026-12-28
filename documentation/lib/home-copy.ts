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
  installBody: "Android 8.0 (API 26) and iOS 14, or later.",
  installMore: "Setup for each platform",
  copy: "Copy",
  copied: "Copied",
  phonesTitle: "The same pattern on two phones",
  phonesBody:
    "Jindong turns your code into one timeline. Then it converts that timeline for Android and iOS. The time and the strength stay the same. The motors differ, so the feel is close, not identical.",
  androidTitle: "Android gets steps",
  androidBody: "A list of times and strengths. Where the motor can change its strength, a haptic before a pause fades out over a few milliseconds so that the motor does not keep ringing.",
  iosTitle: "iOS gets events",
  iosBody: "One Core Haptics event for each haptic, with its own time, length, and strength.",
  stateTitle: "It plays when your state changes",
  stateBody:
    "Jindong watches a value, as LaunchedEffect does. Change the value and the pattern plays. Leave the screen and it stops.",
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
  installTitle: "한 줄이면 됩니다",
  installBody: "Android 8.0(API 26), iOS 14부터 울립니다.",
  installMore: "플랫폼별 설정 보기",
  copy: "복사",
  copied: "복사했습니다",
  phonesTitle: "같은 패턴, 두 휴대폰",
  phonesBody:
    "적은 패턴은 시간표 하나가 됩니다. Jindong이 이 시간표를 Android와 iOS에 맞는 형태로 바꿔 전합니다. 시간과 세기는 그대로입니다. 다만 모터가 서로 달라서 느낌은 똑같지 않고, 가깝습니다.",
  androidTitle: "Android에는 단계로",
  androidBody: "시간과 세기를 차례로 적은 목록을 건넵니다. 세기를 조절할 수 있는 모터라면 쉬기 전의 진동은 몇 밀리초 동안 세기를 낮춰 떨림이 남지 않게 합니다.",
  iosTitle: "iOS에는 이벤트로",
  iosBody: "진동 하나가 Core Haptics 이벤트 하나가 됩니다. 시작 시각, 길이, 세기를 그대로 담습니다.",
  stateTitle: "상태가 바뀌면 울립니다",
  stateBody: "LaunchedEffect처럼 키로 넣은 값을 지켜봅니다. 값이 바뀌면 패턴이 울리고, 화면을 떠나면 멈춥니다.",
  stateButton: "좋아요",
  stateLink: "언제 울리는지 알아보기",
  stateCount: (count) => `likes = ${count}`,
  recipesTitle: "레시피로 시작하기",
  recipesAll: "레시피 모두 보기",
  footer: "Jindong은 ‘진동’을 소리 나는 대로 적은 이름입니다.",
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
