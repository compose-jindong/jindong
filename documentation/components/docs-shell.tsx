import { DocsLayout } from "fumadocs-ui/layouts/docs";
import type { ReactNode } from "react";
import { baseOptions } from "@/app/layout.config";
import { DocsBar, SearchButton, SidebarPage } from "@/components/docs-nav";
import { LanguageSwitcher } from "@/components/language-switcher";
import { ThemeToggle } from "@/components/theme-toggle";
import { docsCopy } from "@/lib/docs-copy";
import { homeCopy } from "@/lib/home-copy";
import { localizePath } from "@/lib/i18n";
import { source } from "@/lib/source";

export function DocsShell({ lang, children }: { lang: string; children: ReactNode }) {
  const t = docsCopy(lang);
  const home = localizePath("/", lang);
  const { title } = baseOptions.nav ?? {};
  const footer = (
    <div className="sidebar-foot">
      <a href="https://github.com/compose-jindong/jindong">GitHub</a>
      <LanguageSwitcher />
      <ThemeToggle label={homeCopy(lang).dark} />
    </div>
  );
  return (
    <>
      <a className="skip-link" href="#nd-page">{t.skip}</a>
      <DocsLayout
        tree={source.pageTree[lang]}
        nav={{ title, url: home, component: <DocsBar home={home} title={title} words={{ search: t.search, menu: t.menu }} /> }}
        searchToggle={{ enabled: false }}
        themeSwitch={{ enabled: false }}
        sidebar={{
          collapsible: false,
          // The sidebar is an <aside> unless `as` says otherwise. The option is missing in the types.
          ...{ as: "nav" },
          "aria-label": t.pages,
          banner: <SearchButton label={t.search} />,
          components: { Item: SidebarPage },
          footer,
        }}
      >
        {children}
      </DocsLayout>
    </>
  );
}
