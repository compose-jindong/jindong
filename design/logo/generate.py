#!/usr/bin/env python3
"""Draws every Jindong logo file. See README.md in this directory."""
import argparse
import io
import json
import re
import subprocess
from functools import lru_cache
from html import escape
from math import pi
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
TAGLINE = ROOT / "documentation/lib/tagline.json"

UP, DOWN, INK = "#FFE7AE", "#CC4127", "#230A36"
UP_TONES = [(0, "#FFC765"), (0.35, "#FFDC97"), (0.6, "#FFEBBB"), (1, "#FFFAEA")]
DOWN_TONES = [(0, "#7E1C12"), (0.35, "#B93220"), (0.6, "#D4472C"), (0.85, "#F07A58"), (1, "#FFB898")]
INK_TONES = [(0, "#12041D"), (0.4, "#2A0E3F"), (0.68, "#4B1F72"), (0.88, "#8A45AE"), (1, "#D58AC8")]

# The logo on the launch screen of the sample app at night, in the dark colors of the app
NIGHT_UP_TONES = [(0, "#0F0419"), (0.35, "#1A0829"), (0.6, "#29123C"), (1, "#45265E")]
NIGHT_DOWN_TONES = [(0, "#4E0F0A"), (0.35, "#7A1B12"), (0.6, "#A52C1B"), (0.85, "#C8452D"), (1, "#E98263")]
NIGHT_INK_TONES = [(0, "#D9822B"), (0.4, "#FFC765"), (0.68, "#FFDC97"), (0.88, "#FFEBBB"), (1, "#FFFAEA")]


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


# --- Shapes: center line, thickness, and where the wave ends. The icon grid is 512 x 512. ---


def damped(x0, half, ratio_x, soft):
    """A wave whose half periods shrink by ratio_x. Returns the wave and the count of half periods."""
    limit = half / (1 - ratio_x)

    def count(x):
        return -np.log(np.maximum(1 - (x - x0) / limit, 1e-3)) / np.log(1 / ratio_x)

    return lambda x: np.tanh(soft * np.cos(pi * count(x))) / np.tanh(soft), count


def full():
    wave, n = damped(70, 152, 0.86, 1.0)
    center = lambda x: 262 - 116 * 0.60 ** np.maximum(n(x), -2.5) * wave(x)
    thick = lambda x: (
        (104 + 14 * np.cos(pi * n(x)) ** 2) * 0.80 ** np.maximum(n(x), -0.6) * (1 - 0.80 * smooth(230, 470, x))
    )
    return center, thick, 436, (372, 468)


def small():
    """For 32 px and below: one crest, and thicker."""
    wave, n = damped(118, 204, 0.84, 1.0)
    center = lambda x: 258 - 112 * 0.56 ** np.maximum(n(x), -2.5) * wave(x)
    thick = lambda x: (124 + 12 * np.cos(pi * n(x)) ** 2) * (1 - 0.70 * smooth(170, 420, x))
    return center, thick, 404, None


def banner():
    """1500 x 500. The left side stays calm for the text."""
    wave, n = damped(790, 178, 0.86, 1.05)

    def center(x):
        rise = (0.15 + 0.85 * smooth(480, 790, x)) * 0.62 ** np.maximum(-n(x), 0)
        height = 0.62 ** np.maximum(n(x), -2.5) * np.where(x < 790, rise, 1)
        return 330 - 20 * smooth(300, 900, x) - 108 * height * wave(x)

    thick = lambda x: (
        (46 + 74 * smooth(440, 820, x)) * 0.86 ** np.maximum(n(x), 0) * (1 - 0.78 * smooth(900, 1390, x))
    )
    return center, thick, 1310, (1235, 1375)


# --- Sand ---


def rgb(value):
    return np.array([int(value[i : i + 2], 16) / 255 for i in (1, 3, 5)])


def tones(stops, value):
    linear = np.array([[c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in rgb(s[1])] for s in stops])
    grid = np.linspace(0, 1, 1025)
    table = np.stack([np.interp(grid, [s[0] for s in stops], linear[:, i]) for i in range(3)], -1)
    return table.astype(np.float32)[(np.clip(value, 0, 1) * 1024).astype(np.int32)]


