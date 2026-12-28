import { SAMPLES, soften, type Frame, type Wave } from "./wave";

/**
 * Draws a wave as sand on a shaking plate, with the light and the grain of the logo.
 * The formulas follow `sand()` in design/logo/generate.py.
 *
 * Nothing moves by itself. A frame is drawn when the wave, the size, or the theme changes, and while
 * a pattern plays.
 */

type Stops = [number, string][];

/** Each theme uses the three pigments of the logo: the ground above, the ground below, and the wave. */
export const pigments: Record<"light" | "dark", { up: Stops; down: Stops; ink: Stops }> = {
  light: {
    up: [[0, "#FFC765"], [0.35, "#FFDC97"], [0.6, "#FFEBBB"], [1, "#FFFAEA"]],
    down: [[0, "#7E1C12"], [0.35, "#B93220"], [0.6, "#D4472C"], [0.85, "#F07A58"], [1, "#FFB898"]],
    ink: [[0, "#12041D"], [0.4, "#2A0E3F"], [0.68, "#4B1F72"], [0.88, "#8A45AE"], [1, "#D58AC8"]],
  },
  dark: {
    up: [[0, "#12041D"], [0.35, "#1A0829"], [0.6, "#260E3A"], [1, "#43206A"]],
    down: [[0, "#4A0F0B"], [0.35, "#7E1C12"], [0.6, "#A52C1B"], [0.85, "#CC4127"], [1, "#F07A58"]],
    ink: [[0, "#E58A2B"], [0.4, "#FFC765"], [0.68, "#FFDC97"], [0.88, "#FFEBBB"], [1, "#FFFAEA"]],
  },
};

const COMMON = `#version 300 es
precision highp float;
precision highp int;
uniform sampler2D uWave;   // row 0: center, thickness, intensity, far center; row 1: glow
uniform vec2 uSize;        // CSS pixels
uniform float uBaseline, uSwing, uWeight, uFeature;
uniform vec3 uTime;        // start ms, span ms, played ms (below 0: still)
vec4 along(float x, int row) {
  float p = clamp(x / uSize.x, 0.0, 1.0) * ${SAMPLES}.0 - 0.5;
  int i = int(floor(p));
  return mix(texelFetch(uWave, ivec2(clamp(i, 0, ${SAMPLES - 1}), row), 0),
             texelFetch(uWave, ivec2(clamp(i + 1, 0, ${SAMPLES - 1}), row), 0), fract(p));
}
vec4 wave(float x) { return along(x, 0); }
// How long ago the pattern passed x, in seconds. Below 0: not yet.
float since(float x) { return (uTime.z - uTime.x - x / uSize.x * uTime.y) / 1000.0; }
uint pcg(uint v) {
  uint s = v * 747796405u + 2891336453u;
  uint w = ((s >> ((s >> 28u) + 4u)) ^ s) * 277803737u;
  return (w >> 22u) ^ w;
}
float unit(uint v) { return float(v >> 8u) / 16777216.0; }
`;

const GROUND_VERTEX = `#version 300 es
void main() { gl_Position = vec4(vec2(gl_VertexID == 1 ? 3 : -1, gl_VertexID == 2 ? 3 : -1), 0, 1); }`;

