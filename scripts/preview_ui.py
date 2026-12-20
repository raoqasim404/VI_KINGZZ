#!/usr/bin/env python3
"""
Renders a *design preview* of the home screen using the same geometry, palette
and type scale as the Java UI (AuroraView + PowerOrb + cards).

This is not a device screenshot - it exists so the look can be reviewed without
installing the APK. Sizes are derived from the 248dp orb and 20dp page padding
at a 3x density (1080 x 2340 phone).
"""
import math
import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "docs")
W, H = 1080, 2340
S = 3  # 3x density: 1dp -> 3px

BG_TOP = (7, 6, 14)
BG_BOTTOM = (20, 16, 38)
VIOLET = (124, 92, 255)
MINT = (43, 232, 196)
DANGER = (255, 71, 103)
DIM = (155, 150, 184)
FAINT = (106, 101, 133)
TEXT = (244, 242, 255)

BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
REG = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"


def font(path, px):
    return ImageFont.truetype(path, int(px))


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def background():
    img = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(img)
    for y in range(H):
        d.line([(0, y), (W, y)], fill=lerp(BG_TOP, BG_BOTTOM, y / H))

    glow = Image.new("RGB", (W, H), (0, 0, 0))
    gd = ImageDraw.Draw(glow)
    r1 = int(max(W, H) * 0.62)
    gd.ellipse([W * 0.18 - r1, H * 0.20 - r1, W * 0.18 + r1, H * 0.20 + r1], fill=VIOLET)
    r2 = int(max(W, H) * 0.46)
    gd.ellipse([W * 0.86 - r2, H * 0.78 - r2, W * 0.86 + r2, H * 0.78 + r2],
               fill=(int(MINT[0] * 0.5), int(MINT[1] * 0.5), int(MINT[2] * 0.5)))
    glow = glow.filter(ImageFilter.GaussianBlur(W * 0.22))
    return _add(img, glow)


def _add(base, glow):
    px, gx = base.load(), glow.load()
    for y in range(H):
        for x in range(W):
            r, g, b = px[x, y]
            gr, gg, gb = gx[x, y]
            px[x, y] = (min(255, r + gr // 6), min(255, g + gg // 6), min(255, b + gb // 6))
    return base


def rounded_card(img, box, radius, top_alpha=26, bottom_alpha=10, stroke=34):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    overlay = Image.new("RGBA", (int(x1 - x0), int(y1 - y0)))
    od = ImageDraw.Draw(overlay)
    for y in range(overlay.height):
        a = int(top_alpha + (bottom_alpha - top_alpha) * (y / overlay.height))
        od.line([(0, y), (overlay.width, y)], fill=(255, 255, 255, a))
    mask = Image.new("L", overlay.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [0, 0, overlay.width - 1, overlay.height - 1], radius=radius, fill=255)
    layer.paste(overlay, (int(x0), int(y0)), mask)
    d.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, stroke), width=1)
    img.alpha_composite(layer)


def layer(img):
    """RGBA layer + draw fn, composited so translucent fills really are translucent."""
    class _L:
        def __enter__(self):
            self.img = img
            self.l = Image.new("RGBA", img.size, (0, 0, 0, 0))
            self.d = ImageDraw.Draw(self.l)
            return self.d
        def __exit__(self, *a):
            self.img.alpha_composite(self.l)
    return _L()


