import type { ReactNode } from "react";
import { RootDocument, metadata } from "@/components/root-document";
import { i18n } from "@/lib/i18n";

export { metadata };

export default function Layout({ children }: { children: ReactNode }) {
  return <RootDocument lang={i18n.defaultLanguage}>{children}</RootDocument>;
}
