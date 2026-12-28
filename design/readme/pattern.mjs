// Prints the wave of each code line in README's first example, so that generate.py can draw it.
// Run by generate.py. Needs Node.js 22.18 or later, which reads TypeScript files.
import { compile } from "../../documentation/engine/dist/jindong-engine.mjs";
import { drawWave } from "../../documentation/lib/pattern/wave.ts";

const code = `Jindong(taps) {
    Haptic(100.ms)
    Delay(50.ms)
    Haptic(50.ms, HapticIntensity.STRONG)
}`;

const { pulses, problem } = compile(code);
if (problem) throw new Error(problem.kind);
const wave = drawWave(pulses);
console.log(JSON.stringify({ code, pulses, ...wave, center: [...wave.center], thickness: [...wave.thickness], intensity: [...wave.intensity] }));
