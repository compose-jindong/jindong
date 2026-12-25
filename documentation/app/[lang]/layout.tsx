import type { ReactNode } from "react";
import { RootDocument, metadata } from "@/components/root-document";
import { translatedLanguages } from "@/lib/i18n";

export { metadata };

type Props = { params: Promise<{ lang: string }>; children: ReactNode };

export default async function Layout({ params, children }: Props) {
  const { lang } = await params;
  return <RootDocument lang={lang}>{children}</RootDocument>;
}

export function generateStaticParams() {
  return translatedLanguages.map((lang) => ({ lang }));
}
