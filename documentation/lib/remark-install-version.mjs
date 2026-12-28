const PLACEHOLDER = /(io\.github\.compose-jindong:jindong-(?:core|compose):)<version>/g;

/** Puts the latest version into the install code. Other artifacts keep the `<version>` placeholder. */
export function remarkInstallVersion() {
  const version = process.env.JINDONG_VERSION;
  if (!version) throw new Error("JINDONG_VERSION is not set. next.config.mjs sets it.");
  const visit = (node) => {
    if (node.type === "code") node.value = node.value.replace(PLACEHOLDER, `$1${version}`);
    node.children?.forEach(visit);
  };
  return visit;
}
