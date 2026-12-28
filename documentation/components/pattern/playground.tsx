"use client";

import { type ReactNode, type RefObject, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { describe, patternCopy } from "@/lib/pattern/copy";
import type { Pulse } from "@/lib/pattern/engine";
import { glowOf } from "@/lib/pattern/glow";
import { pixelRatio } from "@/lib/pattern/ground";
import { SandCanvas, SETTLE_MS } from "@/lib/pattern/sand";
import { usePattern, usePlayer, useTouch } from "@/lib/pattern/use-pattern";
import { drawWave, frameOf, POISE, SAMPLES, wavePaths, type Frame, type Wave } from "@/lib/pattern/wave";
import { CodeEditor } from "./code-editor";
import { usePublish } from "./ground";

export interface Preset {
  name: string;
  code: string;
}

const PICTURE = frameOf(1440, 400);
const MORPH_MS = 260;

/** How long a bar stays lit after its haptic, so that the eye can follow. */
const AFTERGLOW_MS = 150;

/**
 * The first screen. The code is on the upper ground, the wave of the code is between the grounds, and
 * the button to feel it is on the lower ground, as in the logo.
 */
export function Playground({ lang, presets, presetsLabel, children }: {
  lang: string;
  presets: Preset[];
  presetsLabel: string;
  children: ReactNode;
}) {
  const t = patternCopy(lang);
  const [code, setCode] = useState(presets[0].code);
  const [sound, setSound] = useState(false);
  const [played, setPlayed] = useState(false);
  const { pulses, problem } = usePattern(code);
  const touch = useTouch();
  const wave = useMemo(() => drawWave(pulses), [pulses]);
  const paths = useMemo(() => wavePaths(wave, PICTURE), [wave]);
  const [line, setLine] = useState<[number, number] | null>(null);
  const bars = useRef<HTMLOListElement>(null);
  const { canvas, stage, ready, drawFrame } = useSand(wave, pulses, line, bars);
  const publish = usePublish();
  useEffect(() => {
    const later = setTimeout(() => publish(pulses), 250);
    return () => clearTimeout(later);
  }, [pulses, publish]);
  const { play } = usePlayer(SETTLE_MS, drawFrame);

  // A link can carry a pattern: /jindong/#code=<the code, percent-encoded>. The sample app opens such links.
  useEffect(() => {
    const read = () => {
      const [, linked] = window.location.hash.match(/^#code=(.{1,8000})$/) ?? [];
      if (!linked) return;
      try {
        setCode(decodeURIComponent(linked));
      } catch {
        // A broken link shows the example.
      }
    };
    read();
    window.addEventListener("hashchange", read);
    return () => window.removeEventListener("hashchange", read);
  }, []);

  const start = (next = pulses, withTouch = true) => {
    play(next, { sound, touch: withTouch });
    setPlayed(true);
  };

  return (
    <section className="playground" data-ready={ready || undefined}>
      <canvas ref={canvas} aria-hidden="true" />
      <div className="playground-write">
        <div className="playground-intro">{children}</div>
        <div className="playground-code">
          <div className="presets" role="group" aria-label={presetsLabel}>
            {presets.map((preset) => (
              <button key={preset.name} type="button" aria-pressed={preset.code === code} onClick={() => setCode(preset.code)}>
                {preset.name}
              </button>
            ))}
          </div>
          <CodeEditor code={code} onChange={setCode} problem={problem} t={t} onPoint={setLine} />
        </div>
      </div>
      <div className="playground-stage" ref={stage}>
        <svg viewBox={`0 0 ${PICTURE.width} ${PICTURE.height}`} preserveAspectRatio="none" role="img" aria-label={t.waveLabel(describe(pulses, t))}>
          <linearGradient id="playground-down" gradientUnits="userSpaceOnUse" x1="0" x2="0" y1={PICTURE.baseline} y2={PICTURE.height}>
            <stop offset="0" stopColor="var(--down)" />
            <stop offset="1" stopColor="var(--calm-down)" />
          </linearGradient>
          <path className="ground" d={paths.ground} />
          <path className="band" d={paths.band} />
        </svg>
        <ol className="haptic-bars" aria-hidden="true" ref={bars}>
          {pulses.map(({ start: at, duration }, i) => (
            <li key={i} style={{ left: `${((at - wave.startMs) / wave.spanMs) * 100}%`, width: `${(duration / wave.spanMs) * 100}%` }}>
              <span>{duration} ms</span>
            </li>
          ))}
        </ol>
      </div>
      <div className="playground-feel">
        <button type="button" className="feel-button" disabled={pulses.length === 0 || problem !== undefined} onClick={() => start()}>
          {played ? t.playAgain : t.play}
        </button>
        <label className="sound">
          <input type="checkbox" checked={sound} onChange={(event) => setSound(event.target.checked)} />
          {t.sound}
        </label>
        <p role="status" className="sr-only">{played && t.playing(describe(pulses, t))}</p>
        <p className="playground-note">
          {t.scale} {touch && t.touch[touch]}
        </p>
      </div>
    </section>
  );
}

/** Draws `wave` as sand once the page is idle. Until then, and without WebGL 2, the SVG stays. */
function useSand(wave: Wave, pulses: Pulse[], line: [number, number] | null, bars: RefObject<HTMLOListElement | null>) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const stage = useRef<HTMLDivElement>(null);
  const sand = useRef<SandCanvas | null>(null);
  const shown = useRef<Wave | null>(null);
  const morph = useRef(0);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    const element = canvas.current;
    const place = stage.current;
    if (!element || !place) return;
    let cleanup = () => {};

    const begin = () => {
      const drawing = SandCanvas.create(element);
      if (!drawing) return;
      sand.current = drawing;
      const theme = () => (document.documentElement.classList.contains("dark") ? "dark" : "light");
      const fit = () => {
        const { width, height } = element.getBoundingClientRect();
        const room = place.offsetHeight;
        const next = { width, height, baseline: place.offsetTop + room * POISE.baseline, swing: room * POISE.swing, weight: room * POISE.weight };
        drawing.resize(next, pixelRatio(width, height));
        drawing.draw();
      };
      drawing.setTheme(theme());
      drawing.setWave(shown.current ?? wave);
      fit();
      setReady(true);
      const sizes = new ResizeObserver(fit);
      sizes.observe(element);
      sizes.observe(place);
      const themes = new MutationObserver(() => {
        drawing.setTheme(theme());
        drawing.draw();
      });
      themes.observe(document.documentElement, { attributeFilter: ["class"] });
      const lost = (event: Event) => {
        event.preventDefault();
        setReady(false);
        sand.current = null;
      };
      element.addEventListener("webglcontextlost", lost);
      cleanup = () => {
        sizes.disconnect();
        themes.disconnect();
        element.removeEventListener("webglcontextlost", lost);
      };
    };

    const later = window.requestIdleCallback ?? ((run: () => void) => window.setTimeout(run, 200));
    const cancel = window.cancelIdleCallback ?? window.clearTimeout;
    const waiting = later(begin, { timeout: 1500 });
    return () => {
      cancel(waiting);
      cleanup();
      sand.current = null;
    };
    // The canvas lives as long as the page. The next effect hands over new waves.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const from = shown.current;
    cancelAnimationFrame(morph.current);
    sand.current?.setGlow(null);
    if (!from || !sand.current || matchMedia("(prefers-reduced-motion: reduce)").matches) {
      shown.current = wave;
      sand.current?.setWave(wave);
      sand.current?.draw();
      return;
    }
    const start = performance.now();
    const step = (now: number) => {
      const part = Math.min(1, Math.max(0, now - start) / MORPH_MS);
      const eased = 1 - (1 - part) ** 3;
      const between = part === 1 ? wave : blend(from, wave, eased);
      shown.current = between;
      sand.current?.setWave(between);
      sand.current?.draw();
      if (part < 1) morph.current = requestAnimationFrame(step);
    };
    morph.current = requestAnimationFrame(step);
    return () => cancelAnimationFrame(morph.current);
  }, [wave]);

  const mark = useCallback((on: (pulse: Pulse) => boolean) => {
    pulses.forEach((pulse, i) => bars.current?.children[i]?.toggleAttribute("data-on", on(pulse)));
  }, [pulses, bars]);

  useEffect(() => {
    const written = ({ at }: Pulse) => line !== null && at >= line[0] && at < line[1];
    mark(written);
    sand.current?.setGlow(glowOf(wave, pulses, written));
    sand.current?.draw();
  }, [line, mark, wave, pulses, ready]);

  const drawFrame = useCallback((playedMs: number) => {
    mark((pulse) => playedMs >= pulse.start && playedMs < pulse.start + pulse.duration + AFTERGLOW_MS);
    sand.current?.setGlow(null);
    sand.current?.draw(playedMs);
  }, [mark]);
  return { canvas, stage, ready, drawFrame };
}

function blend(from: Wave, to: Wave, part: number): Wave {
  const mix = (a: Float32Array, b: Float32Array) => {
    const out = new Float32Array(SAMPLES);
    for (let i = 0; i < SAMPLES; i++) out[i] = a[i] + (b[i] - a[i]) * part;
    return out;
  };
  return { ...to, center: mix(from.center, to.center), thickness: mix(from.thickness, to.thickness), intensity: mix(from.intensity, to.intensity) };
}
