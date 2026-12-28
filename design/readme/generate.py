#!/usr/bin/env python3
"""Draws the moving picture at the top of the README. See README.md in this directory."""
import base64
import io
import json
import re
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor
from html import escape
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "design/logo"))
import generate as logo  # noqa: E402

THEMES = {
    "light": {
        "up": logo.UP_TONES, "down": logo.DOWN_TONES, "ink": logo.INK_TONES,
        "text": "#230A36", "call": "#63289A", "value": "#A8301B", "tick": "#FFFAEA",
    },
    # The same numbers as `pigments.dark` in documentation/lib/pattern/sand.ts
    "dark": {
        "up": [(0, "#12041D"), (0.35, "#1A0829"), (0.6, "#260E3A"), (1, "#43206A")],
        "down": [(0, "#4A0F0B"), (0.35, "#7E1C12"), (0.6, "#A52C1B"), (0.85, "#CC4127"), (1, "#F07A58")],
        "ink": [(0, "#E58A2B"), (0.4, "#FFC765"), (0.68, "#FFDC97"), (0.88, "#FFEBBB"), (1, "#FFFAEA")],
        "text": "#FDEECB", "call": "#FFD382", "value": "#FF9D80", "tick": "#FFFAEA",
    },
}

# width, height, line of rest, crest height, thickness, left edge and size of the code
LAYOUTS = {
    "wide": dict(width=1200, height=536, rest=382, swing=100, weight=82, left=76, top=74, font=25, rows=38, pixels=1200),
    "narrow": dict(width=600, height=576, rest=418, swing=84, weight=66, left=28, top=56, font=22.5, rows=38, pixels=760),
}

# Seconds. The code appears line by line, the plate shakes, and the picture rests.
LINE_AT = [0.2, 0.7, 1.4, 2.0, 2.7]
PLAY_AT = 3.5
LENGTH = 11
ROUNDS = 3
SOFT = 60  # width of the soft edge that uncovers the wave


def read_pattern():
    out = subprocess.run(["node", str(ROOT / "design/readme/pattern.mjs")], capture_output=True, text=True, check=True).stdout
    return json.loads(out)


def webp(image, quality):
    data = io.BytesIO()
    image.save(data, "WEBP", quality=quality, method=6)
    return "data:image/webp;base64," + base64.b64encode(data.getvalue()).decode()


def font_face():
    """JetBrains Mono (OFL 1.1) with only the letters of the code."""
    source = next((ROOT / "design/readme").glob("*.woff2"))
    return f"@font-face{{font-family:code;font-weight:600;src:url(data:font/woff2;base64,{base64.b64encode(source.read_bytes()).decode()})}}"


def colored(line, theme):
    pieces = re.split(r"(\b\d+(?=\.ms)|\b[A-Z]{4,}\b|\b[A-Z]\w+(?=\())", line)
    out = ""
    for piece in pieces:
        color = theme["value"] if re.fullmatch(r"\d+|[A-Z]{4,}", piece) else theme["call"] if re.fullmatch(r"[A-Z]\w+", piece) else None
        text = escape(piece)
        out += f'<tspan fill="{color}">{text}</tspan>' if color and piece != "HapticIntensity" else text
    return out


def percent(seconds):
    return f"{seconds / LENGTH * 100:.2f}%"


