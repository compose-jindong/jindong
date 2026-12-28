import "@/app/main.css";
import { RootProvider } from "fumadocs-ui/provider";
import type { Metadata } from "next";
import { Bricolage_Grotesque, Hanken_Grotesk, JetBrains_Mono } from "next/font/google";
import localFont from "next/font/local";
import type { ReactNode } from "react";
import icon from "@/app/assets/icon.png";
import iconSvg from "@/app/assets/icon.svg";
import appleIcon from "@/app/assets/apple-icon.png";
import socialEn from "@/app/assets/social-en.jpg";
import socialKo from "@/app/assets/social-ko.jpg";
import { LazySearch } from "@/components/lazy-search";
import { uiTranslations } from "@/lib/i18n";

const hanken = Hanken_Grotesk({ variable: "--font-hanken", subsets: ["latin"] });
// The typeface of the name in the logo
const bricolage = Bricolage_Grotesque({ variable: "--font-bricolage", subsets: ["latin"] });
const jetbrainsMono = JetBrains_Mono({ variable: "--font-jetbrains-mono", subsets: ["latin"] });
// Pretendard ExtraBold with only the letters of the Korean headings. See app/fonts/README.md.
const headlineKo = localFont({ src: "../app/fonts/headline-ko.woff2", variable: "--font-headline-ko", weight: "800", preload: false });
const fonts = [hanken, bricolage, jetbrainsMono, headlineKo].map((font) => font.variable).join(" ");

const siteText: Record<string, { title: string; description: string }> = {
  en: {
    title: "Jindong - Declarative haptics library for Kotlin Multiplatform",
    description: "Write a vibration as Compose code. The same pattern plays on Android and iOS when your state changes.",
  },
  ko: {
    title: "Jindong - Kotlin Multiplatform 선언형 햅틱 라이브러리",
    description: "진동을 Compose 코드로 적어 두면 상태가 바뀔 때 울립니다. 같은 패턴을 Android와 iOS에서 씁니다.",
  },
};

export function siteMetadata(lang: string): Metadata {
  const { title, description } = siteText[lang] ?? siteText.en;
  const social = lang === "ko" ? socialKo : socialEn;
  return {
    metadataBase: new URL("https://compose-jindong.github.io"),
    openGraph: { images: [{ url: social.src, width: social.width, height: social.height }] },
    twitter: { card: "summary_large_image" },
    title: { template: "%s | Jindong", default: title },
    description,
    icons: {
      icon: [
        { url: icon.src, sizes: "32x32", type: "image/png" },
        { url: iconSvg.src, type: "image/svg+xml" },
      ],
      apple: appleIcon.src,
      shortcut: icon.src,
    },
  };
}

export function RootDocument({ lang, children }: { lang: string; children: ReactNode }) {
  return (
    <html lang={lang} className={fonts} suppressHydrationWarning>
      <body>
        <RootProvider search={{ SearchDialog: LazySearch, preload: false }} i18n={{ locale: lang, translations: uiTranslations[lang] }}>{children}</RootProvider>
      </body>
    </html>
  );
}
