import { compile as run } from "@/engine/dist/jindong-engine.mjs";

/** One haptic on the timeline. Times are in milliseconds, intensity is 0 to 1. */
export interface Pulse {
  start: number;
  duration: number;
  intensity: number;
  /** Position of its call in the source, so that the picture and the code can point at each other. */
  at: number;
}

export interface Problem {
  kind: string;
  /** Position in the source. */
  at: number;
  detail: string;
}

export type Compiled =
  | { pulses: Pulse[]; android: Pulse[]; problem?: undefined }
  | { problem: Problem };

/**
 * Compiles pattern code with the pattern classes of the library.
 * See `engine/`: it builds them from `jindong-core/src/commonMain` for the web.
 */
export function compile(source: string): Compiled {
  const { pulses, android, problem } = run(source);
  if (problem) return { problem: { kind: problem.kind, at: problem.at, detail: problem.detail } };
  const plain = ({ start, duration, intensity, at }: Pulse) => ({ start, duration, intensity, at });
  return { pulses: pulses.map(plain), android: android.map(plain) };
}
