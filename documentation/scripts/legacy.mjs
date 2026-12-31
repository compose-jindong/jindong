import { cp, mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname } from "node:path";

const origin = "https://compose-jindong.github.io";
const sitemap = await readFile("out/sitemap.xml", "utf8");
const paths = (await readFile("scripts/legacy-paths.txt", "utf8")).trim().split("\n");
const routes = paths.flatMap((path) => [path, path === "/" ? "/ko" : "/ko" + path]);

await mkdir("legacy");
for (const path of routes) {
  const url = origin + path;
  if (!/^\/(?:ko|(?:ko\/)?docs(?:\/[a-z0-9-]+)*)?$/.test(path) || !sitemap.includes(`<loc>${url}</loc>`)) {
    throw Error(`Missing or invalid legacy target: ${url}`);
  }
  const file = path === "/" ? "/index.html" : path + ".html";
  await readFile("out" + file);
  await mkdir(dirname("legacy" + file), { recursive: true });
  await writeFile("legacy" + file, `<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<title>Jindong</title>
<link rel="canonical" href="${url}">
<script>location.replace("${path}" + location.search + location.hash)</script>
<noscript><meta http-equiv="refresh" content="0;url=${url}"></noscript>
</head><body><a href="${url}">Jindong documentation · 진동 문서</a></body></html>
`);
}

for (const name of ["google8c24c4c339e62524.html", "sitemap.xml", "llms.txt", "search", "demo", "assets"]) {
  await cp("out/" + name, "legacy/" + name, { recursive: true });
}
await writeFile("legacy/404.html", `<!doctype html>
<html lang="en"><head><meta charset="utf-8"><title>404 · Jindong</title></head>
<body><h1>404</h1><a href="/">Jindong documentation</a> · <a href="/ko" lang="ko">진동 문서</a></body></html>
`);
