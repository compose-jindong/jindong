import type { Pulse } from "./engine";
import { SAMPLES, soften, type Wave } from "./wave";

const BRIGHT = 0.22;

/** Lights up whole haptics, so that the reader sees which part of the wave a line of code makes. */
export function glowOf(wave: Wave, pulses: readonly Pulse[], on: (pulse: Pulse) => boolean): Float32Array | null {
  const lit = pulses.filter(on);
  if (lit.length === 0) return null;
  const glow = new Float32Array(SAMPLES);
  for (let i = 0; i < SAMPLES; i++) {
    const at = wave.startMs + ((i + 0.5) / SAMPLES) * wave.spanMs;
    if (lit.some((pulse) => at >= pulse.start && at < pulse.start + pulse.duration)) glow[i] = BRIGHT;
  }
  return soften(glow, 0.008);
}
