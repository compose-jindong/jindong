"use client";

import { createContext, type CSSProperties, type ReactNode, useContext, useDeferredValue, useEffect, useMemo, useRef, useState } from "react";
import type { Pulse } from "@/lib/pattern/engine";
import { echo, groundTile, onTheme, paint } from "@/lib/pattern/ground";
import type { Grounds } from "@/lib/pattern/sand";
import { drawWave, wavePaths } from "@/lib/pattern/wave";

const Written = createContext<{ pulses: Pulse[]; publish: (pulses: Pulse[]) => void }>({ pulses: [], publish: () => {} });

/** Tells the rest of the page which pattern is on the first screen. */
export const usePublish = () => useContext(Written).publish;

/** The page is one ground of sand. The pattern of the first screen travels down through it. */
export function SandPage({ first, children }: { first: Pulse[]; children: ReactNode }) {
  const [pulses, publish] = useState(first);
  const [tiles, setTiles] = useState<CSSProperties>();
  useEffect(() => {
    let live = true;
    const later = window.setTimeout(() => {
      stop = onTheme(async () => {
        const [up, down] = await Promise.all([groundTile("up"), groundTile("down")]);
        if (live && up && down) setTiles({ "--sand-up": `url(${up})`, "--sand-down": `url(${down})` } as CSSProperties);
      });
    }, 300);
    let stop = () => {};
    return () => {
      live = false;
      clearTimeout(later);
      stop();
    };
  }, []);
  const written = useMemo(() => ({ pulses, publish }), [pulses]);
  return (
    <Written.Provider value={written}>
      <div className="home" style={tiles}>{children}</div>
    </Written.Provider>
  );
}

const PICTURE = { width: 1800, height: 300, baseline: 150, swing: 74, weight: 54 };

/** Where one ground ends and the next begins. The wave gets smaller from band to band. */
export function SandBand({ grounds, strength, loss = 0, pattern }: { grounds: Grounds; strength: number; loss?: number; pattern?: Pulse[] }) {
  const { pulses } = useContext(Written);
  const calm = useDeferredValue(pattern ?? pulses);
  const wave = useMemo(() => drawWave(echo(calm, strength, loss), { lead: 0, tail: 0, flowing: true }), [calm, strength, loss]);
  const paths = useMemo(() => wavePaths(wave, PICTURE, 300), [wave]);
  const canvas = useRef<HTMLCanvasElement>(null);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    const element = canvas.current;
    if (!element) return;
    let waiting = 0;
    let stop = () => {};
    const draw = () => {
      const { offsetWidth: width, offsetHeight: height } = element;
      if (width === 0) return;
      const scale = Math.min(height / PICTURE.height, 1);
      setReady(paint(element, wave, { width, height, baseline: height / 2, swing: PICTURE.swing * scale, weight: PICTURE.weight * scale }, grounds));
    };
    waiting = window.setTimeout(() => {
      stop = onTheme(draw);
      sizes.observe(element);
    }, 250);
    let known = 0;
    const sizes = new ResizeObserver(() => {
      if (known && known !== element.offsetWidth) draw();
      known = element.offsetWidth;
    });
    return () => {
      clearTimeout(waiting);
      sizes.disconnect();
      stop();
    };
  }, [wave, grounds]);

  return (
    <div className="sand-band" data-above={grounds[0]} data-below={grounds[1]} data-ready={ready || undefined} aria-hidden="true">
      <div className="sand-band-flow">
        <svg viewBox={`0 0 ${PICTURE.width} ${PICTURE.height}`} preserveAspectRatio="none">
          <path className="ground" d={paths.ground} />
          <path className="band" d={paths.band} />
        </svg>
        <canvas ref={canvas} />
      </div>
    </div>
  );
}
