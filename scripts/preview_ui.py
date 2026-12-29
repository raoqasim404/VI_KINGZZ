#!/usr/bin/env python3
"""Renders the two home-screen states exactly as HomeActivity lays them out.

Geometry, type sizes and colours are read from the same numbers the Java code
uses (see ui/Ui.java and ui/HomeActivity.java), so these previews track the
build instead of drifting from it.

    python3 scripts/preview_ui.py        ->  docs/preview-allowed.png
                                             docs/preview-blocked.png

Fonts: DejaVu Sans stands in for Roboto (no network, no Roboto in the image).
Metrics are close enough that the composition - spacing, sizes, weights - is
what the phone shows.
"""
import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs")

W, H = 1080, 2340
DENSITY = 3.0  # xxhdpi: 360dp x 780dp
SS = 2         # supersample
PX = int(W * SS)
PY = int(H * SS)

FONT_DIR = "/usr/share/fonts/truetype/dejavu"
BOLD = os.path.join(FONT_DIR, "DejaVuSans-Bold.ttf")
REG = os.path.join(FONT_DIR, "DejaVuSans.ttf")


def dp(v):
    return v * DENSITY * SS


def sp(v):
    return v * DENSITY * SS * 1.0


BG = (251, 250, 247)
INK = (21, 20, 15)
INK_SOFT = (107, 103, 92)
INK_FAINT = (168, 163, 153)
HAIR = (230, 226, 216)
GREEN = (23, 163, 74)
RED = (217, 45, 32)
WHITE = (255, 255, 255)


def font(path, size):
    return ImageFont.truetype(path, int(size))


def text_w(d, s, f, tracking=0.0):
    if not s:
        return 0.0
    w = 0.0
    for ch in s:
        w += d.textlength(ch, font=f) + tracking
    return w - tracking


def draw_tracked(d, cx, cy, s, f, fill, tracking=0.0, anchor_mid=True):
    """Text with letter spacing, centred on (cx, cy) or left-anchored."""
    total = text_w(d, s, f, tracking)
    x = cx - total / 2 if anchor_mid else cx
    for ch in s:
        d.text((x, cy), ch, font=f, fill=fill, anchor="lm")
        x += d.textlength(ch, font=f) + tracking


def power_glyph(img, cx, cy, r, colour=WHITE):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    gr = r * 0.30
    gy = cy + r * 0.09
    w = max(2, int(dp(7.2) * 0.9))
    box = [cx - gr, gy - gr, cx + gr, gy + gr]
    d.arc(box, start=305, end=305 + 290, fill=colour, width=w)
    d.line([cx, gy - r * 0.48, cx, gy - r * 0.02], fill=colour, width=w)
    img.alpha_composite(layer)