def convolve_rows(a, kernel):
    size = a.shape[0] - len(kernel) + 1
    return sum(c * a[i : i + size] for i, c in enumerate(kernel))


class Grains:
    """Noise with a grain about one pixel wide after the picture is scaled down by two."""

    def __init__(self, height, width, seed):
        self.shape, self.random = (height, width), np.random.default_rng(seed)
        kernel = np.exp(-np.arange(-3, 4) ** 2 / (2 * 0.95**2)).astype(np.float32)
        self.kernel = kernel / np.sqrt((kernel**2).sum())

    def normal(self):
        h, w = self.shape
        noise = self.random.standard_normal((h + 6, w + 6), dtype=np.float32)
        return convolve_rows(convolve_rows(noise, self.kernel).T, self.kernel).T

    def uniform(self):
        noise = self.normal()
        order = np.sort(noise.ravel()[::97])
        return np.interp(noise, order, np.linspace(0, 1, len(order)))


def soft_distance(center, box, width, height):
    """Signed distance from the center line, blurred so that the light bends without creases."""
    x0, y0, w, h = box
    xs, ys = np.arange(x0 + 2, x0 + w, 4.0), np.arange(y0 + 2, y0 + h, 4.0)
    nearest = np.full((len(ys), len(xs)), 1e9)
    for px in np.arange(x0 - 160, x0 + w + 160, 3.0):
        nearest = np.minimum(nearest, (xs[None] - px) ** 2 + (ys[:, None] - center(px)) ** 2)
    field = np.sqrt(nearest) * np.where(ys[:, None] > center(xs), 1, -1)
    kernel = np.exp(-np.arange(-15, 16) ** 2 / 50.0)
    field = np.pad(field, 15, mode="edge")
    field = convolve_rows(convolve_rows(field, kernel / kernel.sum()).T, kernel / kernel.sum()).T
    return np.asarray(Image.fromarray(field.astype(np.float32)).resize((width, height), Image.BICUBIC))


