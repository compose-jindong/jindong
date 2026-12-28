import type { ReactNode } from "react";

const labels: Record<string, Record<string, string>> = {
  en: { info: "Note", warn: "Caution", error: "Warning" },
  ko: { info: "참고", warn: "주의", error: "경고" },
};

export function Callout({ type = "info", title, lang, children }: {
  type?: "info" | "warn" | "error";
  title?: ReactNode;
  lang: string;
  children: ReactNode;
}) {
  return (
    <aside className="callout" data-type={type}>
      <strong>{title ?? (labels[lang] ?? labels.en)[type]}</strong>
      <div>{children}</div>
    </aside>
  );
}