const GROUND_FRAGMENT = `${COMMON}
uniform sampler2D uTones;  // rows: up, down, ink
uniform float uRatio;      // device pixels per CSS pixel
uniform float uFrame;
uniform vec2 uGrounds;     // rows of the tones above and below the wave
uniform vec2 uCalm;        // light of each ground far from the wave
out vec4 color;
vec3 tone(float row, float value) { return texture(uTones, vec2(clamp(value, 0.002, 0.998), row)).rgb; }
float strand(float p, float at, float size, float phase, float x) {
  float d = (p - at - 0.10 * sin(6.2832 * x / uSize.x + phase)) / size;
  return exp(-d * d);
}
void main() {
  vec2 at = vec2(gl_FragCoord.x, uSize.y * uRatio - gl_FragCoord.y);
  float x = at.x / uRatio, y = at.y / uRatio;
  vec4 w = wave(x);
  float ago = since(x);
  float stir = uTime.z >= 0.0 && ago > 0.0 ? w.z * exp(-ago * 6.0) : 0.0;
  float swing = uSwing * (1.0 + 0.22 * stir * cos(ago * 60.0));
  float center = uBaseline - w.x * swing;
  float weight = w.y * uWeight;
  vec4 next = wave(x + 2.0), before = wave(x - 2.0);
  float slope = -(next.x - before.x) * swing / 4.0;
  float slant = sqrt(1.0 + slope * slope);
  float away = y - center;
  float far = y - (uBaseline - w.w * swing);
  float inside = (weight * 0.5 - abs(away)) / slant;
  float across = away / (weight * 0.5 + 0.001);

  // Crests shake most, so sand leaves the wave there and stays where the line is steep.
  float shake = smoothstep(0.0, 0.55, w.y) / (1.0 + 1.4 * abs(slope));
  float spread = (1.2 + 15.0 * shake * (1.0 + 3.0 * stir)) * uFeature;
  float chance = (inside > 0.0 ? 1.0 - 0.30 * shake * exp(-inside / (spread * 0.45)) : 0.55 * exp(inside / spread))
    * pow(smoothstep(0.0, 8.0, weight), 0.7);

  uvec2 cell = uvec2(at / max(1.0, uRatio * 0.7));
  uint seed = pcg(cell.x + pcg(cell.y + (stir > 0.02 ? uint(uFrame) : 0u)));
  float a = unit(seed), b = unit(pcg(seed)), c = unit(pcg(seed + 1u)), d = unit(pcg(seed + 2u));
  float noise = (b + c + d - 1.5) * 2.0;

  if (a < chance) {
    float light = 0.34 + 0.30 * strand(across, -0.62, 0.30, 0.0, x) * (0.35 + 0.65 * shake)
      + 0.255 * strand(across, -0.30, 0.07, 1.2, x) + 0.20 * strand(across, 0.18, 0.05, 2.6, x) * (1.0 - 0.6 * shake)
      + 0.16 * strand(across, 0.52, 0.12, 4.0, x) - 0.14 * smoothstep(0.3, 1.0, across);
    light += along(x, 1).x;
    color = vec4(tone(0.8333, light + 0.13 * noise * (1.15 - 0.55 * light)), 1.0);
    return;
  }
  // The light follows the wave nearby and calms down far from it.
  float bent = mix(away / slant, far, smoothstep(10.0, 90.0, abs(away) / uFeature));
  float q = bent / (90.0 * uFeature);
  float light = 0.55 + 0.24 * exp(-abs(q) * 1.5) * shake + 0.20 * strand(q, -0.62, 0.16, 0.6, x)
    + 0.16 * strand(q, -1.25, 0.10, 2.0, x) + 0.14 * strand(q, 0.75, 0.20, 3.4, x) + 0.10 * strand(q, 1.5, 0.10, 5.0, x)
    - 0.22 * smoothstep(0.9, 2.6, abs(q));
  // Far from the wave the ground is even and quiet, because text lies there.
  float calm = smoothstep(1.0, 2.7, abs(q));
  bool below = away + noise * 1.6 * uFeature > 0.0;
  light = mix(light, below ? uCalm.y : uCalm.x, calm);
  float grain = noise * (1.15 - 0.55 * light) * (1.0 - 0.45 * calm);
  // Without a wave between them, the two grounds mix where they meet.
  float row = below ? uGrounds.y : uGrounds.x;
  color = vec4(tone(row, light + (row > 0.3 ? 0.15 : 0.08) * grain), 1.0);
}`;

/** Grains that a haptic throws up. They start when the pattern passes them and fall back. */
const GRAIN_VERTEX = `${COMMON}
uniform float uRatio;
uniform float uCount;
out float vShade;
out float vFade;
void main() {
  uint seed = pcg(uint(gl_VertexID) + 77u);
  float x = (float(gl_VertexID) + unit(seed)) / uCount * uSize.x;
  vec4 w = wave(x);
  float ago = since(x);
  float force = unit(pcg(seed));
  force = 0.25 + 0.75 * force * force;
  float side = unit(pcg(seed + 1u)) - 0.5;
  float speed = w.z * force * 5.4 * uSwing;
  float gravity = 14.0 * uSwing;
  float life = 2.0 * speed / gravity;
  float top = uBaseline - w.x * uSwing - w.y * uWeight * 0.5;
  vec2 p = vec2(x + side * ago * uSwing * 0.5, top + 3.0 - speed * ago + 0.5 * gravity * ago * ago);
  bool alive = ago > 0.0 && ago < life && w.z > 0.0;
  vShade = unit(pcg(seed + 2u));
  vFade = alive ? 1.0 : 0.0;
  gl_Position = alive ? vec4(p.x / uSize.x * 2.0 - 1.0, 1.0 - p.y / uSize.y * 2.0, 0, 1) : vec4(2, 2, 2, 1);
  gl_PointSize = (0.9 + 1.3 * unit(pcg(seed + 3u))) * max(uRatio, 1.0) * mix(0.8, 1.2, uFeature);
}`;

