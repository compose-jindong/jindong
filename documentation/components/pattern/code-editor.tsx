"use client";

import { type PointerEvent, useEffect, useId, useLayoutEffect, useRef, useState } from "react";
import type { Problem } from "@/lib/pattern/engine";
import { explain, type PatternCopy } from "@/lib/pattern/copy";
import { knobAt, tokensOf } from "@/lib/pattern/tokens";

export function Highlighted({ code }: { code: string }) {
  return tokensOf(code).map((token, i) =>
    token.kind ? <span key={i} data-token={token.kind}>{token.text}</span> : token.text,
  );
}

/** A text area on top of highlighted code, and one slider for the value at the caret. */
export function CodeEditor({ code, onChange, problem, t, label, onPoint }: {
  code: string;
  onChange: (code: string) => void;
  problem?: Problem;
  t: PatternCopy;
  label?: string;
  /** The line that the pointer or the caret is on, as positions in the code. Null: none. */
  onPoint?: (line: [number, number] | null) => void;
}) {
  const [caret, setCaret] = useState(0);
  const area = useRef<HTMLTextAreaElement>(null);
  const pending = useRef<number | null>(null);
  const id = useId();
  const knob = knobAt(code, caret);
  const lineStart = knob ? code.lastIndexOf("\n", knob.from) + 1 : 0;
  const owner = knob ? code.slice(lineStart, knob.from).match(/([A-Za-z]\w*)\s*\([^(]*$/)?.[1] : undefined;

  // A screen reader hears the problem after the typing stops, not after each letter.
  const message = problem ? explain(problem, code, t) : "";
  const [spoken, setSpoken] = useState("");
  useEffect(() => {
    const later = setTimeout(() => setSpoken(message), 700);
    return () => clearTimeout(later);
  }, [message]);

  // The slider rewrites the text, so the caret has to follow the value.
  useLayoutEffect(() => {
    if (pending.current === null || document.activeElement !== area.current) return;
    area.current?.setSelectionRange(pending.current, pending.current);
    pending.current = null;
  }, [code]);

  // iPhones zoom into fields with small text. This keeps the code in one line instead; pinching still works there.
  const keepZoom = () => {
    if (!/iPhone|iPad/.test(navigator.userAgent)) return;
    document.querySelector('meta[name="viewport"]')?.setAttribute("content", "width=device-width, initial-scale=1, maximum-scale=1");
  };

  const pointAt = (at: number, text = code) => {
    const end = text.indexOf("\n", at);
    onPoint?.([text.lastIndexOf("\n", at - 1) + 1, end < 0 ? text.length : end]);
  };
  const pointUnder = (event: PointerEvent<HTMLTextAreaElement>) => {
    if (event.pointerType !== "mouse") return;
    const { top, height } = event.currentTarget.getBoundingClientRect();
    const lines = code.split("\n");
    const line = Math.floor(((event.clientY - top) / height) * (lines.length + 1));
    if (line < lines.length) pointAt(lines.slice(0, line).join("\n").length + (line > 0 ? 1 : 0));
    else onPoint?.(null);
  };

  const move = (value: number) => {
    if (!knob) return;
    pointAt(knob.from);
    const text = knob.write(value);
    pending.current = knob.from + text.length;
    setCaret(knob.from);
    onChange(code.slice(0, knob.from) + text + code.slice(knob.to));
  };

  return (
    <div className="code-editor">
      <div className="code-editor-field">
        <div className="code-editor-lines">
        <pre aria-hidden="true">
          <code>
            {knob ? (
              <>
                <Highlighted code={code.slice(0, knob.from)} />
                <mark><Highlighted code={code.slice(knob.from, knob.to)} /></mark>
                <Highlighted code={code.slice(knob.to)} />
              </>
            ) : (
              <Highlighted code={code} />
            )}
            {"\n"}
          </code>
        </pre>
        <textarea
          ref={area}
          value={code}
          aria-label={label ?? t.editor}
          aria-invalid={problem ? true : undefined}
          aria-describedby={`${id}-problem`}
          onPointerDown={keepZoom}
          spellCheck={false}
          autoCapitalize="off"
          autoCorrect="off"
          autoComplete="off"
          translate="no"
          onChange={(event) => {
            setCaret(event.target.selectionStart);
            onChange(event.target.value);
          }}
          onSelect={(event) => {
            setCaret(event.currentTarget.selectionStart);
            pointAt(event.currentTarget.selectionStart);
          }}
          onPointerMove={pointUnder}
          onPointerLeave={() => onPoint?.(null)}
          onBlur={() => onPoint?.(null)}
        />
        </div>
      </div>
      <div className="code-editor-foot">
        {knob && !problem && (
          <label className="knob">
            <span>
              {owner && <code>{owner}</code>} {t.slider[knob.kind]}
            </span>
            <input
              type="range"
              aria-label={[owner, t.slider[knob.kind]].filter(Boolean).join(" ")}
              min={knob.min}
              max={knob.max}
              step={knob.step}
              value={knob.value}
              aria-valuetext={knob.write(knob.value) + (knob.kind === "ms" ? " ms" : "")}
              onChange={(event) => move(Number(event.target.value))}
              onPointerUp={() => onPoint?.(null)}
              onBlur={() => onPoint?.(null)}
            />
          </label>
        )}
        <p id={`${id}-problem`} className="code-problem">{message}</p>
        <p role="status" className="sr-only">{spoken}</p>
      </div>
    </div>
  );
}
