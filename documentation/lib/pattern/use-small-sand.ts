"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { Pulse } from "./engine";
import { onTheme, paint, UP_DOWN } from "./ground";
import { SETTLE_MS } from "./sand";
import { drawWave, frameOf, SMALL, type Frame, type Wave } from "./wave";

interface Shown {
  wave: Wave;
  frame: Frame;
}

/**
 * The sand of a small preview. One hidden canvas paints for every preview, so a page can have many.
 * The canvas also covers the ground under the buttons, so it can be larger than its parent. The wave cannot.
 */
export function useSmallSand(pulses: readonly Pulse[]) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const shown = useRef<Shown | null>(null);
  const [ready, setReady] = useState(false);
  const [near, setNear] = useState(false);

  useEffect(() => {
    const element = canvas.current;
    if (!element) return;
    const sight = new IntersectionObserver(([entry]) => entry.isIntersecting && setNear(true), { rootMargin: "300px" });
    sight.observe(element);
    return () => sight.disconnect();
  }, []);

  useEffect(() => {
    const element = canvas.current;
    if (!element || !near) return;
    const draw = () => {
      const { offsetWidth: width, offsetHeight: height } = element;
      if (width === 0) return;
      const picture = element.parentElement ?? element;
      const part = picture.clientWidth / width;
      const wave = drawWave(pulses, { lead: SMALL.lead * part, tail: 1 - part + SMALL.tail * part });
      const frame = { ...frameOf(width, picture.clientHeight), height };
      shown.current = { wave, frame };
      setReady(paint(element, wave, frame, UP_DOWN));
    };
    const sizes = new ResizeObserver(draw);
    let stop = () => {};
    // Between two frames of a scroll there is seldom time to paint.
    const later = window.requestIdleCallback ?? ((run: () => void) => window.setTimeout(run, 50));
    const cancel = window.cancelIdleCallback ?? window.clearTimeout;
    const waiting = later(() => {
      stop = onTheme(draw);
      sizes.observe(element);
    }, { timeout: 1000 });
    return () => {
      cancel(waiting);
      stop();
      sizes.disconnect();
    };
  }, [near, pulses]);

  const drawFrame = useCallback((playedMs: number) => {
    if (!canvas.current || !shown.current) return;
    const { wave, frame } = shown.current;
    paint(canvas.current, wave, frame, UP_DOWN, playedMs);
  }, []);

  return { canvas, ready, drawFrame, settleMs: SETTLE_MS };
}
