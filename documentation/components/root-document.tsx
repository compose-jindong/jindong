import "@/app/main.css";
import { RootProvider } from "fumadocs-ui/provider";
import type { Metadata } from "next";
import { Geist, JetBrains_Mono } from "next/font/google";
import type { ReactNode } from "react";
import icon from "@/app/assets/icon.png";
import appleIcon from "@/app/assets/apple-icon.png";
import { uiTranslations } from "@/lib/i18n";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const jetbrainsMono = JetBrains_Mono({
  variable: "--font-jetbrains-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: {
    template: "%s | Jindong",
    default: "Jindong - Declarative Haptic Feedback for KMP",
  },
  description:
    "A declarative haptic feedback library for Compose Multiplatform using Compose Runtime",
  icons: {
    icon: icon.src,
    apple: appleIcon.src,
    shortcut: icon.src,
  },
};

export function RootDocument({ lang, children }: { lang: string; children: ReactNode }) {
  return (
    <html lang={lang} suppressHydrationWarning>
      <body className={`${geistSans.variable} ${jetbrainsMono.variable} antialiased`}>
        <RootProvider i18n={{ locale: lang, translations: uiTranslations[lang] }}>{children}</RootProvider>
      </body>
    </html>
  );
}
