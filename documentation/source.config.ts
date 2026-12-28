import { rehypeCodeDefaultOptions } from "fumadocs-core/mdx-plugins";
import { defineDocs, defineConfig, frontmatterSchema } from "fumadocs-mdx/config";
import { z } from "zod";
import { codeTheme, strengths } from "./lib/code-theme.mjs";
import { remarkInstallVersion } from "./lib/remark-install-version.mjs";
import { remarkDropTitle, remarkFeel } from "./lib/remark-pattern-docs.mjs";

export const { docs, meta } = defineDocs({
  dir: "content/docs",
  docs: { schema: frontmatterSchema.extend({ sidebarTitle: z.string().optional() }) },
});

export default defineConfig({
  mdxOptions: {
    remarkPlugins: (plugins) => [remarkInstallVersion, remarkDropTitle, remarkFeel, ...plugins],
    rehypeCodeOptions: {
      themes: { light: codeTheme("light"), dark: codeTheme("dark") },
      transformers: [...(rehypeCodeDefaultOptions.transformers ?? []), strengths],
    },
  },
});
