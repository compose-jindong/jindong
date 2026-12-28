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

/**
 * Reads the version for the install code from Maven Central. A failure stops the build, so that the
 * site keeps its last good version. To build offline, set JINDONG_VERSION.
 */
export async function latestVersion() {
  if (process.env.JINDONG_VERSION) return process.env.JINDONG_VERSION;
  let cause;
  for (let attempt = 0; attempt < 4; attempt++) {
    if (attempt > 0) await new Promise((resolve) => setTimeout(resolve, 2000 * attempt));
    try {
      const response = await fetch(METADATA_URL, { signal: AbortSignal.timeout(10_000) });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      const version = latestStable(await response.text());
      if (version) return version;
      throw new Error("no stable version in the metadata");
    } catch (error) {
      cause = error;
    }
  }
  throw new Error(`Cannot read the latest version from ${METADATA_URL}. Set JINDONG_VERSION to build offline.`, {
    cause,
  });
}
