#!/usr/bin/env python3
"""Renders the legacy launcher PNGs (API 24/25 have no adaptive icons)."""
import math
import os

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
S = 4  # supersample factor on the 108-unit master

VIOLET = (124, 92, 255)
VIOLET_DEEP = (86, 48, 216)
MINT = (43, 232, 196)


def bez(p0, p1, p2, p3, n=24):
    pts = []
    for i in range(n + 1):
        t = i / n
        u = 1 - t
        x = u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0]
        y = u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1]
        pts.append((x, y))
    return pts


def shield_polygon(scale, ox=0.0, oy=0.0):
    pts = [(54, 22), (82.5, 33.2), (82.5, 54.8)]
    pts += bez((82.5, 54.8), (82.5, 72.6), (71.4, 86.2), (54, 91.6))[1:]
    pts += bez((54, 91.6), (36.6, 86.2), (25.5, 72.6), (25.5, 54.8))[1:]
    pts += [(25.5, 33.2)]
    return [((x * scale) + ox, (y * scale) + oy) for x, y in pts]


def master(size=108 * S):
    scale = size / 108.0
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    # vertical gradient plate
    grad = Image.new("RGB", (1, size))
    gd = ImageDraw.Draw(grad)
    for y in range(size):
        t = y / (size - 1)
        gd.point((0, y), tuple(int(a + (b - a) * t) for a, b in zip(VIOLET, VIOLET_DEEP)))
    grad = grad.resize((size, size))

    # radial glow in the upper-left
    glow = Image.radial_gradient("L").resize((size, size))
    glow = Image.eval(glow, lambda v: max(0, 150 - v))
    glow_layer = Image.new("RGB", (size, size), MINT)
    plate = Image.composite(glow_layer, grad, glow.point(lambda v: v // 3))

    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [0, 0, size - 1, size - 1], radius=int(size * 0.235), fill=255)
    img.paste(plate, (0, 0), mask)

    d = ImageDraw.Draw(img)
    d.polygon(shield_polygon(scale), fill=(255, 255, 255, 255))

    # wifi glyph inside the shield, in violet
    ink = (86, 48, 216, 255)
    w = max(2, int(3.6 * scale))
    for r, cy in ((15.0, 57.0), (8.5, 57.0)):
        d.arc([int((54 - r) * scale), int((cy - r * 0.86) * scale),
               int((54 + r) * scale), int((cy + r * 0.86) * scale)],
              204, 336, fill=ink, width=w)
    rr = 3.6 * scale
    cx, cy = 54 * scale, 71.0 * scale
    d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=ink)
    return img


def render(out_dir, px, round_icon):
    m = master()
    img = m.resize((px, px), Image.LANCZOS)
    if round_icon:
        mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, px - 1, px - 1], fill=255)
        mask = mask.filter(ImageFilter.GaussianBlur(px * 0.004))
        img.putalpha(Image.composite(img.getchannel("A"), Image.new("L", (px, px), 0), mask))
    os.makedirs(out_dir, exist_ok=True)
    return img


def main():
    for bucket, px in SIZES.items():
        d = os.path.join(RES, "mipmap-" + bucket)
        render(d, px, False).save(os.path.join(d, "ic_launcher.png"))
        render(d, px, True).save(os.path.join(d, "ic_launcher_round.png"))
        print("wrote", d, px)


if __name__ == "__main__":
    main()