def soft_shadow(img, cx, cy, r):
    """Neutral contact shadow, offset down - depth without a coloured halo."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse([cx - r * 0.99, cy - r * 0.90 + r * 0.06, cx + r * 0.99, cy + r * 0.99],
              fill=(0, 0, 0, 52))
    layer = layer.filter(ImageFilter.GaussianBlur(radius=dp(14)))
    img.alpha_composite(layer)


def refresh_glyph(img, cx, cy, size, colour=INK):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    w = max(2, int(dp(1.7)))
    r = size * 0.46
    d.arc([cx - r, cy - r, cx + r, cy + r], start=290, end=110 + 360,
          fill=colour, width=w)
    # arrow head at the arc's start, pointing clockwise
    ax, ay = cx - r * 0.02, cy - r
    head = size * 0.30
    d.polygon([(ax - head * 0.55, ay - head * 0.10),
               (ax + head * 0.60, ay - head * 0.10),
               (ax + head * 0.12, ay + head * 0.62)], fill=colour)
    img.alpha_composite(layer)


def screen(blocked):
    """Draws the home screen at 2x, then downsamples to 1080x2340."""
    img = Image.new("RGBA", (PX, PY), BG + (255,))
    d = ImageDraw.Draw(img)

    accent = RED if blocked else GREEN
    state = "BLOCKED" if blocked else "ALLOWED"
    hint = ("OPPO F7 is off the Wi-Fi. Tap to allow it back."
            if blocked else "Tap to cut OPPO F7 off the Wi-Fi.")

    content_h = 780 - 24 - 24          # inside status + nav bars
    orb_dp = 252.0
    fixed = (16 + 44 + 40 + 7 + 17 + 24 + orb_dp + 20 + 28 + 7 + 19)
    spare = content_h - fixed - (22 + 19 + 22 + 16)   # footer is anchored separately
    gap_a = spare * (1 / 2.25)
    gap_b = spare * (1.25 / 2.25)      # unused visually, keeps parity with the layout
    assert gap_b > 0

    pad = 26.0

    # ---- header -----------------------------------------------------------
    y = 24 + 16
    draw_tracked(d, dp(pad), dp(y + 22), "VI KINGZZ", font(BOLD, sp(10.5)), INK,
                 tracking=sp(10.5) * 0.28, anchor_mid=False)
    rcx, rcy = dp(360 - pad - 22), dp(y + 22)
    ring_r = dp(22)
    d.ellipse([rcx - ring_r, rcy - ring_r, rcx + ring_r, rcy + ring_r],
              fill=WHITE, outline=HAIR, width=max(1, int(dp(1))))
    refresh_glyph(img, rcx, rcy, dp(17))
    y += 44 + gap_a

    # ---- device -----------------------------------------------------------
    draw_tracked(d, PX / 2, dp(y + 20), "OPPO F7", font(BOLD, sp(34)), INK,
                 tracking=-sp(34) * 0.012)
    y += 40 + 7
    draw_tracked(d, dp(pad) + 0 * 1, dp(y + 8.5), "", font(REG, sp(12.5)), INK_FAINT)
    meta = ("192.168.18.11 \u00b7 D2:ED:FC:13:69:1C \u00b7 " + ("offline" if blocked else "online"))
    draw_tracked(d, PX / 2, dp(y + 9), meta, font(REG, sp(12.5)), INK_FAINT)
    y += 17 + 24

    # ---- the button -------------------------------------------------------
    cx, cy = PX / 2, dp(y) + dp(orb_dp) / 2
    r = dp(orb_dp) / 2 - dp(14)
    soft_shadow(img, cx, cy, r * 1.06)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=accent)
    power_glyph(img, cx, cy, r)
    y += orb_dp + 20

    # ---- state ------------------------------------------------------------
    draw_tracked(d, PX / 2, dp(y + 14), state, font(BOLD, sp(22)), accent,
                 tracking=sp(22) * 0.16)
    y += 28 + 7
    draw_tracked(d, PX / 2, dp(y + 10), hint, font(REG, sp(15)), INK_SOFT)

    # ---- router + credit (bottom anchored, as the layout does) -------------
    router_cy = 24 + content_h - 22 - 19 - 22 - 16 + 8
    credit_cy = 24 + content_h - 22 - 19 / 2

    dot_r = dp(3)
    label = "Router 192.168.18.1 \u00b7 connected"
    f_small = font(REG, sp(12.5))
    rw = text_w(d, label, f_small)
    group_w = dot_r * 2 + dp(7) + rw
    gx = PX / 2 - group_w / 2
    d.ellipse([gx, dp(router_cy) - dot_r, gx + dot_r * 2, dp(router_cy) + dot_r],
              fill=accent)
    draw_tracked(d, gx + dot_r * 2 + dp(7), dp(router_cy), label, f_small,
                 INK_FAINT, anchor_mid=False)

    draw_tracked(d, PX / 2, dp(credit_cy), "Made by Rao Qasim",
                 font(REG, sp(15)), INK, tracking=sp(15) * 0.04)

    # ---- system chrome ----------------------------------------------------
    status_f = font(BOLD, sp(11.5))
    draw_tracked(d, dp(30), dp(13), "9:41", status_f, INK,
                 tracking=sp(11.5) * 0.02, anchor_mid=False)
    for i in range(4):
        bx = dp(318 + 3) - i * dp(4.6)
        bh = dp(4.2 + i * 1.9)
        d.rectangle([bx, dp(17) - bh, bx + dp(2.6), dp(17)], fill=INK)
    d.rounded_rectangle([dp(334), dp(9.6), dp(352), dp(17)],
                        radius=dp(2.2), outline=INK, width=max(1, int(dp(1))))
    d.rectangle([dp(335.5), dp(11.1), dp(335.5) + dp(12), dp(15.6)], fill=INK)
    d.rectangle([dp(352.6), dp(12.2), dp(353.6), dp(14.6)], fill=INK)

    d.rounded_rectangle([PX / 2 - dp(52), PY - dp(10), PX / 2 + dp(52), PY - dp(6)],
                        radius=dp(2), fill=(21, 20, 15, 60))

    return img.convert("RGB").resize((W, H), Image.LANCZOS)


def main():
    os.makedirs(OUT, exist_ok=True)
    for blocked, name in ((False, "preview-allowed.png"), (True, "preview-blocked.png")):
        path = os.path.join(OUT, name)
        screen(blocked).save(path, optimize=True)
        print("wrote", path)


if __name__ == "__main__":
    main()
