import type { I18nConfig } from "fumadocs-core/i18n";
import type { Translations } from "fumadocs-ui/contexts/i18n";

export const i18n: I18nConfig = {
  defaultLanguage: "en",
  languages: ["en", "ko"],
  // Contributors can add: 'zh', 'ja', etc.
  // English: /docs, Others: /ko/docs
  hideLocale: "default-locale",
};

export const translatedLanguages = i18n.languages.filter(
  (lang) => lang !== i18n.defaultLanguage,
);

/** Adds the language prefix to a site path such as `/docs`. The default language has no prefix. */
export function localizePath(path: string, lang: string): string {
  if (lang === i18n.defaultLanguage) return path;
  return path === "/" ? `/${lang}` : `/${lang}${path}`;
}

/** Tells search engines that the pages of the languages belong together. */
export function alternates(path: string, lang: string) {
  const address = (to: string) => `/jindong${localizePath(path, to)}`;
  return {
    canonical: address(lang),
    languages: Object.fromEntries([...i18n.languages.map((to) => [to, address(to)]), ["x-default", address(i18n.defaultLanguage)]]),
  };
}

export const languageNames: Record<string, string> = {
  en: "English",
  ko: "한국어",
  zh: "中文",
  ja: "日本語",
};

/** Labels of the built-in docs UI. Missing languages and keys fall back to English. */
export const uiTranslations: Record<string, Partial<Translations>> = {
  ko: {
    search: "검색",
    searchNoResult: "검색 결과가 없습니다",
    toc: "이 페이지의 내용",
    tocNoHeadings: "제목이 없습니다",
    lastUpdate: "마지막 수정",
    chooseLanguage: "언어 선택",
    nextPage: "다음",
    previousPage: "이전",
    chooseTheme: "테마",
  },
};
