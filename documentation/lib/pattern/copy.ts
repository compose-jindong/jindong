import type { Problem, Pulse } from "./engine";

const en = {
  editor: "Pattern code. Edit it and the wave follows.",
  play: "Feel it",
  playing: (summary: string) => `Playing: ${summary}`,
  playAgain: "Feel it again",
  edit: "Edit",
  reset: "Reset",
  copy: "Copy",
  copied: "Copied",
  sound: "Sound",
  waveLabel: (summary: string) => `The wave of this pattern. ${summary}`,
  haptic: (ms: number, strength: number) => `vibration ${ms} ms at ${strength}%`,
  pause: (ms: number) => `pause ${ms} ms`,
  silent: "Nothing vibrates in this pattern.",
  scale: "The taller the wave, the stronger the haptic. Each bar below is one haptic, and the longer the bar, the longer the haptic.",
  slider: { ms: "Time", count: "Count", intensity: "Intensity", number: "Value" },
  touch: {
    android: "Your phone vibrates too. A browser can only turn the motor on and off, so every strength feels about the same here. In an app, they differ.",
    ios: "Browsers on iPhone can't vibrate the phone, so this page shows the pattern instead.",
    other: "This browser can't vibrate your device, so this page shows the pattern instead. Open it on an Android phone to feel it too.",
  },
  line: (line: number, text: string) => `Line ${line}: ${text}`,
  problems: {
    empty: "Write a pattern, for example Haptic(100.ms) inside Jindong(taps) { }.",
    unknown: (word: string) => `“${word}” does not work on this page. Use Haptic, Delay, Repeat, RepeatWithIndex, or Sequence.`,
    unexpected: (word: string) => `“${word}” is not expected here.`,
    end: "The code ends too early.",
    unclosed: "A bracket opens here and does not close.",
    missing: (word: string) => `“${word}” is missing here.`,
    type: "These two values cannot be combined.",
    tooLong: "This pattern is too long for this page. The library itself allows it.",
    "expected.duration": "This needs a time such as 100.ms.",
    "expected.intensity": "This needs a HapticIntensity such as HapticIntensity.STRONG.",
    "expected.number": "This needs a number.",
    "expected.pattern": "This needs a pattern from buildHapticPattern { }.",
    library: (message: string) => `Jindong says: ${message}`,
  } as Record<string, string | ((detail: string) => string)>,
};

export type PatternCopy = typeof en;

const ko: PatternCopy = {
  editor: "패턴 편집기입니다. 고치면 파동도 바뀝니다.",
  play: "느껴 보기",
  playing: (summary) => `울리는 패턴: ${summary}`,
  playAgain: "다시 느껴 보기",
  edit: "고쳐 보기",
  reset: "되돌리기",
  copy: "복사",
  copied: "복사했습니다",
  sound: "소리",
  waveLabel: (summary) => `이 패턴의 파동입니다. ${summary}`,
  haptic: (ms, strength) => `${ms}ms 동안 ${strength}% 세기로 진동`,
  pause: (ms) => `${ms}ms 쉼`,
  silent: "이 패턴은 아무것도 울리지 않습니다.",
  scale: "파동이 높을수록 세게 울립니다. 아래 막대 하나가 진동 하나이며 막대가 길수록 오래 울립니다.",
  slider: { ms: "시간", count: "횟수", intensity: "세기", number: "값" },
  touch: {
    android: "휴대폰도 함께 진동합니다. 브라우저는 모터를 켜고 끌 수만 있어서 여기서는 세기가 비슷하게 느껴집니다. 앱에서는 세기도 달라집니다.",
    ios: "iPhone 브라우저는 진동을 울리지 못해서 그림으로 보여 드립니다.",
    other: "이 브라우저는 진동을 울리지 못해서 그림으로 보여 드립니다. Android 휴대폰에서 열면 손으로도 느낄 수 있습니다.",
  },
  line: (line, text) => `${line}번째 줄: ${text}`,
  problems: {
    empty: "패턴을 적어 주세요. 예: Jindong(taps) { } 안에 Haptic(100.ms)",
    unknown: (word) => `이 페이지에서는 “${word}”를 쓸 수 없습니다. Haptic, Delay, Repeat, RepeatWithIndex, Sequence를 써 보세요.`,
    unexpected: (word) => `여기에 “${word}”가 올 수 없습니다.`,
    end: "코드가 중간에 끝났습니다.",
    unclosed: "여기서 연 괄호가 닫히지 않았습니다.",
    missing: (word) => `여기에 “${word}”가 필요합니다.`,
    type: "두 값을 함께 계산할 수 없습니다.",
    tooLong: "이 페이지에서 그리기에는 패턴이 너무 깁니다. 라이브러리에서는 쓸 수 있습니다.",
    "expected.duration": "100.ms 같은 시간이 필요합니다.",
    "expected.intensity": "HapticIntensity.STRONG 같은 세기가 필요합니다.",
    "expected.number": "숫자가 필요합니다.",
    "expected.pattern": "buildHapticPattern { }으로 만든 패턴이 필요합니다.",
    library: (message) => `Jindong 오류: ${message}`,
  },
};

export const patternCopy = (lang: string): PatternCopy => (lang === "ko" ? ko : en);

export function explain(problem: Problem, source: string, t: PatternCopy): string {
  const text = t.problems[problem.kind] ?? t.problems.unexpected;
  const line = source.slice(0, problem.at).split("\n").length;
  const words = typeof text === "function" ? text(problem.detail) : text;
  return problem.kind === "empty" ? words : t.line(line, words);
}

/** The pattern in words, for screen readers and for pages without graphics. */
export function describe(pulses: readonly Pulse[], t: PatternCopy): string {
  const parts: string[] = [];
  let now = 0;
  for (const { start, duration, intensity } of pulses) {
    if (start > now) parts.push(t.pause(start - now));
    if (duration > 0) parts.push(t.haptic(duration, Math.round(intensity * 100)));
    now = Math.max(now, start + duration);
  }
  if (!pulses.some((pulse) => pulse.intensity > 0)) return t.silent;
  const shown = parts.length > 12 ? [...parts.slice(0, 12), "…"] : parts;
  return `${shown.join(", ")}.`;
}
