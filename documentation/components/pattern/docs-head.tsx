"use client";

import type { ReactNode } from "react";
import { compile } from "@/lib/pattern/engine";
import { UP_DOWN } from "@/lib/pattern/ground";
import { SandBand } from "./ground";

const taps = compile("Jindong(taps) {\n    Haptic(100.ms)\n    Delay(50.ms)\n    Haptic(50.ms, HapticIntensity.STRONG)\n}");
const pattern = taps.problem ? [] : taps.pulses;

/** The head of the first page of the documentation: the title stands on the same sand as the home page. */
export function DocsHead({ children }: { children: ReactNode }) {
  return (
    <header className="docs-head">
      <div className="docs-head-words">{children}</div>
      <SandBand grounds={UP_DOWN} strength={0.8} loss={0.7} pattern={pattern} />
    </header>
  );
}