def orb(img, cx, cy, r, accent):
    halo = Image.new("RGBA", img.size, (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    hd.ellipse([cx - r * 1.12, cy - r * 1.12, cx + r * 1.12, cy + r * 1.12],
               fill=accent + (90,))
    halo = halo.filter(ImageFilter.GaussianBlur(r * 0.28))
    img.alpha_composite(halo)
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # disc gradient: bright top, fading bottom
    disc = Image.new("RGBA", (int(r * 2.4), int(r * 2.4)), (0, 0, 0, 0))
    dd = ImageDraw.Draw(disc)
    steps = 90
    for i in range(steps, 0, -1):
        t = i / steps
        rr = r * t
        a = int(92 * (1 - t) ** 0.9 + 8)
        dd.ellipse([r * 1.2 - rr, r * 1.2 - rr - r * 0.18, r * 1.2 + rr, r * 1.2 + rr - r * 0.18],
                   fill=accent + (a,))
    mask = Image.new("L", disc.size, 0)
    ImageDraw.Draw(mask).ellipse([0, 0, disc.width - 1, disc.height - 1], fill=255)
    layer.paste(disc, (int(cx - r * 1.2), int(cy - r * 1.2)), mask)
    # rings
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=accent + (110,), width=S)
    d.ellipse([cx - r * 0.80, cy - r * 0.80, cx + r * 0.80, cy + r * 0.80],
              outline=(255, 255, 255, 20), width=S)
    # power glyph
    gr = r * 0.30
    box = [cx - gr, cy - gr + r * 0.06, cx + gr, cy + gr + r * 0.06]
    d.arc(box, 132, 132 + 276, fill=(255, 255, 255, 235), width=int(S * 2.4))
    d.line([(cx, cy - r * 0.42), (cx, cy - r * 0.10)], fill=(255, 255, 255, 235), width=int(S * 2.4))
    img.alpha_composite(layer)


def shield_icon(d, x, y, size, color):
    pts = [(x + size * 0.5, y), (x + size, y + size * 0.28), (x + size, y + size * 0.62),
           (x + size * 0.5, y + size), (x, y + size * 0.62), (x, y + size * 0.28)]
    d.polygon(pts, fill=color + (255,))


def gear_button(img, cx, cy, r, kind="sliders"):
    with layer(img) as d:
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(255, 255, 255, 22),
                  outline=(255, 255, 255, 40), width=1)
        if kind == "sliders":
            for dy, knob in ((-r * 0.26, -r * 0.34), (r * 0.26, r * 0.30)):
                d.line([(cx - r * 0.52, cy + dy), (cx + r * 0.52, cy + dy)],
                       fill=TEXT + (235,), width=int(S * 0.75))
                d.ellipse([cx + knob - S * 0.95, cy + dy - S * 0.95,
                           cx + knob + S * 0.95, cy + dy + S * 0.95], fill=TEXT + (235,))
        else:
            d.arc([cx - r * 0.42, cy - r * 0.42, cx + r * 0.42, cy + r * 0.42],
                  40, 300, fill=TEXT + (235,), width=int(S * 0.8))
            d.polygon([(cx + r * 0.34, cy - r * 0.52), (cx + r * 0.66, cy - r * 0.06),
                       (cx + r * 0.18, cy - r * 0.12)], fill=TEXT + (235,))


def wifi_icon(d, cx, cy, size, color):
    for rr, dy in ((size * 0.62, size * 0.10), (size * 0.36, size * 0.10)):
        d.arc([cx - rr, cy - rr * 0.86 + dy, cx + rr, cy + rr * 0.86 + dy],
              204, 336, fill=color + (255,), width=int(S * 0.7))
    d.ellipse([cx - S * 0.9, cy + size * 0.28 - S * 0.9,
               cx + S * 0.9, cy + size * 0.28 + S * 0.9], fill=color + (255,))


