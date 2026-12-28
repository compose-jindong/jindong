import type { Pulse } from "./engine";

/**
 * Turns the timeline of a compiled pattern into the wave of the logo.
 *
 * The size of a bend is the intensity. A crest or a trough is `halfWaveMs` long, so the width of a
 * haptic is its duration. Every haptic starts with a crest, so equal haptics look equal. The wave starts at 0 ms and is gone when the pattern ends.
 *
 * A `flowing` wave is for decoration: it fills the width, and after a crest comes a trough.
 */
export interface Wave {
  /** Displacement of the center line, -1 to 1. Positive is up. */
  center: Float32Array;
  /** Thickness, 0 to 1. */
  thickness: Float32Array;
  /** Intensity at this moment, 0 to 1. */
  intensity: Float32Array;
  /** The time at the left edge, and how many milliseconds fit from edge to edge. */
  startMs: number;
  spanMs: number;
  durationMs: number;
  halfWaveMs: number;
}

export const SAMPLES = 1024;

/** Room around a small wave. */
export const SMALL = { lead: 0.03, tail: 0.1 };

const SPANS = [240, 360, 540, 800, 1200, 1800, 2700, 4000, 6000, 9000, 13500, 20000];

/** The thickness of the line while the pattern pauses. */
const QUIET = 0.2;

export function durationOf(pulses: readonly Pulse[]): number {
  return pulses.reduce((end, pulse) => Math.max(end, pulse.start + pulse.duration), 0);
}

export function drawWave(pulses: readonly Pulse[], { lead = 0.08, tail = 0.12, flowing = false } = {}): Wave {
  const durationMs = durationOf(pulses);
  // The scale moves in steps, so a small edit makes the wave longer and does not rescale it.
  const scaleMs = (!flowing && SPANS.find((span) => span >= durationMs)) || Math.max(1, durationMs);
  const spanMs = scaleMs / (1 - lead - tail);
  const startMs = -lead * spanMs;
  const halfWaveMs = scaleMs <= 540 ? 50 : scaleMs <= 1200 ? 100 : Math.round(scaleMs / 1200) * 100;

  let side = 1;
  const parts = [...pulses].sort((a, b) => a.start - b.start).map((pulse) => {
    const bends = Math.max(1, Math.round(pulse.duration / halfWaveMs));
    const part = { ...pulse, bends, side };
    if (flowing && bends % 2 === 1) side = -side;
    return part;
  });

  const center = new Float32Array(SAMPLES);
  const thickness = new Float32Array(SAMPLES);
  const intensity = new Float32Array(SAMPLES);
  for (let i = 0; i < SAMPLES; i++) {
    const time = startMs + ((i + 0.5) / SAMPLES) * spanMs;
    if (time < 0 || time > durationMs) continue;
    thickness[i] = QUIET;
    // Overlapping haptics: the strongest one wins, as in the library.
    for (const pulse of parts) {
      const at = time - pulse.start;
      if (at < 0 || at >= pulse.duration || pulse.intensity <= intensity[i]) continue;
      intensity[i] = pulse.intensity;
      const swing = pulse.side * Math.sin((Math.PI * pulse.bends * at) / pulse.duration);
      center[i] = (pulse.intensity * Math.tanh(1.35 * swing)) / Math.tanh(1.35);
      // Heavy at a crest and light on the way through the middle, as in the logo.
      thickness[i] = QUIET + (1 - QUIET) * pulse.intensity * Math.sin(Math.min(1, Math.abs(swing) + 0.12) * (Math.PI / 2));
    }
  }
  // The ink runs out toward both ends.
  const edgeMs = spanMs * 0.035;
  for (let i = 0; i < SAMPLES; i++) {
    const time = startMs + ((i + 0.5) / SAMPLES) * spanMs;
    const inside = Math.min(time, durationMs - time) / edgeMs;
    if (inside < 1) thickness[i] *= Math.max(0, inside) ** 0.6;
  }
  return {
    center: soften(center, 0.012),
    thickness: soften(thickness, 0.014),
    intensity,
    startMs,
    spanMs,
    durationMs,
    halfWaveMs,
  };
}

/** Rounds the corners where a haptic starts and stops. `radius` is a part of the width. */
export function soften(values: Float32Array, radius: number): Float32Array {
  const reach = Math.max(1, Math.round((radius * SAMPLES) / 2));
  let current = values;
  for (let pass = 0; pass < 3; pass++) {
    const next = new Float32Array(SAMPLES);
    let sum = 0;
    for (let i = -reach; i <= reach; i++) sum += current[clampIndex(i)];
    for (let i = 0; i < SAMPLES; i++) {
      next[i] = sum / (2 * reach + 1);
      sum += current[clampIndex(i + reach + 1)] - current[clampIndex(i - reach)];
    }
    current = next;
  }
  return current;
}

const clampIndex = (i: number) => Math.min(SAMPLES - 1, Math.max(0, i));

export interface Frame {
  width: number;
  height: number;
  /** The quiet line, from the top. */
  baseline: number;
  /** Height of a crest at full intensity. */
  swing: number;
  /** Thickness at full intensity. */
  weight: number;
}

/** Where the quiet line lies in a picture, and how far the wave may go, as parts of the height. */
export const POISE = { baseline: 0.54, swing: 0.33, weight: 0.25 };

export const frameOf = (width: number, height: number): Frame => ({
  width,
  height,
  baseline: height * POISE.baseline,
  swing: height * POISE.swing,
  weight: height * POISE.weight,
});

/** The wave and the ground under it as two SVG paths. */
export function wavePaths(wave: Wave, frame: Frame, points = 180): { ground: string; band: string } {
  const top: string[] = [];
  const bottom: string[] = [];
  const line: string[] = [];
  for (let i = 0; i <= points; i++) {
    const sample = clampIndex(Math.round((i / points) * SAMPLES));
    const x = ((i / points) * frame.width).toFixed(1);
    const y = frame.baseline - wave.center[sample] * frame.swing;
    const half = (wave.thickness[sample] * frame.weight) / 2;
    line.push(`${x} ${y.toFixed(1)}`);
    if (half > 0.05) {
      top.push(`${x} ${(y - half).toFixed(1)}`);
      bottom.unshift(`${x} ${(y + half).toFixed(1)}`);
    }
  }
  return {
    ground: `M${line.join("L")}L${frame.width} ${frame.height}L0 ${frame.height}Z`,
    band: top.length > 0 ? `M${top.join("L")}L${bottom.join("L")}Z` : "",
  };
}

/** On and off times for `navigator.vibrate`. A browser cannot set the intensity. */
export function onOffTimes(pulses: readonly Pulse[]): number[] {
  const spans: [number, number][] = [];
  for (const { start, duration, intensity } of [...pulses].sort((a, b) => a.start - b.start)) {
    if (intensity === 0 || duration === 0) continue;
    const last = spans.at(-1);
    if (last && start <= last[1]) last[1] = Math.max(last[1], start + duration);
    else spans.push([start, start + duration]);
  }
  const times: number[] = [];
  let now = 0;
  for (const [start, end] of spans) {
    if (times.length > 0) times.push(start - now);
    else if (start > 0) times.push(0, start);
    times.push(end - start);
    now = end;
  }
  return times;
}
