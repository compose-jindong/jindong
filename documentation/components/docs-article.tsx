import { source } from "@/lib/source";
import { docsCopy } from "@/lib/docs-copy";
import { alternates, localizePath } from "@/lib/i18n";
import {
  DocsBody,
  DocsDescription,
  DocsPage,
  DocsTitle,
} from "fumadocs-ui/page";
import defaultMdxComponents from "fumadocs-ui/mdx";
import { findNeighbour } from "fumadocs-core/server";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Callout } from "@/components/callout";
import { CodeBox } from "@/components/code-box";
import { DocsHead } from "@/components/pattern/docs-head";
import { Feel } from "@/components/pattern/feel";
import { compile } from "@/lib/pattern/engine";
import type { FC, ComponentProps, ReactNode } from "react";

interface MDXPageData {
  body: FC<ComponentProps<"div"> & { components?: Record<string, unknown> }>;
  toc: { depth: number; url: string; title: string }[];
  title: string;
  description?: string;
}

const { a: DefaultLink, Card: DefaultCard } = defaultMdxComponents;

export function DocsArticle({ slug, lang }: { slug?: string[]; lang: string }) {
  const page = source.getPage(slug, lang);
  if (!page) notFound();

  const t = docsCopy(lang);
  const data = page.data as unknown as MDXPageData;
  const MDX = data.body;
  // Every language writes /docs links, so a link stays in the reader's language.
  const localize = (href?: string) =>
    href?.startsWith("/docs") ? localizePath(href, lang) : href;
  const components = {
    ...defaultMdxComponents,
    a: (props: ComponentProps<"a">) => (
      <DefaultLink {...props} href={localize(props.href)} />
    ),
    Card: (props: ComponentProps<typeof DefaultCard>) => (
      <DefaultCard {...props} href={localize(props.href)} />
    ),
    h2: (props: ComponentProps<"h2">) => <h2 {...props}><HeadingLink id={props.id}>{props.children}</HeadingLink></h2>,
    h3: (props: ComponentProps<"h3">) => <h3 {...props}><HeadingLink id={props.id}>{props.children}</HeadingLink></h3>,
    // A wide table scrolls, so the keyboard must be able to reach it.
    table: (props: ComponentProps<"table">) => (
      <div className="table-scroll" tabIndex={0} role="group" aria-label={t.table}><table {...props} /></div>
    ),
    pre: ({ className, children }: ComponentProps<"pre">) => (
      <CodeBox className={className} label={t.code} copy={t.copyCode} copied={t.copied}>{children}</CodeBox>
    ),
    Callout: (props: Omit<ComponentProps<typeof Callout>, "lang">) => <Callout {...props} lang={lang} />,
    Feel: ({ code, children }: { code: string; children: ReactNode }) => {
      const { problem } = compile(code);
      // A reader must never copy an example that does not work.
      if (problem) throw new Error(`Example in ${page.url} does not compile: ${problem.kind} ${problem.detail}\n${code}`);
      return <Feel code={code} lang={lang}>{children}</Feel>;
    },
  };

  const heading = (
    <>
      <DocsTitle>{data.title}</DocsTitle>
      <DocsDescription>{data.description}</DocsDescription>
    </>
  );

  return (
    <DocsPage
      toc={data.toc}
      article={{ className: "docs-article" }}
      // A page with two headings needs no list of them. The column stays, so that the text does not move.
      tableOfContent={data.toc.length > 2 ? undefined : { component: <div className="toc-room" /> }}
      tableOfContentPopover={{ enabled: data.toc.length > 2 }}
      footer={{ component: <PageLinks url={page.url} lang={lang} /> }}
    >
      {slug?.length ? heading : <DocsHead>{heading}</DocsHead>}
      <DocsBody>
        <MDX components={components} />
      </DocsBody>
    </DocsPage>
  );
}

function HeadingLink({ id, children }: { id?: string; children: ReactNode }) {
  return <a data-card="" href={`#${id}`}>{children}</a>;
}

function PageLinks({ url, lang }: { url: string; lang: string }) {
  const { previous, next } = findNeighbour(source.pageTree[lang], url);
  const t = docsCopy(lang);
  return (
    <nav className="page-links" aria-label={`${t.previous}, ${t.next}`}>
      {previous && <Link prefetch={false} href={previous.url}><span>{t.previous}</span> {previous.name}</Link>}
      {next && <Link prefetch={false} href={next.url} data-next=""><span>{t.next}</span> {next.name}</Link>}
    </nav>
  );
}

export function docsMetadata(slug: string[] | undefined, lang: string) {
  const page = source.getPage(slug, lang);
  if (!page) notFound();

  return {
    title: page.data.title,
    description: page.data.description,
    alternates: alternates(["/docs", ...(slug ?? [])].join("/"), lang),
  };
}