def picture(pattern, layout, theme):
    w, h = layout["width"], layout["height"]
    grid = (np.arange(len(pattern["center"])) + 0.5) / len(pattern["center"]) * w
    center = lambda x: layout["rest"] - layout["swing"] * np.interp(x, grid, pattern["center"])
    thick = lambda x: layout["weight"] * np.interp(x, grid, pattern["thickness"])
    logo.UP_TONES, logo.DOWN_TONES, logo.INK_TONES = theme["up"], theme["down"], theme["ink"]
    box = (0, 0, w, h)
    flat = logo.sand((lambda x: np.full_like(x, layout["rest"], dtype=float), lambda x: np.full_like(x, 0.01, dtype=float), 0, None), box, layout["pixels"], seed=5)
    full = logo.sand((center, thick, 0, None), box, layout["pixels"], seed=5)

    place = lambda ms: (ms - pattern["startMs"]) / pattern["spanMs"] * w
    # Each finished line shows its part of the wave. The edge of the mask is soft, so no seam runs through the sand.
    move = lambda x: f"{{transform:translateX({x - w:.0f}px)}}"
    wipe, shown, now = [f"0%{move(-SOFT)}"], 0, 0
    lengths = [sum(int(ms) for ms in re.findall(r"(\d+)\.ms", line)) for line in pattern["code"].split("\n")]
    for at, length in zip(LINE_AT, lengths):
        if length:
            now += length
            edge = place(now) if now < sum(lengths) else w + SOFT
            wipe += [f"{percent(at + 0.2)}{move(shown or -SOFT)}", f"{percent(at + 0.2 + length / 160)}{move(edge)}"]
            shown = edge
    wipe.append(f"to{move(w + SOFT)}")

    css = [
        font_face(),
        "text{font-family:code,ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-weight:600;white-space:pre}",
        "@media (prefers-reduced-motion:no-preference){",
        f"#wipe,.l,.g{{animation:{LENGTH}s linear {ROUNDS} both}}#wipe{{animation-name:wipe}}",
        f"@keyframes wipe{{{''.join(wipe)}}}",
    ]
    lines = ""
    for i, line in enumerate(pattern["code"].split("\n")):
        y = layout["top"] + i * layout["rows"]
        lines += f'<text class="l" style="animation-name:l{i}" x="{layout["left"]}" y="{y}" font-size="{layout["font"]}" fill="{theme["text"]}">{colored(line, theme)}</text>'
        css.append(f"@keyframes l{i}{{0%,{percent(LINE_AT[i])}{{opacity:0}}{percent(LINE_AT[i] + 0.18)},to{{opacity:1}}}}")

    grains = ""
    random = np.random.default_rng(3)
    groups = 26
    for g in range(groups):
        force = 0.35 + 0.65 * random.random() ** 1.5
        dots = ""
        # Grains fly only where the pattern vibrates, and higher where it is stronger.
        for pulse in pattern["pulses"]:
            for _ in range(max(2, round(pulse["duration"] / 12))):
                x = place(pulse["start"] + pulse["duration"] * random.random())
                i = int(x / w * len(grid))
                y = center(x) - thick(x) / 2 + 3
                size = random.uniform(1.6, 3.4)
                color = [s[1] for s in theme["ink"]][random.integers(0, 3)]
                dots += f'<path d="M{x:.0f} {y:.0f}h{size:.1f}v{size:.1f}h-{size:.1f}z" fill="{color}" opacity="{0.45 + 0.55 * pattern["intensity"][i]:.2f}"/>'
        top, air = force * layout["swing"] * 1.05, 0.28 + 0.42 * force
        start = PLAY_AT + 0.2 * g / groups
        steps = "".join(
            f"{percent(start + air * part)}{{opacity:1;transform:translateY({-top * 4 * part * (1 - part):.1f}px)}}" for part in np.linspace(0, 1, 9)
        )
        css.append(f"@keyframes g{g}{{0%,{percent(start - 0.01)}{{opacity:0}}{steps}{percent(start + air + 0.02)},to{{opacity:0}}}}")
        grains += f'<g class="g" opacity="0" style="animation-name:g{g}">{dots}</g>'
    # Browsers do not pass the reduced motion setting on to an image. The README asks for `#still` then.
    css.append("}#still:target~g *{animation:none!important}")

    ticks = "".join(
        f'<path d="M{place(ms):.0f} {h - 40}v16" stroke="{theme["tick"]}" stroke-width="2"/>'
        f'<text x="{place(ms) + 8:.0f}" y="{h - 26}" font-size="{16 if w > 800 else 18}" fill="{theme["tick"]}">{ms} ms</text>'
        for ms in range(0, 201, 50 if w > 800 else 100)
    )
    label = "Code of a haptic pattern and its wave: 100 ms at medium strength, a pause of 50 ms, then 50 ms at strong strength."
    return (
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}" role="img" aria-label="{label}">'
        f'<style>{"".join(css)}</style>'
        f'<clipPath id="r"><rect width="{w}" height="{h}" rx="{w / 60:.0f}"/></clipPath><linearGradient id="s"><stop offset="{2 * w / (2 * w + SOFT):.3f}" stop-color="#fff"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></linearGradient>'
        f'<g id="still"/>'
        f'<g clip-path="url(#r)"><mask id="c" maskUnits="userSpaceOnUse" x="0" y="0" width="{w}" height="{h}"><rect id="wipe" x="{-w}" width="{2 * w + SOFT}" height="{h}" fill="url(#s)" transform="translate({SOFT} 0)"/></mask><image href="{webp(flat, 34)}" width="{w}" height="{h}"/>'
        f'<image href="{webp(full, 44)}" width="{w}" height="{h}" mask="url(#c)"/>{grains}{ticks}{lines}</g></svg>\n'
    )


def draw(job):
    pattern, shape, name = job
    path = ROOT / f"public/readme-{shape}-{name}.svg"
    path.write_text(picture(pattern, LAYOUTS[shape], THEMES[name]))
    return f"{path}  {path.stat().st_size // 1024} KB"


if __name__ == "__main__":
    pattern = read_pattern()
    # One process for each picture, because the tones of the logo module are global.
    with ProcessPoolExecutor() as pool:
        for line in pool.map(draw, [(pattern, shape, name) for shape in LAYOUTS for name in THEMES]):
            print(line)
