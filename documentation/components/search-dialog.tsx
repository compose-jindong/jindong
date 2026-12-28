"use client";

import { create } from "@orama/orama";
import type { SortedResult } from "fumadocs-core/server";
import { useDocsSearch } from "fumadocs-core/search/client";
import type { SharedProps } from "fumadocs-ui/components/dialog/search";
import { useI18n } from "fumadocs-ui/provider";
import { useRouter } from "next/navigation";
import { type KeyboardEvent, useEffect, useId, useMemo, useRef, useState } from "react";
import { docsCopy } from "@/lib/docs-copy";
import { i18n } from "@/lib/i18n";
import { words } from "@/lib/search-words";

/** Searches in the browser, because the site has no server. */
export default function SearchDialog({ open, onOpenChange }: SharedProps) {
  const { locale = i18n.defaultLanguage } = useI18n();
  const t = docsCopy(locale);
  const client = useMemo(
    () => ({
      type: "static" as const,
      from: `${process.env.BASE_PATH}/search/${locale}.json`,
      initOrama: () => create({ schema: { _: "string" }, components: { tokenizer: words } }),
    }),
    [locale],
  );
  const { search, setSearch, query } = useDocsSearch(client);
  const results: SortedResult[] = Array.isArray(query.data) ? query.data : [];
  const asked = search.length > 0 && !query.isLoading && Array.isArray(query.data);
  const [active, setActive] = useState(0);
  const dialog = useRef<HTMLDialogElement>(null);
  const router = useRouter();
  const id = useId();
  const at = Math.min(active, results.length - 1);

  // A modal <dialog> keeps the focus inside, closes on Escape, and gives the focus back.
  useEffect(() => {
    if (open) dialog.current?.showModal();
    else dialog.current?.close();
  }, [open]);
  useEffect(() => setActive(0), [query.data]);
  useEffect(() => {
    dialog.current?.querySelector('[aria-selected="true"]')?.scrollIntoView({ block: "nearest" });
  }, [at]);

  const go = (url: string) => {
    onOpenChange(false);
    router.push(url);
  };
  const onKeyDown = (event: KeyboardEvent) => {
    if (event.nativeEvent.isComposing || results.length === 0) return;
    const step = { ArrowDown: 1, ArrowUp: -1 }[event.key];
    if (step) setActive((at + step + results.length) % results.length);
    else if (event.key === "Enter") go(results[at].url);
    else return;
    event.preventDefault();
  };

  return (
    <dialog
      ref={dialog}
      className="search"
      aria-label={t.search}
      onClose={() => onOpenChange(false)}
      onClick={(event) => event.target === event.currentTarget && onOpenChange(false)}
    >
      <div className="search-top">
        <input
          type="text"
          role="combobox"
          aria-label={t.search}
          aria-expanded={results.length > 0}
          aria-controls={`${id}-list`}
          aria-activedescendant={results.length > 0 ? `${id}-${at}` : undefined}
          aria-autocomplete="list"
          autoComplete="off"
          spellCheck={false}
          autoFocus
          value={search}
          placeholder={t.search}
          onChange={(event) => setSearch(event.target.value)}
          onKeyDown={onKeyDown}
        />
        <button type="button" onClick={() => onOpenChange(false)}>{t.searchClose}</button>
      </div>
      <div id={`${id}-list`} role="listbox" aria-label={t.search} className="search-results" hidden={results.length === 0}>
        {results.map((result, i) => (
          <div
            key={result.id}
            id={`${id}-${i}`}
            role="option"
            aria-selected={i === at}
            data-type={result.type}
            onPointerMove={() => setActive(i)}
            onClick={() => go(result.url)}
          >
            {result.content}
          </div>
        ))}
      </div>
      <p role="status" className={asked && results.length > 0 ? "sr-only" : "search-note"}>
        {asked ? (results.length > 0 ? t.found(results.length) : t.notFound) : t.searchHint}
      </p>
    </dialog>
  );
}
