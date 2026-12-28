"use client";

import { type CSSProperties, type ReactNode, useCallback, useMemo, useRef, useState } from "react";
import { describe, patternCopy } from "@/lib/pattern/copy";
import type { Pulse } from "@/lib/pattern/engine";
import { useSmallSand } from "@/lib/pattern/use-small-sand";
import { usePattern, usePlayer, useTouch } from "@/lib/pattern/use-pattern";
import { drawWave, frameOf, POISE, SMALL, wavePaths } from "@/lib/pattern/wave";
import { CopyButton } from "@/components/copy-line";
import { CodeEditor } from "./code-editor";

const PICTURE = frameOf(800, 104);

/** A code example with its wave. The code stays plain until the reader asks to edit it. */
export function Feel({ code: original, lang, children }: { code: string; lang: string; children: ReactNode }) {
  const t = patternCopy(lang);
  const [code, setCode] = useState<string | null>(null);
  const { pulses, problem } = usePattern(code ?? original);
  const touch = useTouch();
  const [played, setPlayed] = useState(false);
  const { canvas, ready, drawFrame, settleMs } = useSmallSand(pulses);
  const { play } = usePlayer(settleMs, drawFrame);
  const editor = useRef<HTMLDivElement>(null);

  const edit = useCallback(() => {
    setCode(original);
    requestAnimationFrame(() => editor.current?.querySelector("textarea")?.focus());
  }, [original]);

  return (
    <>
    <div className="feel not-prose" data-editing={code === null ? undefined : ""}>
      {code === null ? children : (
        <div className="feel-edit" ref={editor}>
          <CodeEditor code={code} onChange={setCode} problem={problem} t={t} />
        </div>
      )}
      <div className="feel-picture" data-ready={ready || undefined} style={{ "--rest": `${POISE.baseline * 100}%` } as CSSProperties}>
        <WavePicture pulses={pulses} label={t.waveLabel(describe(pulses, t))} />
        <canvas ref={canvas} aria-hidden="true" />
      </div>
      <div className="feel-bar">
        <button type="button" className="feel-button" disabled={pulses.length === 0 || problem !== undefined} onClick={() => { play(pulses); setPlayed(true); }}>
          {t.play}
        </button>
        <button type="button" className="plain" onClick={code === null ? edit : () => setCode(null)}>
          {code === null ? t.edit : t.reset}
        </button>
        {code !== null && <CopyButton text={code} copy={t.copy} copied={t.copied} className="plain" />}
      </div>
    </div>
    <p role="status" className="sr-only">{played && t.playing(describe(pulses, t))}</p>
    {played && touch && <p className="feel-note not-prose">{t.touch[touch]}</p>}
    </>
  );
}

export function WavePicture({ pulses, label, picture = PICTURE }: { pulses: readonly Pulse[]; label?: string; picture?: typeof PICTURE }) {
  const { ground, band } = useMemo(() => wavePaths(drawWave(pulses, SMALL), picture), [pulses, picture]);
  return (
    <svg viewBox={`0 0 ${picture.width} ${picture.height}`} preserveAspectRatio="none" role={label ? "img" : undefined} aria-label={label} aria-hidden={label ? undefined : true}>
      <path className="ground" d={ground} />
      <path className="band" d={band} />
    </svg>
  );
}
