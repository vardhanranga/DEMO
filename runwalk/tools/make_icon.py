#!/usr/bin/env python3
"""Draws the launcher icon layers (needs Pillow). The PNGs it writes are committed, so
build.sh does not need Pillow; rerun this only to change the icon.

  res/drawable-xxxhdpi/icon_fg.png    adaptive-icon foreground: run/walk ring + runner
  res/drawable-xxxhdpi/icon_mono.png  single-colour version for Android 13+ themed icons

Usage: make_icon.py [preview.png]
"""
import math
import os
import sys

from PIL import Image, ImageDraw

SIZE = 432          # 108 dp at xxxhdpi (4 px per dp)
SS = 4              # supersampling for smooth edges
BG = (16, 20, 24)   # keep in sync with icon_bg in tools/arsc.py
GREEN = (34, 197, 94)
RED = (239, 68, 68)
WHITE = (255, 255, 255)

# Running figure in a 100x100 box, facing right: polylines plus the head.
HEAD = (63, 15, 9.5)
LIMBS = [
    [(56, 31), (44, 58)],                  # torso
    [(56, 33), (69, 44), (79, 36)],        # front arm
    [(54, 34), (41, 45), (31, 39)],        # back arm
    [(44, 58), (61, 69), (56, 89)],        # front leg
    [(44, 58), (36, 77), (19, 79)],        # back leg
]
LIMB_WIDTH = 10.5


def layer(mono):
    s = SIZE * SS
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    c = s / 2

    # Ring: 2/3 green (run) and 1/3 red (walk), starting at 12 o'clock, round ends.
    r = 116 * SS
    w = 24 * SS
    gap = 10
    arcs = [(-90 + gap, 150 - gap, WHITE if mono else GREEN),
            (150 + gap, 270 - gap, WHITE if mono else RED)]
    for start, end, color in arcs:
        d.arc((c - r - w / 2, c - r - w / 2, c + r + w / 2, c + r + w / 2), start, end, fill=color, width=w)
        for ang in (start, end):
            x = c + r * math.cos(math.radians(ang))
            y = c + r * math.sin(math.radians(ang))
            d.ellipse((x - w / 2, y - w / 2, x + w / 2, y + w / 2), fill=color)

    # Runner, scaled into the middle of the ring.
    box = 168 * SS
    ox, oy = c - box / 2 + 4 * SS, c - box / 2 + 2 * SS
    k = box / 100

    def pt(p):
        return ox + p[0] * k, oy + p[1] * k

    lw = LIMB_WIDTH * k
    for limb in LIMBS:
        pts = [pt(p) for p in limb]
        for a, b in zip(pts, pts[1:]):
            d.line([a, b], fill=WHITE, width=int(lw))
        for x, y in pts:
            d.ellipse((x - lw / 2, y - lw / 2, x + lw / 2, y + lw / 2), fill=WHITE)
    hx, hy = pt(HEAD[:2])
    hr = HEAD[2] * k
    d.ellipse((hx - hr, hy - hr, hx + hr, hy + hr), fill=WHITE)

    return img.resize((SIZE, SIZE), Image.LANCZOS)


def preview(fg, path):
    """What a launcher shows: the middle 72 of 108 dp, masked, at a few sizes."""
    full = Image.new("RGBA", (SIZE, SIZE), BG + (255,))
    full.alpha_composite(fg)
    inset = SIZE * 18 // 108
    visible = full.crop((inset, inset, SIZE - inset, SIZE - inset))
    n = visible.size[0]
    sheet = Image.new("RGBA", (n * 2 + 300, n + 40), (235, 235, 240, 255))
    x = 20
    for shape in ("circle", "squircle"):
        mask = Image.new("L", (n * SS, n * SS), 0)
        md = ImageDraw.Draw(mask)
        if shape == "circle":
            md.ellipse((0, 0, n * SS - 1, n * SS - 1), fill=255)
        else:
            md.rounded_rectangle((0, 0, n * SS - 1, n * SS - 1), radius=n * SS * 0.3, fill=255)
        mask = mask.resize((n, n), Image.LANCZOS)
        icon = Image.new("RGBA", (n, n), (0, 0, 0, 0))
        icon.paste(visible, (0, 0), mask)
        if shape == "circle":
            sheet.alpha_composite(icon, (x, 20))
            x += n + 20
        else:
            for size in (144, 96, 48):
                small = icon.resize((size, size), Image.LANCZOS)
                sheet.alpha_composite(small, (x, 20))
                x += size + 16
    sheet.save(path)


def main():
    here = os.path.dirname(os.path.abspath(__file__))
    out = os.path.join(here, "..", "res", "drawable-xxxhdpi")
    os.makedirs(out, exist_ok=True)
    fg = layer(mono=False)
    fg.save(os.path.join(out, "icon_fg.png"), optimize=True)
    layer(mono=True).save(os.path.join(out, "icon_mono.png"), optimize=True)
    if len(sys.argv) > 1:
        preview(fg, sys.argv[1])


if __name__ == "__main__":
    main()
