"use client";

import { useState } from "react";
import { compile } from "@/lib/pattern/engine";
import { useSmallSand } from "@/lib/pattern/use-small-sand";
import { usePlayer } from "@/lib/pattern/use-pattern";
import { frameOf } from "@/lib/pattern/wave";
import { Highlighted } from "./code-editor";
import { WavePicture } from "./feel";

const PICTURE = frameOf(800, 150);
const PATTERN = `Jindong(likes, playOnInitialComposition = false) {
    Haptic(30.ms, HapticIntensity.LIGHT)
    Delay(40.ms)
    Haptic(60.ms, HapticIntensity.STRONG)
}`;
const compiled = compile(PATTERN);
const pulses = compiled.problem ? [] : compiled.pulses;

export function LikeDemo({ button }: { button: string }) {
  const [likes, setLikes] = useState(0);
  const { canvas, ready, drawFrame, settleMs } = useSmallSand(pulses);
  const { play } = usePlayer(settleMs, drawFrame);

  return (
    <div className="like-demo">
      <pre>
        <code>
          <Highlighted code={"var likes by remember { mutableStateOf(0) }\n\n" + PATTERN + `\n\nButton(onClick = { likes++ }) {\n    Text("${button} $likes")\n}`} />
        </code>
      </pre>
      <div className="feel-picture" data-ready={ready || undefined}>
        <WavePicture pulses={pulses} picture={PICTURE} />
        <canvas ref={canvas} aria-hidden="true" />
      </div>
      <div className="feel-bar">
        <button
          type="button"
          className="feel-button"
          aria-label={`${button} ${likes}`}
          onClick={() => {
            setLikes(likes + 1);
            play(pulses);
          }}
        >
          {button} {likes}
        </button>
      </div>
    </div>
  );
}
