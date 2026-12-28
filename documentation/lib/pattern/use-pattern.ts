"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { compile, type Problem, type Pulse } from "./engine";
import { durationOf, onOffTimes } from "./wave";

/** Compiles `code`. While the code has a problem, the last good pattern stays. */
export function usePattern(code: string): { pulses: Pulse[]; problem?: Problem } {
  const compiled = useMemo(() => compile(code), [code]);
  const last = useRef<Pulse[]>([]);
  if (!compiled.problem) last.current = compiled.pulses;
  return { pulses: last.current, problem: compiled.problem };
}

export type Touch = "android" | "ios" | "other";

/** What the reader's device can do. Null until the page knows. */
export function useTouch(): Touch | null {
  const [touch, setTouch] = useState<Touch | null>(null);
  useEffect(() => {
    const agent = navigator.userAgent;
    const tablet = /Macintosh/.test(agent) && navigator.maxTouchPoints > 1;
    if (/iPhone|iPad|iPod/.test(agent) || tablet) setTouch("ios");
    // Desktop Chrome also has navigator.vibrate, but no motor.
    else setTouch(/Android/.test(agent) && "vibrate" in navigator ? "android" : "other");
  }, []);
  return touch;
}

/**
 * Plays a pattern: the vibration of the phone, the optional sound, and `onFrame` with the time since
 * the start. `settleMs` is how long the picture goes on after the pattern.
 */
export function usePlayer(settleMs: number, onFrame: (playedMs: number) => void) {
  const [playing, setPlaying] = useState(false);
  const request = useRef(0);
  const vibrating = useRef(false);
  const frame = useRef(onFrame);
  frame.current = onFrame;

  const stop = useCallback(() => {
    cancelAnimationFrame(request.current);
    // Browsers report an error for a call before the first press.
    if (vibrating.current) navigator.vibrate?.(0);
    vibrating.current = false;
  }, []);
  useEffect(() => stop, [stop]);

  const play = useCallback(
    (pulses: Pulse[], { sound = false, touch = true } = {}) => {
      stop();
      if (touch) vibrating.current = navigator.vibrate?.(onOffTimes(pulses)) ?? false;
      if (sound) hum(pulses);
      const end = durationOf(pulses) + settleMs;
      const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
      setPlaying(true);
      const start = performance.now();
      const step = (now: number) => {
        const played = Math.max(0, now - start);
        if (played >= end) {
          frame.current(-1);
          setPlaying(false);
          return;
        }
        if (!still) frame.current(played);
        request.current = requestAnimationFrame(step);
      };
      request.current = requestAnimationFrame(step);
    },
    [settleMs, stop],
  );
  return { play, playing };
}

let audio: AudioContext | undefined;

/** A low hum that follows the intensity. It starts only after the reader turns the sound on. */
function hum(pulses: Pulse[]) {
  audio ??= new AudioContext();
  void audio.resume();
  const begin = audio.currentTime + 0.02;
  const tone = audio.createOscillator();
  const gain = audio.createGain();
  tone.type = "triangle";
  tone.frequency.value = 150;
  gain.gain.value = 0;
  for (const { start, duration, intensity } of pulses) {
    gain.gain.setTargetAtTime(intensity * 0.35, begin + start / 1000, 0.004);
    gain.gain.setTargetAtTime(0, begin + (start + duration) / 1000, 0.006);
  }
  tone.connect(gain).connect(audio.destination);
  tone.start(begin);
  tone.stop(begin + durationOf(pulses) / 1000 + 0.1);
}
