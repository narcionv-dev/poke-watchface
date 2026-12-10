"""글리프 검수용: 시계와 같은 크기로 날짜·걸음수 줄을 조판해 확대해 본다.

앱(LineLayout)과 같은 규칙(가운데 정렬 · baseline · em 비례 · tracking)을 그대로 옮겼다.
글자를 고칠 때마다 실제 워치 크기에서 또렷한지 바로 확인하는 용도.

    python3 tools/glyph_check.py            # preview-out/glyph-check.png
"""
from __future__ import annotations

import json
import os
import sys

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
OUT = os.path.join(ROOT, "preview-out")
SPACE_EM = 0.34
KO_FONT = "/workspace/.local/share/fonts/NotoSansCJK-Regular.ttc"


def load_metrics():
    with open(os.path.join(ASSETS, "glyphs.json"), encoding="utf-8") as fp:
        return json.load(fp)["glyphs"]


def measure(ids, metrics, em, tracking):
    total = 0.0
    for i, g in enumerate(ids):
        if g == "space":
            total += em * SPACE_EM
        else:
            m = metrics[g]
            total += m["w"] * (em / m["em"])
        if i > 0:
            total += tracking * em
    return total


def place(ids, metrics, em, tracking, center_x, baseline):
    total = measure(ids, metrics, em, tracking)
    x = center_x - total / 2
    out = []
    for i, g in enumerate(ids):
        if g == "space":
            x += em * SPACE_EM + tracking * em
            continue
        m = metrics[g]
        s = em / m["em"]
        w = m["w"] * s
        top = baseline - m["baseline"] * s
        out.append((g, x, top, w, m["h"] * s))
        x += w + tracking * em
    return out


def draw_line(img, ids, metrics, em, tracking, baseline, cx, alpha=255):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    for g, x, y, w, h in place(ids, metrics, em, tracking, cx, baseline):
        glyph = Image.open(os.path.join(ASSETS, "glyphs", f"{g}.png")).convert("RGBA")
        glyph = glyph.resize((max(1, round(w)), max(1, round(h))), Image.LANCZOS)
        if alpha < 255:
            a = glyph.getchannel("A").point(lambda v: v * alpha // 255)
            glyph.putalpha(a)
        layer.alpha_composite(glyph, (round(x), round(y)))
    img.alpha_composite(layer)


def main():
    metrics = load_metrics()
    os.makedirs(OUT, exist_ok=True)

    # 450 화면 기준 실제 값 (Layout.kt)
    date_em, date_baseline = 450 * 0.083, 225 - 450 * 0.170
    steps_em, steps_baseline = 450 * 0.062, 225 + 450 * 0.234
    time_em, time_baseline = 450 * 0.182, 225 + 450 * 0.054

    face = Image.new("RGBA", (450, 450), (5, 7, 12, 255))
    d = ImageDraw.Draw(face)
    d.ellipse([0, 0, 449, 449], fill=(8, 11, 18, 255))

    draw_line(face, ["d1_v3", "d2_v0", "dot_v0", "d1_v0", "d0_v2", "space",
                     "lparen_v1", "목_v1", "rparen_v0"], metrics, date_em, 0.02, date_baseline, 225, 235)
    draw_line(face, ["d1_v0", "d2_v2", "colon_v1", "d3_v1", "d5_v0"], metrics,
              time_em, -0.035, time_baseline, 225)
    draw_line(face, ["foot_v0", "d4_v0", "comma_v0", "d5_v2", "d2_v1", "d0_v3"], metrics,
              steps_em, 0.02, steps_baseline, 225, 240)

    # 요일 7자 × 3변형을 날짜 크기로 — 한 줄에 4자씩 두 줄
    week = Image.new("RGBA", (620, 200), (5, 7, 12, 255))
    x, row_y = 10, 8
    for idx, ch in enumerate("월화수목금토일"):
        if idx == 4:
            x, row_y = 10, 108
        for v in range(3):
            glyph = Image.open(os.path.join(ASSETS, "glyphs", f"{ch}_v{v}.png")).convert("RGBA")
            m = metrics[f"{ch}_v{v}"]
            s = date_em / m["em"]
            g = glyph.resize((max(1, round(m["w"] * s)), max(1, round(m["h"] * s))), Image.LANCZOS)
            week.alpha_composite(g, (x, row_y + 20))
            x += g.width + 7
        x += 14

    zoom = 4
    face4 = face.resize((450 * zoom, 450 * zoom), Image.NEAREST)
    sheet = Image.new("RGBA", (450 * zoom, 450 * 280 // 100), (5, 7, 12, 255))
    strip_date = face.crop((60, 110, 390, 180)).resize((330 * zoom, 70 * zoom), Image.NEAREST)
    strip_steps = face.crop((120, 300, 330, 360)).resize((210 * zoom, 60 * zoom), Image.NEAREST)
    week4 = week.resize((week.width * zoom, week.height * zoom), Image.NEAREST)
    total_h = face.height * zoom + week4.height + 24
    sheet = Image.new("RGBA", (max(face4.width, week4.width), total_h), (5, 7, 12, 255))
    sheet.alpha_composite(face4, (0, 0))
    sheet.alpha_composite(week4, (0, face4.height + 24))

    ImageIO_save(face, os.path.join(OUT, "glyph-face.png"))
    ImageIO_save(strip_date, os.path.join(OUT, "glyph-date-x4.png"))
    ImageIO_save(strip_steps, os.path.join(OUT, "glyph-steps-x4.png"))
    ImageIO_save(week4, os.path.join(OUT, "glyph-weekday-x4.png"))
    print("date line width:", measure(["d1_v3", "d2_v0", "dot_v0", "d1_v0", "d0_v2", "space",
                                       "lparen_v1", "목_v1", "rparen_v0"], metrics, date_em, 0.02))
    print("steps line width:", measure(["foot_v0", "d4_v0", "comma_v0", "d5_v2", "d2_v1", "d0_v3"],
                                       metrics, steps_em, 0.02))
    print("written:", OUT)


def ImageIO_save(img, path):
    from PIL import Image as I
    I.merge("RGBA", img.split()).save(path)


if __name__ == "__main__":
    main()