const GRAIN_FRAGMENT = `${COMMON}
uniform sampler2D uTones;
in float vShade;
in float vFade;
out vec4 color;
void main() { color = vec4(texture(uTones, vec2(0.12 + 0.62 * vShade * vShade, 0.8333)).rgb, vFade); }`;

/** The last grain is back on the plate by then. */
export const SETTLE_MS = 900;

/** The ground above the wave and the ground below it. */
export type Grounds = readonly ["up" | "down", "up" | "down"];

const ROWS = { up: 0.1667, down: 0.5 };

/** Light of a ground far from the wave. Longer texts lie on the brighter upper ground. */
const CALM = { light: { up: 0.64, down: 0.33 }, dark: { up: 0.33, down: 0.33 } };

export class SandCanvas {
  private painted?: "light" | "dark";
  private readonly gl: WebGL2RenderingContext;
  private readonly ground: Program;
  private readonly grains: Program;
  private readonly data = new Float32Array(SAMPLES * 8);
  private frame: Frame = { width: 1, height: 1, baseline: 0, swing: 0, weight: 0 };
  private wave: Wave | null = null;
  private ratio = 1;
  private count = 0;
  private theme: "light" | "dark" = "light";
  private grounds: Grounds = ["up", "down"];
  private glow: Float32Array | null = null;

  /** Returns null when the browser cannot draw it. The page then keeps its SVG. */
  static create(canvas: HTMLCanvasElement): SandCanvas | null {
    try {
      const gl = canvas.getContext("webgl2", { antialias: false, powerPreference: "low-power" });
      return gl ? new SandCanvas(canvas, gl) : null;
    } catch {
      return null;
    }
  }

  private constructor(private readonly canvas: HTMLCanvasElement, gl: WebGL2RenderingContext) {
    this.gl = gl;
    this.ground = new Program(gl, GROUND_VERTEX, GROUND_FRAGMENT);
    this.grains = new Program(gl, GRAIN_VERTEX, GRAIN_FRAGMENT);
    gl.bindVertexArray(gl.createVertexArray());
    for (const unit of [0, 1]) {
      gl.activeTexture(gl.TEXTURE0 + unit);
      gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
      const filter = unit === 0 ? gl.NEAREST : gl.LINEAR;
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, filter);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, filter);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    }
  }

  resize(frame: Frame, ratio: number) {
    this.frame = frame;
    this.ratio = ratio;
    this.count = Math.round(Math.min(9000, frame.width * 6));
    const width = Math.round(frame.width * ratio);
    const height = Math.round(frame.height * ratio);
    if (this.canvas.width !== width || this.canvas.height !== height) {
      this.canvas.width = width;
      this.canvas.height = height;
    }
  }

  setGrounds(grounds: Grounds) {
    this.grounds = grounds;
  }

  setTheme(theme: "light" | "dark") {
    if (theme === this.painted) return;
    this.theme = this.painted = theme;
    const { up, down, ink } = pigments[theme];
    const pixels = new Uint8Array(256 * 3 * 4);
    [up, down, ink].forEach((stops, row) => fillTones(pixels, row, stops));
    const { gl } = this;
    gl.activeTexture(gl.TEXTURE1);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA8, 256, 3, 0, gl.RGBA, gl.UNSIGNED_BYTE, pixels);
  }

  setWave(wave: Wave) {
    if (wave === this.wave) return;
    this.wave = wave;
    this.upload();
  }

  /** Extra light for each sample. One haptic lights up as one piece, however many bends it has. */
  setGlow(glow: Float32Array | null) {
    if (glow === this.glow) return;
    this.glow = glow;
    this.upload();
  }

  private upload() {
    const { wave, glow } = this;
    if (!wave) return;
    const far = soften(wave.center, 0.05);
    for (let i = 0; i < SAMPLES; i++) {
      this.data.set([wave.center[i], wave.thickness[i], wave.intensity[i], far[i]], i * 4);
      this.data[(SAMPLES + i) * 4] = glow ? glow[i] : 0;
    }
    const { gl } = this;
    gl.activeTexture(gl.TEXTURE0);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA32F, SAMPLES, 2, 0, gl.RGBA, gl.FLOAT, this.data);
  }

  /** `playedMs` is the time since the pattern started, or -1 for the still picture. */
  draw(playedMs = -1) {
    const { gl, wave, frame, grounds } = this;
    if (!wave || gl.isContextLost()) return;
    gl.viewport(0, 0, this.canvas.width, this.canvas.height);
    for (const program of playedMs >= 0 ? [this.ground, this.grains] : [this.ground]) {
      program.use();
      program.set("uWave", 0, "int");
      program.set("uTones", 1, "int");
      program.set("uSize", [frame.width, frame.height]);
      program.set("uBaseline", frame.baseline);
      program.set("uSwing", frame.swing);
      program.set("uWeight", frame.weight);
      program.set("uFeature", frame.weight / 110);
      program.set("uRatio", this.ratio);
      program.set("uTime", [wave.startMs, wave.spanMs, playedMs]);
      if (program === this.ground) {
        program.set("uFrame", Math.floor(Math.max(0, playedMs) / 16));
        program.set("uGrounds", grounds.map((ground) => ROWS[ground]));
        program.set("uCalm", grounds.map((ground) => CALM[this.theme][ground]));
        gl.drawArrays(gl.TRIANGLES, 0, 3);
      } else {
        program.set("uCount", this.count);
        gl.drawArrays(gl.POINTS, 0, this.count);
      }
    }
  }
}

