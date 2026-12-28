import { HomePage } from "@/components/home-page";
import { alternates } from "@/lib/i18n";

export async function generateMetadata({ params }: { params: Promise<{ lang: string }> }) {
  return { alternates: alternates("/", (await params).lang) };
}

export default async function Page({ params }: { params: Promise<{ lang: string }> }) {
  const { lang } = await params;
  return <HomePage lang={lang} />;
}
