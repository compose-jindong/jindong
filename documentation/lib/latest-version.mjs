const METADATA_URL =
  "https://repo1.maven.org/maven2/io/github/compose-jindong/jindong-compose/maven-metadata.xml";
const STABLE = /^\d+\.\d+\.\d+$/;

/** The highest stable version in a maven-metadata.xml file. Pre-releases are not in the result. */
export function latestStable(metadata) {
  const versions = [...metadata.matchAll(/<version>([^<]+)<\/version>/g)]
    .map((match) => match[1])
    .filter((version) => STABLE.test(version));
  return versions.sort((a, b) => a.localeCompare(b, "en", { numeric: true })).at(-1);
}

/** A pre-release comes before its release: 2.0.0-alpha10, 2.0.0-rc01, 2.0.0. */
function byRelease(a, b) {
  const [version, stage = ""] = a.split("-");
  const [otherVersion, otherStage = ""] = b.split("-");
  const compare = (x, y) => x.localeCompare(y, "en", { numeric: true });
  return compare(version, otherVersion) || !stage - !otherStage || compare(stage, otherStage);
}

/** The newest 2.0 version in a maven-metadata.xml file, also if it is an alpha. */
export function latestNext(metadata) {
  const versions = [...metadata.matchAll(/<version>(2\.[^<]+)<\/version>/g)].map((match) => match[1]);
  return versions.sort(byRelease).at(-1);
}

/**
 * Reads the version for the install code from Maven Central. A failure stops the build, so that the
 * site keeps its last good version. To build offline, set JINDONG_VERSION.
 * `next` is undefined until the first 2.0 version is out.
 */
export async function latestVersions() {
  if (process.env.JINDONG_VERSION) {
    return { stable: process.env.JINDONG_VERSION, next: process.env.JINDONG_NEXT_VERSION };
  }
  let cause;
  for (let attempt = 0; attempt < 4; attempt++) {
    if (attempt > 0) await new Promise((resolve) => setTimeout(resolve, 2000 * attempt));
    try {
      const response = await fetch(METADATA_URL, { signal: AbortSignal.timeout(10_000) });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      const metadata = await response.text();
      const stable = latestStable(metadata);
      if (stable) return { stable, next: latestNext(metadata) };
      throw new Error("no stable version in the metadata");
    } catch (error) {
      cause = error;
    }
  }
  throw new Error(`Cannot read the latest version from ${METADATA_URL}. Set JINDONG_VERSION to build offline.`, {
    cause,
  });
}
