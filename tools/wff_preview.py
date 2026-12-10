#!/usr/bin/env python3
"""WFF 미리보기 그림 — `res/raw/watchface.xml` 과 같은 좌표·같은 식으로 450×450 PNG 를 그린다.

시계 화면 고르는 목록에 뜨는 그림(res/drawable/preview.png)과 문서·공유용 미리보기를 만든다.
WFF 런타임이 아니라 Pillow 로 그린 근사 그림이지만, 포켓몬 자리와 시간 숫자 색·흔들림은
tools/wff_gen.py 의 같은 계산을 그대로 쓴다(식이 바뀌면 이 그림도 같이 바뀐다).

사용: python3 tools/wff_preview.py
"""
from __future__ import annotations

import math
import os

from PIL import Image, ImageDraw

import wff_gen as gen

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DRAW = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
OUT_RES = os.path.join(ROOT, "app", "src", "main", "res", "drawable", "preview.png")
OUT_DOC = os.path.join(ROOT, "docs", "preview.png")
OUT_DIR = os.path.join(ROOT, "preview-out")
OUT_DOWNLOADS = "/workspace/downloads"

SIDE = 450
C = SIDE / 2
STAGE_R = SIDE * 0.474
BASELINE = 249.3          # 시간 숫자 baseline (watchface.xml 과 같은 값)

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

# 꾸미기 두 가지 — watchface.xml 의 ColorConfiguration 과 같은 값
# watchface.xml ColorOption 의 색 순서(0 시십·1 시일·2 분십·3 분일·4 콜론)와
# 화면에 놓이는 순서(시십·시일·콜론·분십·분일)가 다르다 — 아래 SLOTS 로 옮겨 쓴다.
CRAYON = ["#f28a7a", "#82ccff", "#ffe07d", "#8ff0c4", "#c9a6ff"]
WHITE = ["#fff6e0"] * 5
SLOTS = [0, 1, 4, 2, 3]
AOD_TIME = "#9c8f78"
DATE_COLOR = "#f7eccc"
STATUS_COLOR = "#e8dcc0"

_cache: dict[str, Image.Image] = {}


def glyph(ch: str) -> Image.Image:
    if ch not in _cache:
        _cache[ch] = Image.open(os.path.join(DRAW, f"{GLYPH[ch]}.png")).convert("RGBA")
    return _cache[ch]


def tinted(ch: str, size: float, color: str) -> Image.Image:
    g = glyph(ch)
    g = g.resize((max(1, round(g.width * size / 97.0)), max(1, round(g.height * size / 97.0))),
                 Image.LANCZOS)
    solid = Image.new("RGBA", g.size, color)
    solid.putalpha(g.getchannel("A"))
    return solid


def draw_text(img: Image.Image, text: str, size: float, baseline: float, color,
              left: float | None = None, colors: list[str] | None = None) -> None:
    width = sum(glyph(ch).width * size / 97.0 for ch in text)
    x = C - width / 2 if left is None else left
    top = baseline - 84 * size / 97.0
    for i, ch in enumerate(text):
        if ch == " ":
            x += glyph(" ").width * size / 97.0
            continue
        col = colors[i % len(colors)] if colors else color
        g = tinted(ch, size, col)
        img.alpha_composite(g, (round(x), round(top)))
        x += glyph(ch).width * size / 97.0