def sand(shape, box, width, seed=7, layer="all"):
    """Draws `box` (x, y, width, height) of a shape, `width` pixels wide. `layer`: all, ground, or wave."""
    center, thick, _, melt = shape
    scale = width * 2 / box[2]
    w, h = width * 2, round(box[3] * scale / 2) * 2
    x = (box[0] + (np.arange(w) + 0.5) / scale).astype(np.float32)
    y = (box[1] + (np.arange(h) + 0.5) / scale).astype(np.float32)[:, None]
    grains = Grains(h, w, seed)
    c, v = center(x), thick(x)
    upper, lower = c - v / 2, c + v / 2
    steep = lambda edge: np.sqrt(1 + np.gradient(edge, x) ** 2)
    inside = np.minimum((y - upper) / steep(upper), (lower - y) / steep(lower))
    across = (y - c) / (v / 2 + 1e-3)
    distance = soft_distance(center, box, w, h)

    # Crests shake most, so sand leaves the wave there and stays where the line is steep.
    shake = smooth(0, 0.55, v / v.max()) / (1 + 1.4 * np.abs(np.gradient(c, x)))
    spread = 1.2 + 15 * shake
    chance = np.where(
        inside > 0,
        1 - 0.30 * shake * np.exp(-np.maximum(inside, 0) / (spread * 0.45)),
        0.55 * np.exp(np.minimum(inside, 0) / spread),
    ) * smooth(1, 16, v) ** 0.7
    if melt:
        chance = chance * (1 - smooth(*melt, x)) ** 0.8

    strand = lambda p, at, size, phase: np.exp(-(((p - at - 0.10 * np.sin(2 * pi * x / box[2] + phase)) / size) ** 2))
    q = distance / 90
    ground_tone = (
        0.55 + 0.24 * np.exp(-np.abs(distance) / 60) * shake + 0.20 * strand(q, -0.62, 0.16, 0.6)
        + 0.16 * strand(q, -1.25, 0.10, 2.0) + 0.14 * strand(q, 0.75, 0.20, 3.4) + 0.10 * strand(q, 1.5, 0.10, 5.0)
        - 0.22 * smooth(0.9, 2.6, np.abs(q))
    )
    wave_tone = (
        0.34 + 0.30 * strand(across, -0.62, 0.30, 0) * (0.35 + 0.65 * shake) + 0.255 * strand(across, -0.30, 0.07, 1.2)
        + 0.20 * strand(across, 0.18, 0.05, 2.6) * (1 - 0.6 * shake) + 0.16 * strand(across, 0.52, 0.12, 4.0)
        - 0.14 * smooth(0.3, 1, across)
    )
    rough = lambda tone: grains.normal() * (1.15 - 0.55 * np.clip(tone, 0, 1))
    noise = rough(ground_tone)
    ground = np.where(
        (y > c)[..., None], tones(DOWN_TONES, ground_tone + 0.15 * noise), tones(UP_TONES, ground_tone + 0.08 * noise)
    )
    hit = (grains.uniform() < chance)[..., None]
    wave = tones(INK_TONES, wave_tone + 0.13 * rough(wave_tone))

    halve = lambda a: a.reshape(h // 2, 2, w // 2, 2, -1).mean((1, 3))
    alpha = halve(hit * np.float32(1))
    if layer == "wave":
        color = halve(wave * hit) / np.maximum(alpha, 1e-6)
    else:
        color = halve(ground if layer == "ground" else np.where(hit, wave, ground))
    color = np.where(color <= 0.0031308, color * 12.92, 1.055 * np.clip(color, 0, 1) ** (1 / 2.4) - 0.055)
    if layer == "wave":
        color = np.where(alpha > 0, color, rgb(INK))
        color = np.concatenate([color, alpha], -1)
    return Image.fromarray((color * 255 + 0.5).clip(0, 255).astype(np.uint8))


# --- Flat shapes ---


def curve(points, start="M"):
    """A smooth path through the points."""
    p = [points[0], *points, points[-1]]
    path = f"{start}{p[1][0]:.1f},{p[1][1]:.1f}"
    for a, b, c, d in zip(p, p[1:], p[2:], p[3:]):
        path += "C" + " ".join(
            f"{x:.1f},{y:.1f}"
            for x, y in ((b[0] + (c[0] - a[0]) / 6, b[1] + (c[1] - a[1]) / 6), (c[0] - (d[0] - b[0]) / 6, c[1] - (d[1] - b[1]) / 6), c)
        )
    return path


def flat_paths(shape, x0=-20, x1=532, bottom=532, place=lambda x, y: (x, y)):
    """The lower ground and the wave with a round end, moved to the target grid by `place`."""
    center, thick, end, _ = shape
    xs = np.linspace(x0, x1, 25)
    corners = [place(x1, bottom), place(x0, bottom)]
    ground = curve([place(x, center(x)) for x in xs]) + "".join(f"L{x:.1f},{y:.1f}" for x, y in corners) + "Z"
    xs = np.linspace(x0, end, 25)
    slope = (center(xs + 0.5) - center(xs - 0.5))
    length = np.sqrt(1 + slope**2)
    half = thick(xs) / 2
    turn = smooth(end - 110, end - 15, xs)  # cut the end square to the wave
    dx, dy = turn * slope / length**2 * half, -(1 - turn) * half - turn * half / length**2
    top = [place(*p) for p in zip(xs + dx, center(xs) + dy)]
    low = [place(*p) for p in zip(xs - dx, center(xs) - dy)][::-1]
    radius = np.hypot(top[-1][0] - low[0][0], top[-1][1] - low[0][1]) / 2
    wave = curve(top) + f"A{radius:.1f},{radius:.1f} 0 0 1 {low[0][0]:.1f},{low[0][1]:.1f}" + curve(low, "L") + "Z"
    return ground, wave


def logo_svg(shape, edge):
    """`edge` is a faint inner line that holds the yellow side on a white page."""
    ground, wave = flat_paths(shape)
    return (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><clipPath id="tile"><rect width="512" height="512" rx="116"/></clipPath>'
        f'<g clip-path="url(#tile)"><path d="M0,0H512V512H0Z" fill="{UP}"/><path d="{ground}" fill="{DOWN}"/><path d="{wave}" fill="{INK}"/>'
        f'<rect width="512" height="512" rx="116" fill="none" stroke="{INK}" stroke-opacity=".16" stroke-width="{edge * 2}"/></g></svg>\n'
    )


def mark_svg():
    """One color. The wave is the gap that closes between two pieces."""
    _, wave = flat_paths(full())
    return (
        '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><mask id="wave"><path d="M0,0H512V512H0Z" fill="#fff"/>'
        f'<path d="{wave}"/></mask><rect width="512" height="512" rx="116" fill="currentColor" mask="url(#wave)"/></svg>\n'
    )


# --- Files ---


def rasterize(svg, width):
    png = subprocess.run(["rsvg-convert", "-w", str(width)], input=svg.encode(), capture_output=True, check=True).stdout
    return Image.open(io.BytesIO(png)).convert("RGBA")


def rounded(image, radius=116):
    size = image.width
    mask = rasterize(
        f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"><rect width="512" height="512" rx="{radius}"/></svg>', size
    )
    image = image.convert("RGBA")
    image.putalpha(mask.getchannel("A"))
    return image


def save(image, path, **options):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, **options)
    print(f"{path}  {path.stat().st_size // 1024} KB")


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)
    print(path)


