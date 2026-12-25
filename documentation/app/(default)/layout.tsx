import type { ReactNode } from "react";
import { RootDocument, siteMetadata } from "@/components/root-document";
import { i18n } from "@/lib/i18n";

export const metadata = siteMetadata(i18n.defaultLanguage);

export default function Layout({ children }: { children: ReactNode }) {
  return <RootDocument lang={i18n.defaultLanguage}>{children}</RootDocument>;
}
