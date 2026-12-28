import { HomePage } from "@/components/home-page";
import { alternates, i18n } from "@/lib/i18n";

export const metadata = { alternates: alternates("/", i18n.defaultLanguage) };

export default function Page() {
  return <HomePage lang={i18n.defaultLanguage} />;
}
