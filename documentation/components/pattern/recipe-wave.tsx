"use client";

import { useEffect, useRef } from "react";
import type { Pulse } from "@/lib/pattern/engine";
import { usePlayer } from "@/lib/pattern/use-pattern";
import { useSmallSand } from "@/lib/pattern/use-small-sand";
import { WavePicture } from "./feel";

/** The wave inside a link to a recipe. It plays, without touch or sound, when the reader points at the link. */
export function RecipeWave({ pulses }: { pulses: Pulse[] }) {
  const place = useRef<HTMLSpanElement>(null);
  const { canvas, ready, drawFrame, settleMs } = useSmallSand(pulses);
  const { play } = usePlayer(settleMs, drawFrame);

  useEffect(() => {
    const link = place.current?.closest("a");
    if (!link) return;
    const run = () => play(pulses, { touch: false });
    const enter = (event: PointerEvent) => event.pointerType === "mouse" && run();
    const focus = () => link.matches(":focus-visible") && run();
    link.addEventListener("pointerenter", enter);
    link.addEventListener("focus", focus);
    return () => {
      link.removeEventListener("pointerenter", enter);
      link.removeEventListener("focus", focus);
    };
  }, [play, pulses]);

  return (
    <span className="feel-picture home-recipe-wave" data-ready={ready || undefined} ref={place}>
      <WavePicture pulses={pulses} />
      <canvas ref={canvas} aria-hidden="true" />
    </span>
  );
}