@lru_cache
def tagline():
    return json.loads(TAGLINE.read_text())


def wide(box, width, lang=None, top=0):
    image = sand(banner(), box, width, seed=11)
    text = f'<text x="84" y="{top + 116}" font-family="Bricolage Grotesque" font-weight="800" font-size="92" letter-spacing="-3">Jindong</text>'
    if lang:
        copy = tagline()[lang]
        text += f'<text x="86" y="{top + 172}" font-family="Pretendard" font-weight="700" font-size="42" letter-spacing="-.8">{escape(copy["main"])}</text>'
        text += f'<text x="86" y="{top + 212}" font-family="Pretendard" font-weight="600" font-size="24">{escape(copy["sub"])}</text>'
    svg = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{" ".join(map(str, box))}" fill="{INK}">{text}</svg>'
    over = rasterize(svg, width)
    image.paste(over, (0, 0), over)
    return image


BANNER, SOCIAL = (0, 0, 1500, 500), (0, -130, 1500, 750)
HERO, HERO_NARROW = (0, 110, 1500, 340), (690, 110, 640, 340)


def draw_repository():
    icon = (0, 0, 512, 512)
    write(ROOT / "public/jindong-logo.svg", logo_svg(full(), 4))
    write(ROOT / "public/jindong-mark.svg", mark_svg())
    save(rounded(sand(full(), icon, 320)), ROOT / "public/jindong.png", optimize=True)
    save(wide(BANNER, 1800, "en"), ROOT / "public/jindong-banner.jpg", quality=72, optimize=True, progressive=True)
    assets = ROOT / "documentation/app/assets"
    for lang in tagline():
        save(wide(SOCIAL, 1280, lang, top=-40), assets / f"social-{lang}.jpg", quality=78, optimize=True, progressive=True)
    write(assets / "icon.svg", logo_svg(small(), 14))
    save(rasterize(logo_svg(small(), 14), 32), assets / "icon.png", optimize=True)
    save(sand(full(), icon, 180), assets / "apple-icon.png", optimize=True)
    save(sand(banner(), HERO, 1920, seed=11), assets / "hero.webp", quality=50, method=6)
    save(sand(banner(), HERO_NARROW, 860, seed=11), assets / "hero-narrow.webp", quality=50, method=6)
    readme = ROOT / "README.md"
    alt = f'Jindong. {tagline()["en"]["main"]}'
    readme.write_text(re.sub(r'(jindong-banner\.jpg" alt=")[^"]*', lambda m: m.group(1) + escape(alt), readme.read_text()))


def vector(license_text, *paths):
    body = "".join(f'\n    <path\n        android:fillColor="{color}"\n        android:pathData="{path}" />' for color, path in paths)
    return (
        f'{license_text}<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp"\n    android:height="108dp"\n'
        f'    android:viewportWidth="108"\n    android:viewportHeight="108">{body}\n</vector>\n'
    )


