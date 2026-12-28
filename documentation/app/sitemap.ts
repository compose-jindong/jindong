import type { MetadataRoute } from "next";
import { alternates, i18n } from "@/lib/i18n";
import { source } from "@/lib/source";

export const dynamic = "force-static";

const ORIGIN = "https://compose-jindong.github.io";

/** Every page in every language. The entries name the same page in the other languages. */
export default function sitemap(): MetadataRoute.Sitemap {
  const paths = ["/", ...source.getPages(i18n.defaultLanguage).map(({ url }) => url)];
  return paths.flatMap((path) =>
    i18n.languages.map((lang) => {
      const { canonical, languages } = alternates(path, lang);
      return {
        url: ORIGIN + canonical,
        alternates: { languages: Object.fromEntries(Object.entries(languages).map(([to, address]) => [to, ORIGIN + address])) },
      };
    }),
  );
}
