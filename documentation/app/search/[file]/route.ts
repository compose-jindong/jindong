import { createSearchAPI } from "fumadocs-core/search/server";
import type { StructuredData } from "fumadocs-core/mdx-plugins";
import { i18n } from "@/lib/i18n";
import { words } from "@/lib/search-words";
import { source } from "@/lib/source";

export const dynamic = "force-static";
export const dynamicParams = false;

/** One index for each language. Readers download only their own. */
export const generateStaticParams = () => i18n.languages.map((lang) => ({ file: `${lang}.json` }));

export async function GET(_: Request, { params }: { params: Promise<{ file: string }> }) {
  const lang = (await params).file.replace(".json", "");
  const pages = source.getPages(lang).map((page) => ({
    id: page.url,
    url: page.url,
    title: page.data.title ?? page.url,
    description: page.data.description,
    structuredData: (page.data as unknown as { structuredData: StructuredData }).structuredData,
  }));
  return createSearchAPI("advanced", { indexes: pages, tokenizer: words }).staticGET();
}
