import type { ReactNode } from "react";
import { DocsShell } from "@/components/docs-shell";
import { i18n } from "@/lib/i18n";

export default function Layout({ children }: { children: ReactNode }) {
  return <DocsShell lang={i18n.defaultLanguage}>{children}</DocsShell>;
}
