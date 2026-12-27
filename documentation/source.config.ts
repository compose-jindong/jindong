import { defineDocs, defineConfig } from "fumadocs-mdx/config";
import { remarkInstallVersion } from "./lib/remark-install-version.mjs";

export const { docs, meta } = defineDocs({
  dir: "content/docs",
});

export default defineConfig({
  mdxOptions: {
    remarkPlugins: [remarkInstallVersion],
    rehypePlugins: [],
  },
});
