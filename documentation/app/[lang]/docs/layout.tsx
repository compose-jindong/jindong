import type { ReactNode } from "react";
import { DocsShell } from "@/components/docs-shell";

type Props = { params: Promise<{ lang: string }>; children: ReactNode };

export default async function Layout({ params, children }: Props) {
  const { lang } = await params;
  return <DocsShell lang={lang}>{children}</DocsShell>;
}