def render(state, path):
    accent = DANGER if state == "blocked" else MINT
    img = background().convert("RGBA")
    d = ImageDraw.Draw(img)

    pad = 20 * S
    y = 20 * S + 26 * S  # page padding + status bar allowance

    # header
    shield_icon(d, pad, y, 18 * S, VIOLET)
    d.text((pad + 27 * S, y + 2 * S), "VI KINGZZ", font=font(BOLD, 11 * S), fill=DIM)
    gear_button(img, W - pad - 21 * S, y + 9 * S, 21 * S, "sliders")
    gear_button(img, W - pad - 21 * S - 48 * S, y + 9 * S, 21 * S, "refresh")

    y += 60 * S
    d.text((pad, y), "Wi-Fi Guard", font=font(BOLD, 30 * S), fill=TEXT)
    y += 44 * S
    d.text((pad, y), "Cut one device off your Wi-Fi. Tap on, tap off.",
           font=font(REG, 13 * S), fill=DIM)

    # orb
    y += 40 * S
    r = 118 * S
    orb(img, W // 2, y + r, r, accent)
    y += 2 * r + 24 * S

    label = "BLOCKED" if state == "blocked" else "ALLOWED"
    tw = d.textlength(label, font=font(BOLD, 15 * S))
    d.text(((W - tw) / 2, y), label, font=font(BOLD, 15 * S), fill=accent)
    y += 30 * S
    hint = ("OPPO-F7 is cut off. Tap the orb to let it back on." if state == "blocked"
            else "Tap the orb to cut OPPO-F7 off your Wi-Fi.")
    tw = d.textlength(hint, font=font(REG, 12.5 * S))
    d.text(((W - tw) / 2, y), hint, font=font(REG, 12.5 * S), fill=DIM)

    # device card
    y += 40 * S
    card_h = 74 * S
    rounded_card(img, [pad, y, W - pad, y + card_h], 22 * S)
    with layer(img) as ld:
        ld.ellipse([pad + 15 * S, y + 15 * S, pad + 15 * S + 44 * S, y + 15 * S + 44 * S],
                   fill=(255, 255, 255, 46))
    iw = d.textlength("O", font=font(BOLD, 17 * S))
    d.text((pad + 15 * S + (44 * S - iw) / 2, y + 15 * S + 22 * S), "O",
           font=font(BOLD, 17 * S), fill=TEXT)
    tx = pad + 15 * S + 44 * S + 13 * S
    d.text((tx, y + 18 * S), "OPPO-F7", font=font(BOLD, 16 * S), fill=TEXT)
    d.text((tx, y + 44 * S), "192.168.18.11  ·  D2:ED:FC:13:69:1C",
           font=font(REG, 11.5 * S), fill=FAINT)
    d.ellipse([W - pad - 95 * S, y + 32 * S, W - pad - 88 * S, y + 39 * S], fill=MINT)
    d.text((W - pad - 82 * S, y + 30 * S), "ONLINE", font=font(BOLD, 10 * S), fill=MINT)
    y += card_h + 12 * S

    # router card
    rounded_card(img, [pad, y, W - pad, y + card_h], 22 * S)
    wifi_icon(d, pad + 15 * S + 10 * S, y + 30 * S, 19 * S, MINT)
    tx = pad + 15 * S + 19 * S + 13 * S
    d.text((tx, y + 18 * S), "ROUTER", font=font(BOLD, 9 * S), fill=FAINT)
    d.text((tx, y + 34 * S), "192.168.18.1", font=font(BOLD, 13.5 * S), fill=TEXT)
    pill_t = "CONNECTED"
    pw = d.textlength(pill_t, font=font(BOLD, 9.5 * S)) + 18 * S
    with layer(img) as pd:
        pd.rounded_rectangle([W - pad - 15 * S - pw, y + 24 * S, W - pad - 15 * S, y + 46 * S],
                             radius=11 * S, fill=(255, 255, 255, 20),
                             outline=(255, 255, 255, 38), width=1)
    d.text((W - pad - 15 * S - pw + 9 * S, y + 29 * S), pill_t,
           font=font(BOLD, 9.5 * S), fill=MINT)

    y += card_h + 40 * S
    foot = "Local network only · no cloud · v1.0"
    tw = d.textlength(foot, font=font(BOLD, 10.5 * S))
    d.text(((W - tw) / 2, y), foot, font=font(BOLD, 10.5 * S), fill=FAINT)

    img.convert("RGB").save(path, quality=95)
    print("wrote", path, img.size)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    render("allowed", os.path.join(OUT, "preview-allowed.png"))
    render("blocked", os.path.join(OUT, "preview-blocked.png"))
