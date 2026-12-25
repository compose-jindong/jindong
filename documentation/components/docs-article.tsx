import { source } from "@/lib/source";
import { localizePath } from "@/lib/i18n";
import {
  DocsBody,
  DocsDescription,
  DocsPage,
  DocsTitle,
} from "fumadocs-ui/page";
import defaultMdxComponents from "fumadocs-ui/mdx";
import { notFound } from "next/navigation";
import type { FC, ComponentProps } from "react";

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
  };

  return (
    <DocsPage toc={data.toc}>
      <DocsTitle>{data.title}</DocsTitle>
      <DocsDescription>{data.description}</DocsDescription>
      <DocsBody>
        <MDX components={components} />
      </DocsBody>
    </DocsPage>
  );
}

export function docsMetadata(slug: string[] | undefined, lang: string) {
  const page = source.getPage(slug, lang);
  if (!page) notFound();

  return {
    title: page.data.title,
    description: page.data.description,
  };
}
