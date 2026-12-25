import type { ReactNode } from "react";
import { RootDocument, siteMetadata } from "@/components/root-document";
import { translatedLanguages } from "@/lib/i18n";

type Props = { params: Promise<{ lang: string }>; children: ReactNode };

export async function generateMetadata({ params }: Props) {
  return siteMetadata((await params).lang);
}

export default async function Layout({ params, children }: Props) {
  const { lang } = await params;
  return <RootDocument lang={lang}>{children}</RootDocument>;
}

export function generateStaticParams() {
  return translatedLanguages.map((lang) => ({ lang }));
}