class Program {
  private readonly program: WebGLProgram;
  private readonly places = new Map<string, WebGLUniformLocation | null>();

  constructor(private readonly gl: WebGL2RenderingContext, vertex: string, fragment: string) {
    this.program = gl.createProgram();
    for (const [type, source] of [[gl.VERTEX_SHADER, vertex], [gl.FRAGMENT_SHADER, fragment]] as const) {
      const shader = gl.createShader(type)!;
      gl.shaderSource(shader, source);
      gl.compileShader(shader);
      gl.attachShader(this.program, shader);
    }
    gl.linkProgram(this.program);
    if (!gl.getProgramParameter(this.program, gl.LINK_STATUS)) {
      const logs = (gl.getAttachedShaders(this.program) ?? []).map((shader) => gl.getShaderInfoLog(shader));
      throw new Error([gl.getProgramInfoLog(this.program), ...logs].join("\n"));
    }
  }

  use() {
    this.gl.useProgram(this.program);
  }

  set(name: string, value: number | number[], type: "float" | "int" = "float") {
    const { gl } = this;
    if (!this.places.has(name)) this.places.set(name, gl.getUniformLocation(this.program, name));
    const place = this.places.get(name) ?? null;
    if (typeof value === "number") type === "int" ? gl.uniform1i(place, value) : gl.uniform1f(place, value);
    else if (value.length === 2) gl.uniform2f(place, value[0], value[1]);
    else gl.uniform3f(place, value[0], value[1], value[2]);
  }
}

const toLinear = (c: number) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
const toSrgb = (c: number) => (c <= 0.0031308 ? c * 12.92 : 1.055 * c ** (1 / 2.4) - 0.055);

function fillTones(pixels: Uint8Array, row: number, stops: Stops) {
  const colors = stops.map(([, hex]) => [1, 3, 5].map((i) => toLinear(parseInt(hex.slice(i, i + 2), 16) / 255)));
  for (let i = 0; i < 256; i++) {
    const at = i / 255;
    const right = Math.max(1, stops.findIndex(([stop]) => stop >= at));
    const [from, to] = [stops[right - 1][0], stops[right][0]];
    const part = (at - from) / (to - from);
    const offset = (row * 256 + i) * 4;
    for (let c = 0; c < 3; c++) {
      pixels[offset + c] = Math.round(255 * toSrgb(colors[right - 1][c] + (colors[right][c] - colors[right - 1][c]) * part));
    }
    pixels[offset + 3] = 255;
  }
}
