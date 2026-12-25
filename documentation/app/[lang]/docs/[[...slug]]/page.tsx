import { DocsArticle, docsMetadata } from "@/components/docs-article";
import { source } from "@/lib/source";

type Props = { params: Promise<{ lang: string; slug?: string[] }> };

export default async function Page({ params }: Props) {
  const { lang, slug } = await params;
  return <DocsArticle slug={slug} lang={lang} />;
}

export function generateStaticParams({ params }: { params: { lang: string } }) {
  return source.getPages(params.lang).map((page) => ({ slug: page.slugs }));
}

export async function generateMetadata({ params }: Props) {
  const { lang, slug } = await params;
  return docsMetadata(slug, lang);
}
