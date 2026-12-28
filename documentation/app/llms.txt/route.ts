import { i18n } from "@/lib/i18n";
import { source } from "@/lib/source";

export const dynamic = "force-static";

const SITE = "https://compose-jindong.github.io/jindong";

const example = `Jindong(taps, playOnInitialComposition = false) {
    Haptic(100.ms)
    Delay(50.ms)
    Haptic(50.ms, HapticIntensity.STRONG)
}`;

/** The index of the documentation for language models (https://llmstxt.org), in the order of the sidebar. */
export function GET() {
  const lines: string[] = [];
  for (const node of source.pageTree[i18n.defaultLanguage].children) {
    if (node.type === "separator") lines.push("", `## ${node.name}`, "");
    if (node.type !== "page") continue;
    const page = source.getPages(i18n.defaultLanguage).find(({ url }) => url === node.url);
    if (page) lines.push(`- [${page.data.title}](${SITE}${page.url}): ${page.data.description}`);
  }
  const text = `# Jindong

> Declarative haptics library for Kotlin Multiplatform. One pattern plays on Android and iOS.

You write a vibration as Compose code. It plays when a key changes, as \`LaunchedEffect\` does. Playback needs Android 8.0 (API 26) or iOS 14.

\`\`\`kotlin
${example}
\`\`\`

Install: \`implementation("io.github.compose-jindong:jindong-compose:${process.env.JINDONG_VERSION}")\`

${lines.join("\n")}

## Links

- [Source code](https://github.com/compose-jindong/jindong)
- [Maven Central](https://central.sonatype.com/artifact/io.github.compose-jindong/jindong-compose)
`;
  return new Response(text);
}
