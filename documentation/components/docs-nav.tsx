"use client";

import type { PageTree } from "fumadocs-core/server";
import { useSearchContext } from "fumadocs-ui/contexts/search";
import { useSidebar } from "fumadocs-ui/contexts/sidebar";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { type ReactNode, useEffect, useRef } from "react";
import type { DocsCopy } from "@/lib/docs-copy";

type Words = Pick<DocsCopy, "search" | "menu">;

const SEARCH = "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14ZM20 20l-4-4";
const MENU = "M4 6h16M4 12h16M4 18h16";
const CLOSE = "M6 6l12 12M18 6 6 18";

function Icon({ path }: { path: string }) {
  return (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <path d={path} />
    </svg>
  );
}

/** The bar at the top of the documentation on phones. */
export function DocsBar({ home, title, words }: { home: string; title: ReactNode; words: Words }) {
  const { open, setOpen } = useSidebar();
  const { setOpenSearch } = useSearchContext();
  const trigger = useRef<HTMLButtonElement>(null);

  // The open menu covers the page, so the keyboard must not reach what is behind it.
  useEffect(() => {
    const page = document.getElementById("nd-page");
    if (!open || !page) return;
    page.inert = true;
    const close = (event: KeyboardEvent) => {
      if (event.key !== "Escape") return;
      setOpen(false);
      trigger.current?.focus();
    };
    const desktop = matchMedia("(min-width: 768px)");
    const leave = () => desktop.matches && setOpen(false);
    window.addEventListener("keydown", close);
    desktop.addEventListener("change", leave);
    return () => {
      page.inert = false;
      window.removeEventListener("keydown", close);
      desktop.removeEventListener("change", leave);
    };
  }, [open, setOpen]);

  return (
    <header className="docs-bar">
      <Link prefetch={false} href={home}>{title}</Link>
      <button type="button" className="icon-button" aria-label={words.search} onClick={() => setOpenSearch(true)}>
        <Icon path={SEARCH} />
      </button>
      <button ref={trigger} type="button" className="icon-button" aria-label={words.menu} aria-expanded={open} aria-controls="nd-sidebar" onClick={() => setOpen(!open)}>
        <Icon path={open ? CLOSE : MENU} />
      </button>
    </header>
  );
}

export function SearchButton({ label }: { label: string }) {
  const { setOpenSearch } = useSearchContext();
  return (
    <button type="button" className="search-button" aria-keyshortcuts="Meta+K Control+K" onClick={() => setOpenSearch(true)}>
      <Icon path={SEARCH} />
      {label}
    </button>
  );
}

export function SidebarPage({ item }: { item: PageTree.Item }) {
  const current = usePathname() === item.url;
  const link = useRef<HTMLAnchorElement>(null);

  // The list is longer than the screen. `scrollIntoView` would also move the page.
  useEffect(() => {
    const list = link.current?.closest("[data-radix-scroll-area-viewport]");
    if (!current || !link.current || !list) return;
    const { top, bottom, height } = list.getBoundingClientRect();
    const row = link.current.getBoundingClientRect();
    if (row.top < top || row.bottom > bottom) list.scrollTop += row.top - top - height / 2;
  }, [current]);

  return (
    <Link ref={link} prefetch={false} href={item.url} className="sidebar-page" aria-current={current ? "page" : undefined}>
      {item.name}
    </Link>
  );
}
