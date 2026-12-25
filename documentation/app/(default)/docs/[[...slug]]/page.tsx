import { DocsArticle, docsMetadata } from "@/components/docs-article";
import { i18n } from "@/lib/i18n";
import { source } from "@/lib/source";

type Props = { params: Promise<{ slug?: string[] }> };

export default async function Page({ params }: Props) {
  const { slug } = await params;
  return <DocsArticle slug={slug} lang={i18n.defaultLanguage} />;
}

export function generateStaticParams() {
  return source
    .getPages(i18n.defaultLanguage)
    .map((page) => ({ slug: page.slugs }));
}

export async function generateMetadata({ params }: Props) {
  const { slug } = await params;
  return docsMetadata(slug, i18n.defaultLanguage);
}
