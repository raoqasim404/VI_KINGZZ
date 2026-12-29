#!/usr/bin/env python3
"""Renders the legacy launcher PNGs (API 24/25 have no adaptive icons).

The mark matches res/drawable/ic_launcher_fg.xml exactly: a white shield on a
flat green plate, with three green Wi-Fi arcs punched through the shield. Same
geometry, same colours, so the round icon, the legacy icon and the adaptive
icon are visibly one family.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
S = 8  # supersample factor on the 108-unit master

GREEN = (23, 163, 74)
WHITE = (255, 255, 255)

# Shield outline, in the 108x108 viewport of ic_launcher_fg.xml.
SHIELD = [
    (54.0, 24.9), (80.2, 35.2), (80.2, 55.1),
    (79.2, 62.2), (76.3, 68.9), (71.7, 74.4),
    (66.5, 79.3), (60.6, 84.1), (54.0, 88.9),
    (47.4, 84.1), (41.5, 79.3), (36.3, 74.4),
    (31.7, 68.9), (28.8, 62.2), (27.8, 55.1),
    (27.8, 35.2),
]

# (centre, radius) of the three Wi-Fi arcs, as used by the vector.
ARCS = [
    ((54.0, 55.0), 19.2, 202.0, 136.0),
    ((54.0, 55.0), 11.2, 202.0, 136.0),
]


def scaled(pts, k):
    return [(x * k, y * k) for x, y in pts]


def draw_mark(size, plate_radius_ratio=0.235):
    """108-unit master rendered at `size`, plate = rounded square."""
    k = size / 108.0
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    plate = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(plate).rounded_rectangle(
        [0, 0, size - 1, size - 1], radius=int(size * plate_radius_ratio), fill=GREEN)
    img.alpha_composite(plate)

    d = ImageDraw.Draw(img)
    d.polygon(scaled(SHIELD, k), fill=WHITE)

    stroke = max(1, int(round(4.4 * k)))
    for (cx, cy), r, start, extent in ARCS:
        box = [(cx - r) * k, (cy - r) * k, (cx + r) * k, (cy + r) * k]
        d.arc(box, start, start + extent, fill=GREEN, width=stroke)

    dot_r = 4.1 * k
    cx, cy = 54.0 * k, 69.4 * k
    d.ellipse([cx - dot_r, cy - dot_r, cx + dot_r, cy + dot_r], fill=GREEN)
    return img


def circular(img):
    size = img.size[0]
    mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, size - 1, size - 1], fill=255)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out.paste(img, (0, 0), mask)
    return out


def main():
    for density, px in SIZES.items():
        folder = os.path.join(RES, "mipmap-" + density)
        os.makedirs(folder, exist_ok=True)
        square = draw_mark(px * S).resize((px, px), Image.LANCZOS)
        square.save(os.path.join(folder, "ic_launcher.png"), optimize=True)
        circular(square).save(os.path.join(folder, "ic_launcher_round.png"), optimize=True)
        print("wrote", folder, px)


if __name__ == "__main__":
    main()