def draw_sample(sample):
    # An adaptive icon shows the middle 72 dp of 108 dp, so the art goes on past the 512 grid.
    res = sample / "android-app/src/main/res"
    strings = (res / "values/strings.xml").read_text()
    license_text = strings[: strings.index("<resources")]
    place = lambda x, y: (18 + x * 72 / 512, 18 + y * 72 / 512)
    ground, wave = flat_paths(full(), -132, 644, 644, place)
    write(res / "drawable/ic_launcher_background.xml", vector(license_text, (UP, "M0,0H108V108H0Z"), (DOWN, ground)))
    write(res / "drawable/ic_launcher_foreground.xml", vector(license_text, (INK, wave)))
    write(res / "drawable/ic_launcher_monochrome.xml", vector(license_text, ("#FFFFFF", wave)))
    box = (-128, -128, 768, 768)
    for layer, name in (("ground", "background"), ("wave", "foreground")):
        save(sand(full(), box, 432, layer=layer), res / f"drawable-xxxhdpi/ic_launcher_{name}.webp", quality=80, method=6)
    icon = sand(full(), (0, 0, 512, 512), 1024).quantize(64, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    save(icon, sample / "iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/AppIcon.png", optimize=True)
    draw_launch(sample)


def fading_edge(image, margin):
    """Clear at the outer edge, which lies [margin] beyond the logo on each side."""
    side = 512 + 2 * margin
    at = (np.arange(image.width) + 0.5) / image.width * side - margin
    beyond = np.maximum(np.abs(at - 256) - 256, 0)
    left = np.clip((margin - 10 - np.hypot(beyond[:, None], beyond[None])) / 110, 0, 1)
    image = image.convert("RGBA")
    image.putalpha(Image.fromarray((255 * left * left * (3 - 2 * left)).astype("uint8")))
    return image


def draw_launch(sample):
    """The logo on the launch screens, and the same picture for the start of the app."""
    global UP_TONES, DOWN_TONES, INK_TONES
    day = UP_TONES, DOWN_TONES, INK_TONES
    night = NIGHT_UP_TONES, NIGHT_DOWN_TONES, NIGHT_INK_TONES
    launch = sample / "iosApp/iosApp/Assets.xcassets/LaunchLogo.imageset"
    images = []
    for name, colors, android, shared in (
        ("light", day, "drawable-xxxhdpi", "drawable"),
        ("dark", night, "drawable-night-xxxhdpi", "drawable-dark"),
    ):
        UP_TONES, DOWN_TONES, INK_TONES = colors
        logo = sand(full(), (0, 0, 512, 512), 640)
        # Android 12 and later cut the picture to a circle.
        save(rounded(logo, 256), sample / f"android-app/src/main/res/{android}/launch_logo.webp", quality=82, method=6)
        for scale in (2, 3):
            file = f"logo-{name}@{scale}x.png"
            small = rounded(logo).resize((160 * scale, 160 * scale), Image.LANCZOS)
            save(small.quantize(128, method=Image.Quantize.FASTOCTREE), launch / file, optimize=True)
            entry = {"filename": file, "idiom": "universal", "scale": f"{scale}x"}
            if name == "dark":
                entry["appearances"] = [{"appearance": "luminosity", "value": "dark"}]
            images.append(entry)
        # The picture inside the app goes on beyond the logo, so that no edge shows while it grows.
        wide_logo = fading_edge(sand(full(), (-160, -160, 832, 832), 960), 160)
        save(wide_logo, sample / f"shared/src/commonMain/composeResources/{shared}/logo.webp", quality=78, method=6)
    UP_TONES, DOWN_TONES, INK_TONES = day
    write(launch / "Contents.json", json.dumps({"images": images, "info": {"author": "xcode", "version": 1}}, indent=2) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sample", type=Path, help="draw the app icons into this sample directory instead")
    parser.add_argument("--banner", nargs=2, metavar=("LANG", "FILE"), help="draw only a banner; LANG is a tagline key or 'none'")
    args = parser.parse_args()
    if args.sample:
        draw_sample(args.sample)
    elif args.banner:
        lang, file = args.banner
        save(wide(BANNER, 1800, None if lang == "none" else lang), Path(file), quality=80)
    else:
        draw_repository()
