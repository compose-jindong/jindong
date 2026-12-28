import Image from "next/image";
import Link from "next/link";
import logo from "@/app/assets/icon.svg";
import { LanguageSwitcher } from "@/components/language-switcher";
import { SiteMenu } from "@/components/site-menu";
import { ThemeToggle } from "@/components/theme-toggle";
import type { HomeCopy } from "@/lib/home-copy";
import { localizePath } from "@/lib/i18n";

export function SiteHeader({ lang, t }: { lang: string; t: HomeCopy }) {
  const links = (
    <>
      <Link prefetch={false} href={localizePath("/docs", lang)}>{t.docs}</Link>
      <Link prefetch={false} href={localizePath("/docs/recipes", lang)}>{t.recipes}</Link>
      <Link prefetch={false} href={localizePath("/docs/api/jindong-compose/jindong", lang)}>{t.api}</Link>
      <a href="https://github.com/compose-jindong/jindong">GitHub</a>
      <LanguageSwitcher />
    </>
  );
  return (
    <header className="site-header">
      <a className="skip-link" href="#content">{t.skip}</a>
      <Link prefetch={false} href={localizePath("/", lang)} className="site-name">
        <Image src={logo} alt="" width={28} height={28} priority />
        Jindong
      </Link>
      <div className="site-tools">
        <nav className="site-links" aria-label={t.siteLinks}>{links}</nav>
        <ThemeToggle label={t.dark} />
        <SiteMenu label={t.menu}>{links}</SiteMenu>
      </div>
    </header>
  );
}
