#!/usr/bin/env python3
"""Generate the original HAAND CHAT launcher icon (white chat bubble on green).
Run: python3 tools/make_icon.py   (needs Pillow)"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
GREEN = (7, 94, 84, 255)       # deep chat green
GREEN2 = (18, 140, 126, 255)   # accent green
WHITE = (255, 255, 255, 255)
GOLD = (232, 184, 75, 255)


def make(size):
    s = size * 4  # supersample
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([0, 0, s - 1, s - 1], radius=s // 5, fill=GREEN)
    d.ellipse([s // 3, -s // 2, s + s // 3, s // 2], fill=GREEN2)
    # chat bubble
    m = int(s * 0.18)
    top, bot = int(s * 0.22), int(s * 0.66)
    d.rounded_rectangle([m, top, s - m, bot], radius=s // 7, fill=WHITE)
    # bubble tail (bottom-left)
    d.polygon([(int(s * 0.30), bot - 2), (int(s * 0.30), int(s * 0.82)),
               (int(s * 0.52), bot - 2)], fill=WHITE)
    # three dots
    cy = (top + bot) // 2
    r = int(s * 0.045)
    for fx in (0.35, 0.50, 0.65):
        cx = int(s * fx)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=GREEN)
    # small gold dot accent (status)
    gr = int(s * 0.05)
    gx, gy = int(s * 0.78), int(s * 0.24)
    d.ellipse([gx - gr, gy - gr, gx + gr, gy + gr], fill=GOLD,
              outline=WHITE, width=max(2, s // 90))
    return img.resize((size, size), Image.LANCZOS)


for name, size in SIZES.items():
    out_dir = os.path.join(ROOT, "res", "mipmap-" + name)
    os.makedirs(out_dir, exist_ok=True)
    make(size).save(os.path.join(out_dir, "ic_launcher.png"))
    print("wrote", name, size)
make(512).save(os.path.join(ROOT, "icon-512.png"))
print("wrote icon-512.png")
