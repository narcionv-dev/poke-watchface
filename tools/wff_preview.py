#!/usr/bin/env python3
"""WFF 골격 미리보기 그림 — `res/raw/watchface.xml` 과 같은 좌표·크기로 450×450 PNG 를 그린다.

시계 화면 고르는 목록에 뜨는 그림(res/drawable/preview.png)과 문서용 미리보기를 만든다.
(WFF 런타임이 아니라 Pillow 로 그린 근사 그림이다. 글자 크기·자리·색은 watchface.xml 과
맞추고, 포켓몬은 실제 화면에서 도는 자리 중 하나를 잡아 둔다.)

사용: python3 tools/wff_preview.py
"""
from __future__ import annotations

import math
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
OUT_RES = os.path.join(ROOT, "app", "src", "main", "res", "drawable", "preview.png")
OUT_DOC = os.path.join(ROOT, "docs", "preview.png")
OUT_PREVIEW = os.path.join(ROOT, "preview-out", "wff-preview.png")

SIDE = 450
C = SIDE / 2
STAGE_R = SIDE * 0.474

GLYPH = {
    "0": "glyph_0_v0", "1": "glyph_1_v0", "2": "glyph_2_v0", "3": "glyph_3_v0",
    "4": "glyph_4_v0", "5": "glyph_5_v0", "6": "glyph_6_v0", "7": "glyph_7_v0",
    "8": "glyph_8_v0", "9": "glyph_9_v0", ":": "glyph_colon_v0", ".": "glyph_dot_v0",
    ",": "glyph_comma_v0", "(": "glyph_lparen_v0", ")": "glyph_rparen_v0",
    "%": "glyph_pct_v0", "°": "glyph_deg_v0", "-": "glyph_minus_v0", " ": "glyph_space",
    "월": "glyph_wd_mon_v0", "화": "glyph_wd_tue_v0", "수": "glyph_wd_wed_v0",
    "목": "glyph_wd_thu_v0", "금": "glyph_wd_fri_v0", "토": "glyph_wd_sat_v0",
    "일": "glyph_wd_sun_v0",
}


def draw_text(img: Image.Image, text: str, size: float, baseline: float, color: str, center: bool = True) -> None:
    scale = size / 97.0
    parts = []
    for ch in text:
        g = Image.open(os.path.join(DRAW, f"{GLYPH[ch]}.png")).convert("RGBA")
        parts.append(g.resize((max(1, round(g.width * scale)), max(1, round(g.height * scale))), Image.LANCZOS))
    total = sum(p.width for p in parts)
    x = C - total / 2 if center else C - total / 2
    top = round(baseline - 84 * scale)
    tint = Image.new("RGBA", (1, 1), color)
    for p in parts:
        solid = Image.new("RGBA", p.size, tint.getpixel((0, 0)))
        solid.putalpha(p.getchannel("A"))
        img.alpha_composite(solid, (round(x), top))
        x += p.width


def main() -> None:
    img = Image.new("RGBA", (SIDE, SIDE), (4, 6, 11, 255))

    # 1) 가운데로 번지는 딥 네이비
    glow = Image.new("RGBA", (SIDE, SIDE), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    r = STAGE_R * 1.10
    for i in range(90, 0, -1):
        t = i / 90
        col = (
            round(18 * (1 - t) + 3 * t),
            round(28 * (1 - t) + 5 * t),
            round(49 * (1 - t) + 10 * t),
            round(255 * (1 - t) ** 1.5),
        )
        gd.ellipse([C - r * t, C - r * t, C + r * t, C + r * t], fill=col)
    img.alpha_composite(glow)

    dial = ImageDraw.Draw(img)
    # 2) 베젤 링 두 줄
    ring = STAGE_R + SIDE * 0.006
    dial.ellipse([C - ring, C - ring, C + ring, C + ring], outline=(226, 210, 165, 210), width=2)
    dial.ellipse([C - ring + 6, C - ring + 6, C + ring - 6, C + ring - 6], outline=(170, 185, 200, 150), width=2)
    dial.ellipse([C - (ring - 5.8), C - (ring - 5.8), C + (ring - 5.8), C + (ring - 5.8)],
                 outline=(191, 203, 217, 100), width=1)

    # 3) 60눈금
    for i in range(60):
        major = i % 5 == 0
        a = math.radians(i * 6 - 90)
        r0 = ring - 0.7
        r1 = r0 - (8.55 if major else 3.8)
        dial.line([C + math.cos(a) * r0, C + math.sin(a) * r0, C + math.cos(a) * r1, C + math.sin(a) * r1],
                  fill=(232, 210, 160, 168) if major else (198, 178, 132, 66),
                  width=2 if major else 1)

    # 4) 포켓몬 4마리 — 반지름 170/165, 0°·120°·240°·60°
    for name, radius, phase in [
        ("pikachu", 170, 0), ("bulbasaur", 170, 120), ("charmander", 170, 240), ("eevee", 165, 60),
    ]:
        ang = math.radians(phase - 90 + 24)  # 화면에 한 프레임으로 보이는 자리
        sp = Image.open(os.path.join(DRAW, f"spr_{name}_0.png")).convert("RGBA").resize((82, 82), Image.NEAREST)
        img.alpha_composite(sp, (round(C + math.cos(ang) * radius - 41), round(C + math.sin(ang) * radius - 41)))

    # 5) 글자
    draw_text(img, "12.10 (목)", 43, 148.5, "#f7eccc")
    draw_text(img, "10:08", 95, 249.3, "#fff6e0")
    draw_text(img, "8°  85%", 26, 291.6, "#e8dcc0")
    foot = Image.open(os.path.join(DRAW, "glyph_foot_0.png")).convert("RGBA").resize((28, 39), Image.LANCZOS)
    img.alpha_composite(foot, (171, 297))
    steps = "4,520"
    scale = 32 / 97.0
    parts = [Image.open(os.path.join(DRAW, f"{GLYPH[ch]}.png")).convert("RGBA") for ch in steps]
    parts = [p.resize((max(1, round(p.width * scale)), max(1, round(p.height * scale))), Image.LANCZOS) for p in parts]
    x = 205
    tint = Image.new("RGBA", (1, 1), "#e8dcc0").getpixel((0, 0))
    for p in parts:
        solid = Image.new("RGBA", p.size, tint)
        solid.putalpha(p.getchannel("A"))
        img.alpha_composite(solid, (round(x), round(332.1 - 84 * scale)))
        x += p.width

    for path in (OUT_RES, OUT_DOC, OUT_PREVIEW):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        img.convert("RGBA").save(path)
    print("saved:", os.path.relpath(OUT_RES, ROOT))


if __name__ == "__main__":
    main()
