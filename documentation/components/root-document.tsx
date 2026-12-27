import "@/app/main.css";
import { RootProvider } from "fumadocs-ui/provider";
import type { Metadata } from "next";
import { Geist, JetBrains_Mono } from "next/font/google";
import type { ReactNode } from "react";
import icon from "@/app/assets/icon.png";
import iconSvg from "@/app/assets/icon.svg";
import appleIcon from "@/app/assets/apple-icon.png";
import socialEn from "@/app/assets/social-en.jpg";
import socialKo from "@/app/assets/social-ko.jpg";
import { uiTranslations } from "@/lib/i18n";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const jetbrainsMono = JetBrains_Mono({
  variable: "--font-jetbrains-mono",
  subsets: ["latin"],
});

const siteText: Record<string, { title: string; description: string }> = {
  en: {
    title: "Jindong - Declarative Haptic Feedback for KMP",
    description:
      "A declarative haptic feedback library for Compose Multiplatform using Compose Runtime",
  },
  ko: {
    title: "Jindong - KMP용 선언형 햅틱 피드백",
    description:
      "Compose Runtime으로 만든 Compose Multiplatform용 선언형 햅틱 피드백 라이브러리",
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
    <html lang={lang} suppressHydrationWarning>
      <body className={`${geistSans.variable} ${jetbrainsMono.variable} antialiased`}>
        <RootProvider i18n={{ locale: lang, translations: uiTranslations[lang] }}>{children}</RootProvider>
      </body>
    </html>
  );
}
