/** A small Kotlin highlighter. It keeps the text as it is, so an editor can lie on top of it. */
export type Token = { text: string; kind?: "call" | "number" | "word" | "comment" | "level" };

const PIECES = /(\/\/[^\n]*)|(\b\d[\d_]*(?:\.\d+)?[fFL]?(?![\d_]))|\b(val|var|by|fun|if|else|true|false)\b|\b(LIGHT|MEDIUM|STRONG|HIGH)\b|\b([A-Za-z]\w*)(?=\s*[({])/g;

export function tokensOf(code: string): Token[] {
  const tokens: Token[] = [];
  let end = 0;
  for (const match of code.matchAll(PIECES)) {
    if (match.index > end) tokens.push({ text: code.slice(end, match.index) });
    const kind = match[1] ? "comment" : match[2] ? "number" : match[3] ? "word" : match[4] ? "level" : "call";
    tokens.push({ text: match[0], kind });
    end = match.index + match[0].length;
  }
  tokens.push({ text: code.slice(end) });
  return tokens;
}

/** A value in the code that a slider can change. */
export interface Knob {
  kind: "ms" | "count" | "intensity" | "number";
  from: number;
  to: number;
  value: number;
  min: number;
  max: number;
  step: number;
  write: (value: number) => string;
}

const LEVELS = ["LIGHT", "MEDIUM", "STRONG", "HIGH"];
const VALUES = /\b(LIGHT|MEDIUM|STRONG|HIGH)\b|\b(\d+(?:\.\d+)?)(f\b|(?=\.ms\b))?/g;

/** The value at `caret`, or the closest one before it on the line, or the first one after it. */
export function knobAt(code: string, caret: number): Knob | null {
  const knobs = [...code.matchAll(VALUES)].map((match) => knobOf(code, match));
  if (knobs.length === 0) return null;
  const inside = knobs.find((knob) => caret >= knob.from && caret <= knob.to);
  if (inside) return inside;
  const line = code.lastIndexOf("\n", caret - 1) + 1;
  const before = knobs.filter((knob) => knob.from >= line && knob.to <= caret).at(-1);
  return before ?? knobs.find((knob) => knob.from >= caret) ?? knobs.at(-1)!;
}

function knobOf(code: string, match: RegExpExecArray | RegExpMatchArray): Knob {
  const from = match.index!;
  const [text, level, digits] = match;
  const to = from + (level ?? digits).length;
  if (level) {
    return { kind: "intensity", from, to, value: LEVELS.indexOf(level), min: 0, max: 3, step: 1, write: (value) => LEVELS[value] };
  }
  const value = Number(digits);
  if (code.startsWith(".ms", to)) {
    return { kind: "ms", from, to, value, min: 5, max: Math.max(400, Math.ceil(value / 100) * 100), step: 5, write: String };
  }
  if (text.endsWith("f") || digits.includes(".")) {
    const max = Math.max(1, Math.ceil(value));
    return { kind: "number", from, to, value, min: 0, max, step: 0.05, write: (next) => next.toFixed(2).replace(/0$/, "") };
  }
  return { kind: "count", from, to, value, min: 0, max: Math.max(10, value), step: 1, write: String };
}
