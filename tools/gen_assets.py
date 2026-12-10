"""포켓몬 스프라이트 + 크레파스 글리프를 앱 assets로 생성한다.

  python3 gen_assets.py sprites    # assets/sprites, assets/digits, assets/glyphs.json
  python3 gen_assets.py contact    # preview-out/contact.png (스프라이트 검수)
  python3 gen_assets.py digits     # preview-out/digits.png (글리프 검수)
"""
from __future__ import annotations

import json
import os
import sys

from PIL import Image, ImageDraw

import glyphs
from pixlib import Grid
from species import SPECIES, W, H

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
SPRITE_DIR = os.path.join(ASSETS, "sprites")
GLYPH_DIR = os.path.join(ASSETS, "glyphs")
OUT_DIR = os.path.join(ROOT, "preview-out")

SCALE = 2  # 32 -> 64px

KIND = {}


def kind_of(name: str) -> str:
    if name.startswith("d") and "_v" in name and name[1].isdigit():
        return "digit"
    if name in ("dot_v0", "dot_v1"):
        return "dot"
    if name.startswith("colon"):
        return "colon"
    if name.startswith("comma"):
        return "comma"
    if "paren" in name:
        return "paren"
    if name.startswith("foot"):
        return "foot"
    return "hangul"


def build_sprite(fn, frame):
    g = Grid(W, H)
    fn(g, frame)
    return g


def cmd_sprites():
    os.makedirs(SPRITE_DIR, exist_ok=True)
    os.makedirs(GLYPH_DIR, exist_ok=True)
    for sid, ko, en, gen, fn in SPECIES:
        for frame in (0, 1):
            build_sprite(fn, frame).to_image(SCALE).save(os.path.join(SPRITE_DIR, f"{sid}_{frame}.png"))

    glyph_imgs = glyphs.build_all()
    for name, img in glyph_imgs.items():
        img.save(os.path.join(GLYPH_DIR, f"{name}.png"))
    meta = glyphs.manifest(glyph_imgs, kind_of)
    with open(os.path.join(ASSETS, "glyphs.json"), "w", encoding="utf-8") as fp:
        json.dump({"glyphs": meta}, fp, ensure_ascii=False, indent=1)
    print(f"sprites={len(SPECIES) * 2} glyphs={len(glyph_imgs)}")


def cmd_contact():
    os.makedirs(OUT_DIR, exist_ok=True)
    zoom, cols = 5, 6
    rows = (len(SPECIES) + cols - 1) // cols
    cw, ch = W * zoom * 2 + 18, H * zoom + 26
    sheet = Image.new("RGB", (cols * cw, rows * ch), (26, 30, 42))
    d = ImageDraw.Draw(sheet)
    for i, (sid, ko, en, gen, fn) in enumerate(SPECIES):
        cx, cy = (i % cols) * cw, (i // cols) * ch
        for f in (0, 1):
            img = build_sprite(fn, f).to_image(zoom)
            sheet.paste(img, (cx + 6 + f * (W * zoom + 8), cy + 20), img)
        d.text((cx + 8, cy + 4), f"{en}  (gen {gen})", fill=(235, 235, 245))
    sheet.save(os.path.join(OUT_DIR, "contact.png"))
    print("contact:", sheet.size)


def cmd_digits():
    os.makedirs(OUT_DIR, exist_ok=True)
    items = list(glyphs.build_all().items())
    zoom = 2
    row_w = 1700
    x = y = 0
    rows = []
    for name, img in items:
        if x + img.width * zoom > row_w:
            x = 0
            y += 110
        rows.append((name, img, x, y))
        x += img.width * zoom + 12
    sheet = Image.new("RGB", (row_w, y + 120), (26, 30, 42))
    d = ImageDraw.Draw(sheet)
    for name, img, px, py in rows:
        im = img.resize((img.width * zoom, img.height * zoom), Image.LANCZOS)
        sheet.paste(im, (px, py + 18), im)
        d.text((px, py + 2), name, fill=(230, 230, 240))
    sheet.save(os.path.join(OUT_DIR, "digits.png"))
    print("digits:", sheet.size)


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "sprites"
    {"sprites": cmd_sprites, "contact": cmd_contact, "digits": cmd_digits}[cmd]()
