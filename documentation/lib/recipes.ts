interface Recipe {
  href: string;
  code: string;
  en: [name: string, when: string];
  ko: [name: string, when: string];
}

const all: Recipe[] = [
  {
    href: "/docs/recipes/taps-and-toggles",
    code: "Haptic(20.ms, HapticIntensity.MEDIUM)",
    en: ["Taps and toggles", "A button, a switch, a tab"],
    ko: ["탭과 스위치", "버튼, 스위치, 탭을 누를 때"],
  },
  {
    href: "/docs/recipes/success-and-error",
    code: "Haptic(50.ms, HapticIntensity.MEDIUM)\nDelay(50.ms)\nHaptic(100.ms, HapticIntensity.STRONG)",
    en: ["Success and error", "A payment, a form, an upload"],
    ko: ["성공과 오류", "결제, 입력 확인, 업로드가 끝났을 때"],
  },
  {
    href: "/docs/recipes/steps-and-limits",
    code: "RepeatWithIndex(5) { index ->\n    Haptic(20.ms, HapticIntensity.Custom(0.2f + index * 0.2f))\n    Delay(60.ms)\n}",
    en: ["Steps and limits", "A slider, a rating, the end of a list"],
    ko: ["단계와 한계", "슬라이더, 별점, 목록의 끝"],
  },
  {
    href: "/docs/recipes/rhythms",
    code: "Repeat(2) {\n    Haptic(60.ms, HapticIntensity.STRONG)\n    Delay(80.ms)\n    Haptic(40.ms, HapticIntensity.MEDIUM)\n    Delay(300.ms)\n}",
    en: ["Rhythms", "A heartbeat, a timer, an incoming call"],
    ko: ["리듬", "심장 박동, 타이머, 걸려 온 전화"],
  },
];

/** The recipe pages, with the pattern that stands for each one. */
export const recipes = (lang: string) =>
  all.map((recipe) => {
    const [name, when] = lang === "ko" ? recipe.ko : recipe.en;
    return { href: recipe.href, code: `Jindong(key) {\n${recipe.code}\n}`, name, when };
  });
