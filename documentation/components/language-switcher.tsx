"use client";

import { useParams, usePathname } from "next/navigation";
import { i18n, languageNames, localizePath } from "@/lib/i18n";

/** Links to this page in the other languages. */
export function LanguageSwitcher() {
  const params = useParams();
  const pathname = usePathname();
  const current = (params.lang as string) || i18n.defaultLanguage;
  const path = current === i18n.defaultLanguage ? pathname : pathname.slice(current.length + 1) || "/";

  return i18n.languages
    .filter((lang) => lang !== current)
    .map((lang) => (
      // A full page load, because each language has its own root layout.
      <a key={lang} className="language-link" lang={lang} hrefLang={lang} href={`/jindong${localizePath(path, lang)}`}>
        {languageNames[lang] ?? lang}
      </a>
    ));
}
