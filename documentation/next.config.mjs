import { createMDX } from "fumadocs-mdx/next";
import { latestVersion } from "./lib/latest-version.mjs";

// Build workers and the MDX plugin read the same value.
process.env.JINDONG_VERSION = await latestVersion();

const withMDX = createMDX();

const basePath = "/jindong";

/** @type {import("next").NextConfig} */
const nextConfig = {
  output: "export",
  basePath,
  images: {
    unoptimized: true,
  },
  reactStrictMode: true,
  env: {
    JINDONG_VERSION: process.env.JINDONG_VERSION,
    BASE_PATH: basePath,
  },
  webpack(config) {
    // Compiled MDX in the disk cache contains the version.
    if (config.cache?.type === "filesystem") {
      config.cache.version = `${config.cache.version}|${process.env.JINDONG_VERSION}`;
    }
    return config;
  },
};

export default withMDX(nextConfig);