def draw_dial(img: Image.Image) -> None:
    glow = Image.new("RGBA", (SIDE, SIDE), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    r = STAGE_R * 1.10
    for i in range(90, 0, -1):
        t = i / 90
        gd.ellipse([C - r * t, C - r * t, C + r * t, C + r * t],
                   fill=(round(18 * (1 - t) + 3 * t), round(28 * (1 - t) + 5 * t),
                         round(49 * (1 - t) + 10 * t), round(255 * (1 - t) ** 1.5)))
    img.alpha_composite(glow)

    dial = ImageDraw.Draw(img)
    ring = STAGE_R + SIDE * 0.006
    dial.ellipse([C - ring, C - ring, C + ring, C + ring], outline=(226, 210, 165, 210), width=2)
    dial.ellipse([C - ring + 6, C - ring + 6, C + ring - 6, C + ring - 6],
                 outline=(170, 185, 200, 150), width=2)
    dial.ellipse([C - (ring - 5.8), C - (ring - 5.8), C + (ring - 5.8), C + (ring - 5.8)],
                 outline=(191, 203, 217, 100), width=1)
    for i in range(60):
        major = i % 5 == 0
        a = math.radians(i * 6 - 90)
        r0 = ring - 0.7
        r1 = r0 - (8.55 if major else 3.8)
        dial.line([C + math.cos(a) * r0, C + math.sin(a) * r0,
                   C + math.cos(a) * r1, C + math.sin(a) * r1],
                  fill=(232, 210, 160, 168) if major else (198, 178, 132, 66),
                  width=2 if major else 1)


def draw_stage(img: Image.Image, seconds_in_hour: float, frame: int = 0) -> None:
    for name, cx, cy, scale_x, angle in gen.stage_positions(seconds_in_hour):
        sp = Image.open(os.path.join(DRAW, f"spr_{name}_{frame}.png")).convert("RGBA")
        sp = sp.resize((gen.SPRITE, gen.SPRITE), Image.NEAREST)
        if scale_x < 0:
            sp = sp.transpose(Image.FLIP_LEFT_RIGHT)
        if abs(angle) > 0.05:
            sp = sp.rotate(-angle, resample=Image.BICUBIC, expand=False)
        img.alpha_composite(sp, (round(cx - gen.HALF), round(cy - gen.HALF)))


def digit_centers(hour: int, minute: int) -> list[float]:
    """wff_gen.time_digits_block 과 같은 식으로 자리별 중심 x 를 계산."""
    def w(d: int) -> float:
        return gen.DIGIT_PX[1] if d == 1 else (gen.DIGIT_PX[2] if d == 2 else 47.5)

    d = [hour // 10, hour % 10, minute // 10, minute % 10]
    total = w(d[0]) + w(d[1]) + gen.COLON_PX + w(d[2]) + w(d[3])
    left = C - total / 2
    centers = [left + w(d[0]) / 2,
               left + w(d[0]) + w(d[1]) / 2,
               left + w(d[0]) + w(d[1]) + gen.COLON_PX / 2,
               left + w(d[0]) + w(d[1]) + gen.COLON_PX + w(d[2]) / 2,
               left + w(d[0]) + w(d[1]) + gen.COLON_PX + w(d[2]) + w(d[3]) / 2]
    return centers


def draw_time(img: Image.Image, hour: int, minute: int, colors: list[str],
              seconds: float, wobble: bool = True) -> None:
    if not wobble:
        draw_text(img, f"{hour:02d}:{minute:02d}", gen.TIME_SIZE, BASELINE, colors[0])
        return
    chars = [str(hour // 10), str(hour % 10), ":", str(minute // 10), str(minute % 10)]
    for k, (ch, cx) in enumerate(zip(chars, digit_centers(hour, minute))):
        ax, ay, aa, fx, fy, ph = gen.WOBBLE[k]
        t = seconds % 60
        dx = ax * math.sin(math.radians(fx * t + ph))
        dy = ay * math.sin(math.radians(fy * t + ph + 33))
        ang = aa * math.sin(math.radians((fx + 18) * t + ph + 11))
        g = tinted(ch, gen.TIME_SIZE, colors[SLOTS[k]])
        box_top = BASELINE - 84 * gen.TIME_SIZE / 97.0
        if abs(ang) > 0.01:
            rot = g.rotate(-ang, resample=Image.BICUBIC, expand=True)
            img.alpha_composite(
                rot, (round(cx + dx - rot.width / 2),
                      round(box_top + g.height / 2 + dy - rot.height / 2)))
        else:
            img.alpha_composite(g, (round(cx + dx - g.width / 2), round(box_top + dy)))


def draw_text_layer(img: Image.Image, month: int, day: int, weekday: str,
                    status: str, steps: str) -> None:
    draw_text(img, f"{month}.{day} ({weekday})", 43, 148.5, DATE_COLOR)
    draw_text(img, status, 26, 291.6, STATUS_COLOR)
    foot = Image.open(os.path.join(DRAW, "glyph_foot_0.png")).convert("RGBA").resize((28, 39), Image.LANCZOS)
    img.alpha_composite(foot, (171, 297))
    x = 205
    for ch in steps:
        g = tinted(ch, 32, STATUS_COLOR)
        img.alpha_composite(g, (round(x), round(332.1 - 84 * 32 / 97.0)))
        x += g.width


def render(path: str, *, hour: int = 12, minute: int = 35, seconds: float = 30.0,
           month: int = 12, day: int = 10, weekday: str = "목",
           status: str = "8°  85%", steps: str = "4,520",
           colors: list[str] | None = None, ambient: bool = False) -> Image.Image:
    img = Image.new("RGBA", (SIDE, SIDE), (4, 6, 11, 255))
    draw_dial(img)
    if ambient:
        draw_text(img, f"{hour:02d}:{minute:02d}", gen.TIME_SIZE, BASELINE, AOD_TIME)
    else:
        draw_stage(img, hour * 3600 + minute * 60 + seconds)
        draw_text_layer(img, month, day, weekday, status, steps)
        draw_time(img, hour, minute, colors or CRAYON, seconds)
    out = img.convert("RGB")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out.save(path)
    return out


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    crayon = render(OUT_RES, colors=CRAYON)
    crayon.save(OUT_DOC)
    crayon.save(os.path.join(OUT_DIR, "face-crayon.png"))
    render(os.path.join(OUT_DIR, "face-white.png"), colors=WHITE)
    render(os.path.join(OUT_DIR, "face-aod.png"), ambient=True)
    render(os.path.join(OUT_DIR, "face-morning.png"), hour=8, minute=5, seconds=12,
           status="85%", steps="812", day=3)

    # 다섯 무리가 16초씩 교대하는 모습 — 12:00 의 8·24·40·56·72초
    sheet = Image.new("RGB", (SIDE * gen.HERD_COUNT, SIDE), (4, 6, 11))
    for i in range(gen.HERD_COUNT):
        t = 8 + gen.HERD_SECONDS * i
        frame = render(os.path.join(OUT_DIR, f"herd-{i}.png"),
                       hour=12, minute=t // 60, seconds=float(t % 60), colors=CRAYON)
        sheet.paste(frame, (SIDE * i, 0))
    sheet.save(os.path.join(OUT_DIR, "herds.png"))

    # 한 무리가 2초 간격으로 움직이는 모습 — 같은 무리 안에서 자리가 바뀐다
    sheet = Image.new("RGB", (SIDE * 4, SIDE * 2), (4, 6, 11))
    for i in range(8):
        t = 2.0 + 2.0 * i
        frame = render(os.path.join(OUT_DIR, f"motion-{i}.png"), hour=12, minute=0,
                       seconds=t, colors=CRAYON)
        sheet.paste(frame, (SIDE * (i % 4), SIDE * (i // 4)))
    sheet.save(os.path.join(OUT_DIR, "motion.png"))

    os.makedirs(OUT_DOWNLOADS, exist_ok=True)
    crayon.save(os.path.join(OUT_DOWNLOADS, "poke-watchface-v2.1-preview.png"))
    print("saved:", os.path.relpath(OUT_RES, ROOT))


if __name__ == "__main__":
    main()
