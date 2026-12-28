import type { Pulse } from "./engine";
import { SandCanvas, type Grounds } from "./sand";
import { drawWave, SAMPLES, type Frame, type Wave } from "./wave";

/**
 * Paints the ground of the page: still pictures that one shared, hidden canvas draws and that each
 * place then keeps as plain pixels. Scrolling draws nothing.
 */
let shared: { sand: SandCanvas; source: HTMLCanvasElement } | null | undefined;

function painter() {
  if (shared === undefined) {
    const source = document.createElement("canvas");
    const sand = SandCanvas.create(source);
    shared = sand && { sand, source };
  }
  return shared;
}

/** Runs `run` now, and again after the theme changes. */
export function onTheme(run: () => void) {
  run();
  const themes = new MutationObserver(run);
  themes.observe(document.documentElement, { attributeFilter: ["class"] });
  return () => themes.disconnect();
}

const themeNow = () => (document.documentElement.classList.contains("dark") ? "dark" : "light");

export const pixelRatio = (width: number, height: number) =>
  Math.min(devicePixelRatio || 1, 2, Math.sqrt(4_000_000 / (width * height)));

export const UP_DOWN: Grounds = ["up", "down"];

/** Returns false when the browser cannot draw it. `playedMs` is -1 for the still picture. */
export function paint(target: HTMLCanvasElement, wave: Wave, frame: Frame, grounds: Grounds, playedMs = -1): boolean {
  const tool = painter();
  const context = target.getContext("2d");
  if (!tool || !context) return false;
  const { sand, source } = tool;
  sand.setTheme(themeNow());
  sand.setGrounds(grounds);
  sand.setWave(wave);
  sand.resize(frame, pixelRatio(frame.width, frame.height));
  sand.draw(playedMs);
  if (target.width !== source.width || target.height !== source.height) {
    target.width = source.width;
    target.height = source.height;
  }
  context.drawImage(source, 0, 0);
  return true;
}

const TILE = 256;

/** A square of ground without a wave. It repeats without a seam, because its grains are random. */
export async function groundTile(ground: "up" | "down"): Promise<string | null> {
  const still = new Float32Array(SAMPLES);
  const flat = { ...drawWave([]), center: still, thickness: still };
  const canvas = document.createElement("canvas");
  if (!paint(canvas, flat, { width: TILE, height: TILE, baseline: -4000, swing: 1, weight: 110 }, [ground, ground])) return null;
  const blob = await new Promise<Blob | null>((done) => canvas.toBlob(done));
  return blob && URL.createObjectURL(blob);
}

/** The pattern again and again, as it travels down the page. `loss` is how much each round loses. */
export function echo(pulses: readonly Pulse[], strength: number, loss: number): Pulse[] {
  const end = pulses.reduce((last, pulse) => Math.max(last, pulse.start + pulse.duration), 0);
  if (end === 0) return [];
  const rounds = Math.min(8, Math.max(2, Math.round(900 / (end + 70))));
  return Array.from({ length: rounds }, (_, round) =>
    pulses.map((pulse) => ({
      ...pulse,
      start: pulse.start + round * (end + 70),
      intensity: pulse.intensity * strength * Math.max(0, 1 - (loss * round) / (rounds - 1)),
    })),
  ).flat();
}
