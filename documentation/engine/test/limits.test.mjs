// A link can carry any code, so no code may crash or freeze the page.
import assert from "node:assert/strict";
import { test } from "node:test";
import { compile } from "../dist/jindong-engine.mjs";

const jindong = (body) => `Jindong(taps) {\n${body}\n}`;
const pattern = (name, body) => `val ${name} = buildHapticPattern {\n${body}\n}\n`;
const doubled = (operator) =>
  pattern("p0", "haptic(9.ms)") +
  Array.from({ length: 40 }, (_, i) => `val p${i + 1} = p${i} ${operator} p${i}\n`).join("") +
  jindong("Clip(p40)");
const nest = (repeat, inside) => jindong(`${repeat}(500) {\n`.repeat(3) + inside + "\n}".repeat(3));

const tooLong = {
  "nested parentheses": jindong(`Haptic(${"(".repeat(3000)}1${")".repeat(3000)}.ms)`),
  "many minus signs": jindong(`Haptic(${"-".repeat(3000)}1.ms)`),
  "nested blocks": jindong("Sequence {\n".repeat(900) + "}\n".repeat(900)),
  "nested builders": `val p = ${"buildHapticPattern { Clip(".repeat(900)}`,
  "an empty pattern, repeated": pattern("p", "") + jindong("Clip(p.repeated(2000000000))"),
  "a repeat count that overflows": pattern("p", "haptic(9.ms)\nhaptic(9.ms)") + jindong("Clip(p.repeated(2147483647))"),
  "a pattern that doubles with +": doubled("+"),
  "a pattern that doubles with then": doubled("then"),
  "Repeat in Repeat": nest("Repeat", "Haptic(9.ms)"),
  "empty Repeat in Repeat": nest("Repeat", ""),
  "RepeatWithIndex in RepeatWithIndex": nest("RepeatWithIndex", "Haptic(9.ms)"),
  "empty RepeatWithIndex in RepeatWithIndex": nest("RepeatWithIndex", ""),
  "Clip in Repeat": pattern("p", "haptic(9.ms)\nhaptic(9.ms)") + jindong("Repeat(400) { Clip(p) }"),
  "loops in Repeat(0)": jindong(`Repeat(0) {\n${"RepeatWithIndex(500) {\n".repeat(3)}${"}\n".repeat(4)}`),
  "a long pattern that a loop reverses": `${pattern("p", "Repeat(400) { haptic(9.ms) }")}${jindong(`RepeatWithIndex(400) {\n${"val q = p.reversed()\n".repeat(100)}}`)}`,
  "a loop with many names": jindong(`${Array.from({ length: 400 }, (_, i) => `val v${i} = 1\n`).join("")}RepeatWithIndex(400) {\n}`),
  "too many lines": jindong("Haptic(9.ms)\n".repeat(700)),
};

for (const [name, code] of Object.entries(tooLong)) {
  test(`refuses ${name}`, () => {
    const start = performance.now();
    assert.equal(compile(code).problem?.kind, "tooLong");
    assert.ok(performance.now() - start < 1000, "too slow");
  });
}

const notNumbers = ["(0/0).ms", "(1/0).seconds - (1/0).seconds", "0.ms * (1/0)", "0.ms / 0", "-(0/0).seconds"];
for (const value of notNumbers) {
  test(`explains val gap = ${value}`, () => {
    assert.ok(compile(`val gap = ${value}`).problem);
  });
}

for (const value of ["99999999999999999999999.ms", "(1/0).ms", "(0/0).ms", "9.ms, HapticIntensity.Custom(0/0)", "constructor", "__proto__"]) {
  test(`survives Haptic(${value})`, () => {
    compile(jindong(`Haptic(${value})`));
  });
}

const accepted = {
  "a few levels of parentheses": [jindong(`Haptic(${"(".repeat(20)}5${")".repeat(20)}.ms)`), 1],
  "a small Repeat in Repeat": [jindong("Repeat(3) {\nRepeat(20) {\nHaptic(9.ms)\nDelay(9.ms)\n}\n}"), 60],
  "Clip in a small Repeat": [pattern("p", "haptic(9.ms)\nhaptic(9.ms)") + jindong("Repeat(5) { Clip(p) }"), 10],
  "joined patterns": [pattern("p", "haptic(9.ms)\nhaptic(9.ms)") + "val q = p then p.repeated(3) + p.reversed()", 10],
};

for (const [name, [code, haptics]] of Object.entries(accepted)) {
  test(`plays ${name}`, () => {
    const { problem, pulses } = compile(code);
    assert.equal(problem ?? null, null);
    assert.equal(pulses.length, haptics);
  });
}

test("survives random code", () => {
  // Always the same sequence, so a failure can be repeated.
  let seed = 7;
  const random = (limit) => (seed = (seed * 48271) % 2147483647) % limit;
  const pick = (list) => list[random(list.length)];
  const number = () => pick(["0", "1", "-1", "9", "400", "500", "2147483647", "1e9", "0.5f", "(0/0)", "(1/0)", "i", "p"]);
  const time = () => pick([`${number()}.ms`, `${number()}.seconds`, `${number()}.ms * ${number()}`, `${number()}.ms / ${number()}`, "p", ""]);
  const value = () => pick(["p", "buildHapticPattern { haptic(9.ms) }", `p.repeated(${number()})`, `p.timeStretch(${number()})`, `p.scaleIntensity(${number()})`, "p.reversed()", "p + p", "p then p", time(), number()]);
  const line = (depth) => {
    if (depth > 4) return `Haptic(${time()})`;
    const inside = () => Array.from({ length: random(4) }, () => line(depth + 1)).join("\n");
    return pick([
      () => `Haptic(${time()}, HapticIntensity.Custom(${number()}))`,
      () => `Delay(${time()})`,
      () => `val p = ${value()}`,
      () => `Clip(${value()})`,
      () => `Repeat(${number()}) {\n${inside()}\n}`,
      () => `RepeatWithIndex(${number()}) { i ->\n${inside()}\n}`,
      () => `Sequence {\n${inside()}\n}`,
      () => pick(["}", "{", "(", ")", "Jindong", ".", "->", "<", "\u0000", "\"", "val", "="]),
    ])();
  };
  for (let round = 0; round < 3000; round++) {
    const code = `${pattern("p", "haptic(9.ms)\ndelay(9.ms)\nhaptic(9.ms)")}val p = ${value()}\n${jindong(line(0) + "\n" + line(0))}`;
    const start = performance.now();
    assert.doesNotThrow(() => compile(code), code);
    assert.ok(performance.now() - start < 1000, `too slow:\n${code}`);
  }
});
