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
GRASS = os.path.join(DRAW, "bg_grass_v0.png")

SIDE = 450
C = SIDE / 2
STAGE_R = SIDE * 0.474
BASELINE = gen.TIME_Y + 84 * gen.TIME_SIZE / 97     # 시간 숫자 baseline (watchface.xml 과 같은 값)

GLYPH = {
    "0": "glyph_0_v0", "1": "glyph_1_v0", "2": "glyph_2_v0", "3": "glyph_3_v0",
    "4": "glyph_4_v0", "5": "glyph_5_v0", "6": "glyph_6_v0", "7": "glyph_7_v0",
    "8": "glyph_8_v0", "9": "glyph_9_v0", ":": "glyph_colon_v0", ".": "glyph_dot_v0",
    ",": "glyph_comma_v0", "(": "glyph_lparen_v0", ")": "glyph_rparen_v0",
    "%": "glyph_pct_v0", "°": "glyph_deg_v0", "-": "glyph_minus_v0", " ": "glyph_space",
    "월": "glyph_wd_mon_v0", "화": "glyph_wd_tue_v0", "수": "glyph_wd_wed_v0",
    "목": "glyph_wd_thu_v0", "금": "glyph_wd_fri_v0", "토": "glyph_wd_sat_v0",
    "일": "glyph_wd_sun_v0",
    "A": "glyph_a_v0", "M": "glyph_m_v0", "P": "glyph_p_v0",
}

# 꾸미기 두 가지 — watchface.xml 의 ColorConfiguration 과 같은 값
# watchface.xml ColorOption 의 색 순서(0 시십·1 시일·2 분십·3 분일·4 콜론)와
# 화면에 놓이는 순서(시십·시일·콜론·분십·분일)가 다르다 — 아래 SLOTS 로 옮겨 쓴다.
CRAYON = ["#ff9a8b", "#8fc7ff", "#ffe9a3", "#a8e0c0", "#cbb6f5"]
WHITE = ["#fff6e0"] * 5
SLOTS = [0, 1, 4, 2, 3]
AOD_TIME = "#9c8f78"
DATE_COLOR = "#f7eccc"
STATUS_COLOR = "#e8dcc0"

# watchface.xml 의 그림자 파트와 같은 값 — 밝은 잔디 위에서 글자가 묻히지 않도록
# 같은 글자를 진초록으로 네 방향(위·아래·왼·오른)에 한 번씩 깔아 테두리처럼 쓴다.
SHADOW = (0x10, 0x33, 0x12, 0x99)     # 진초록 60% (AARRGGBB #99103312)
# 오전/오후 배지 테두리는 watchface.xml 과 같은 더 진한 진초록(#e6103312 → 90%)
# Pillow 는 8자리 hex 를 RGBA 순서로 읽으므로(우리 XML 은 AARRGGBB) 튜플로 넘긴다.
AMPM_SHADOW_INK = (0x10, 0x33, 0x12, 0xe6)
TIME_SHADOW = 3                        # 시간 숫자(110px) 테두리 두께
INFO_SHADOW = 2                        # 날짜·날씨·걸음수 테두리 두께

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
              left: float | None = None, colors: list[str] | None = None,
              shadow: int = 0, shadow_color=None) -> None:
    """shadow>0 이면 같은 글자를 SHADOW 색으로 네 방향에 shadow px 씩 깔아 테두리로 쓴다."""
    width = sum(glyph(ch).width * size / 97.0 for ch in text)
    x0 = C - width / 2 if left is None else left
    top = baseline - 84 * size / 97.0
    for dx, dy in ((0, 0),) if not shadow else (
            ((-shadow, 0), (shadow, 0), (0, -shadow), (0, shadow))):
        if (dx, dy) == (0, 0):
            continue
        x = x0
        for ch in text:
            if ch != " ":
                g = tinted(ch, size, shadow_color or SHADOW)
                img.alpha_composite(g, (round(x + dx), round(top + dy)))
            x += glyph(ch).width * size / 97.0
    x = x0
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

    # 바깥 베젤 링·60칸 눈금은 걷어냈다 — 가운데로 번지는 OLED 다크 다이얼만 남는다.


def draw_grass(img: Image.Image) -> None:
    """꾸미기에서 잔디 배경을 켰을 때 — watchface.xml 의 grass_bg_layer 와 같은 자리(다이얼 위)."""
    bg = Image.open(GRASS).convert("RGBA")
    if bg.size != (SIDE, SIDE):
        bg = bg.resize((SIDE, SIDE), Image.NEAREST)
    img.alpha_composite(bg)


def draw_stage(img: Image.Image, seconds_in_hour: float, frame: int = 0) -> None:
    for name, cx, cy, scale_x, angle in gen.stage_positions(seconds_in_hour):
        sp = Image.open(os.path.join(DRAW, f"spr_{name}_{frame}.png")).convert("RGBA")
        if sp.size != (gen.SPRITE, gen.SPRITE):
            sp = sp.resize((gen.SPRITE, gen.SPRITE), Image.NEAREST)
        if scale_x < 0:
            sp = sp.transpose(Image.FLIP_LEFT_RIGHT)
        if abs(angle) > 0.05:
            sp = sp.rotate(-angle, resample=Image.BICUBIC, expand=False)
        img.alpha_composite(sp, (round(cx - gen.HALF), round(cy - gen.HALF)))


def hour_digits(hour: int, hour24: bool) -> tuple[int | None, int]:
    """(시 십의 자리, 시 일의 자리) — 12시간제(기본)는 1~12 에 앞자리 0 없음."""
    if hour24:
        return hour // 10, hour % 10
    h12 = hour % 12 or 12
    return (1 if h12 >= 10 else None), h12 % 10


def time_width(hour: int, minute: int, hour24: bool = False) -> float:
    tens, units = hour_digits(hour, hour24)
    w0 = 0.0 if tens is None else gen.DIGIT_PX[tens]
    return (w0 + gen.DIGIT_PX[units] + gen.COLON_PX
            + gen.DIGIT_PX[minute // 10] + gen.DIGIT_PX[minute % 10])


def digit_centers(hour: int, minute: int, hour24: bool = False) -> list[float]:
    """wff_gen.time_digits_block 과 같은 식으로 자리별 중심 x 를 계산."""
    tens, units = hour_digits(hour, hour24)
    w = [0.0 if tens is None else gen.DIGIT_PX[tens], gen.DIGIT_PX[units],
         gen.DIGIT_PX[minute // 10], gen.DIGIT_PX[minute % 10]]
    total = sum(w) + gen.COLON_PX
    left = C - total / 2
    centers = [left + w[0] / 2,
               left + w[0] + w[1] / 2,
               left + w[0] + w[1] + gen.COLON_PX / 2,
               left + w[0] + w[1] + gen.COLON_PX + w[2] / 2,
               left + w[0] + w[1] + gen.COLON_PX + w[2] + w[3] / 2]
    return centers


def draw_time(img: Image.Image, hour: int, minute: int, colors: list[str],
              seconds: float, wobble: bool = True, hour24: bool = False) -> None:
    tens, units = hour_digits(hour, hour24)
    if not wobble:
        shown = f"{hour:02d}:{minute:02d}" if hour24 else f"{hour % 12 or 12}:{minute:02d}"
        draw_text(img, shown, gen.TIME_SIZE, BASELINE, colors[0])
        return
    chars = ["" if tens is None else str(tens), str(units), ":",
             str(minute // 10), str(minute % 10)]
    box_top = BASELINE - 84 * gen.TIME_SIZE / 97.0
    for k, (ch, cx) in enumerate(zip(chars, digit_centers(hour, minute, hour24))):
        if not ch:
            continue
        ax, ay, aa, fx, fy, ph = gen.WOBBLE[k]
        t = seconds % 60
        dx = ax * math.sin(math.radians(fx * t + ph))
        dy = ay * math.sin(math.radians(fy * t + ph + 33))
        ang = aa * math.sin(math.radians((fx + 18) * t + ph + 11))
        # 테두리 먼저 — watchface.xml 의 shadow*_digit_* 파트와 같은 네 방향 3px
        ring = [(-TIME_SHADOW, 0), (TIME_SHADOW, 0), (0, -TIME_SHADOW), (0, TIME_SHADOW)]
        for color, ox, oy in [(SHADOW, ox, oy) for ox, oy in ring] + [(colors[SLOTS[k]], 0, 0)]:
            g = tinted(ch, gen.TIME_SIZE, color)
            if abs(ang) > 0.01:
                rot = g.rotate(-ang, resample=Image.BICUBIC, expand=True)
                img.alpha_composite(
                    rot, (round(cx + dx + ox - rot.width / 2),
                          round(box_top + g.height / 2 + dy + oy - rot.height / 2)))
            else:
                img.alpha_composite(g, (round(cx + dx + ox - g.width / 2),
                                        round(box_top + dy + oy)))

    if hour24:
        return
    # 오전/오후 배지 — watchface.xml 의 ampm 파트와 같은 자리(시간 오른쪽 위, size 33)이고
    # 마지막 자리(분 일)와 같은 WOBBLE[4] 식을 타서 함께 위아래로 움직인다.
    bax, bay, _, bfx, bfy, bph = gen.WOBBLE[4]
    bt = seconds % 60
    bdx = bax * math.sin(math.radians(bfx * bt + bph))
    bdy = bay * math.sin(math.radians(bfy * bt + bph + 33))
    left = C + time_width(hour, minute, hour24) / 2 + gen.AMPM_GAP + bdx
    draw_text(img, "AM" if hour < 12 else "PM", gen.AMPM_SIZE,
              gen.AMPM_Y + 84 * gen.AMPM_SIZE / 97 + bdy, gen.AMPM_COLOR,
              left=left, shadow=gen.AMPM_SHADOW, shadow_color=AMPM_SHADOW_INK)


def draw_icon(img: Image.Image, resource: str, x: int, y: int, w: int, h: int,
              color=None) -> None:
    ic = Image.open(os.path.join(DRAW, f"{resource}.png")).convert("RGBA")
    if ic.size != (w, h):
        ic = ic.resize((w, h), Image.NEAREST)
    if color is not None:                    # 그림자 — 아이콘 모양 그대로 진초록 실루엣
        solid = Image.new("RGBA", ic.size, color)
        solid.putalpha(ic.getchannel("A"))
        ic = solid
    img.alpha_composite(ic, (x, y))


def status_items(status: str) -> list[tuple[str, str, float, float]]:
    """'8°  85%' 같은 미리보기 문자열을 (종류, 글자, size, baseline)로 나눈다."""
    out = []
    for part in status.split("  "):
        if part.endswith("°"):
            out.append(("temp", part, gen.INFO_SIZE, gen.INFO_BASELINE))
        else:
            out.append(("batt", part, gen.INFO_SIZE, gen.INFO_BASELINE))
    return out


def draw_info_row(img: Image.Image, status: str, steps: str) -> None:
    """watchface.xml 의 info_row 와 같은 자리 — 아이콘 + 숫자, 줄마다 가운데 정렬."""
    st, sp = gen.status_layout(), gen.steps_layout()
    sun_w, sun_h = gen.ICON_SUN
    bat_w, bat_h = gen.ICON_BATTERY
    paw_w, paw_h = gen.ICON_PAW
    parts = status.split("  ") if status else []
    d = INFO_SHADOW
    ring = [(-d, 0), (d, 0), (0, -d), (0, d)]

    def icon(resource, x, y, w, h):
        for dx, dy in ring:
            draw_icon(img, resource, x + dx, y + dy, w, h, SHADOW)
        draw_icon(img, resource, x, y, w, h)

    if len(parts) >= 2:
        temp, batt = parts[0], parts[1]
        icon("icon_sun_v0", st["sun"][0], st["sun"][1], sun_w, sun_h)
        draw_text(img, temp, gen.INFO_SIZE, gen.INFO_BASELINE, STATUS_COLOR,
                  left=st["temp"][0], shadow=d)
        icon("icon_battery_v0", st["battery"][0], st["battery"][1], bat_w, bat_h)
        draw_text(img, batt, gen.INFO_SIZE, gen.INFO_BASELINE, STATUS_COLOR,
                  left=st["batt_text"][0], shadow=d)
    elif parts:
        icon("icon_battery_v0", st["only_x"], st["only_battery_y"], bat_w, bat_h)
        draw_text(img, parts[0], gen.INFO_SIZE, gen.INFO_BASELINE, STATUS_COLOR,
                  left=st["only_x"] + bat_w + gen.ICON_GAP, shadow=d)

    icon("icon_paw_v0", sp["paw"][0], sp["paw"][1], paw_w, paw_h)
    draw_text(img, steps, gen.INFO_SIZE, gen.STEPS_BASELINE, STATUS_COLOR,
              left=sp["text"][0], shadow=d)


def draw_text_layer(img: Image.Image, month: int, day: int, weekday: str,
                    status: str, steps: str) -> None:
    draw_text(img, f"{month}.{day} ({weekday})", gen.DATE_SIZE, gen.DATE_BASELINE, DATE_COLOR,
              shadow=INFO_SHADOW)
    draw_info_row(img, status, steps)


def render(path: str, *, hour: int = 12, minute: int = 35, seconds: float = 30.0,
           month: int = 12, day: int = 10, weekday: str = "목",
           status: str = "8°  85%", steps: str = "4,520",
           colors: list[str] | None = None, ambient: bool = False,
           grass: bool = False, hour24: bool = False) -> Image.Image:
    img = draw_face(hour=hour, minute=minute, seconds=seconds, month=month, day=day,
                    weekday=weekday, status=status, steps=steps, colors=colors,
                    ambient=ambient, grass=grass, hour24=hour24)
    out = img.convert("RGB")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out.save(path)
    return out


def draw_face(*, hour: int = 12, minute: int = 35, seconds: float = 30.0,
              month: int = 12, day: int = 10, weekday: str = "목",
              status: str = "8°  85%", steps: str = "4,520",
              colors: list[str] | None = None, ambient: bool = False,
              grass: bool = False, hour24: bool = False) -> Image.Image:
    """한 장면을 그린다 — 파일로 저장하지 않고 이미지만 돌려준다(GIF 용)."""
    img = Image.new("RGBA", (SIDE, SIDE), (4, 6, 11, 255))
    draw_dial(img)
    if ambient:
        shown = f"{hour:02d}:{minute:02d}" if hour24 else f"{hour % 12 or 12}:{minute:02d}"
        draw_text(img, shown, gen.TIME_SIZE, BASELINE, AOD_TIME)
    else:
        if grass:
            draw_grass(img)
        draw_stage(img, hour * 3600 + minute * 60 + seconds)
        draw_text_layer(img, month, day, weekday, status, steps)
        draw_time(img, hour, minute, colors or CRAYON, seconds, hour24=hour24)
    return img


def rest_seconds() -> float:
    """숫자가 진폭 가운데(제자리)에 가장 가까운 순간 — 목록 미리보기용.

    2.2.3 부터 숫자가 위아래로 ±12px 씩 움직여서, 아무 때나 찍은 정지 그림은 숫자가
    치우쳐 보인다. 흔들림 식 그대로 60초를 훑어 가장 고른 순간을 골라 쓴다.
    """
    return min((sum(abs(w[1] * math.sin(math.radians(w[4] * i / 100 + w[5] + 33)))
                    for w in gen.WOBBLE), i / 100) for i in range(6000))[1]


def main() -> None:
    os.makedirs(OUT_DIR, exist_ok=True)
    crayon = render(OUT_RES, colors=CRAYON, seconds=rest_seconds())
    crayon.save(OUT_DOC)
    crayon.save(os.path.join(OUT_DIR, "face-crayon.png"))
    # 2.2.2 기본값 — 12시간제(앞자리 0 생략) + 오른쪽 위 AM/PM. 예: 8:32 PM
    render(os.path.join(OUT_DIR, "face-12h.png"), hour=20, minute=32, seconds=30,
           status="8°  85%", steps="4,520", colors=CRAYON)
    render(os.path.join(OUT_DIR, "face-12h-morning.png"), hour=8, minute=32, seconds=12,
           status="-2°  96%", steps="1,208", day=11, weekday="금", colors=CRAYON)
    render(os.path.join(OUT_DIR, "face-24h.png"), hour=20, minute=32, seconds=30,
           hour24=True, colors=CRAYON)
    render(os.path.join(OUT_DIR, "face-white.png"), colors=WHITE)
    render(os.path.join(OUT_DIR, "face-aod.png"), ambient=True)
    render(os.path.join(OUT_DIR, "face-aod-24h.png"), ambient=True, hour24=True)
    grass = render(os.path.join(OUT_DIR, "face-grass.png"), colors=CRAYON, grass=True)
    grass.save(os.path.join(OUT_DOWNLOADS, "poke-watchface-v2.2-grass.png"))
    render(os.path.join(OUT_DIR, "face-12h-grass.png"), hour=8, minute=32, seconds=30,
           colors=CRAYON, grass=True)
    render(os.path.join(OUT_DIR, "face-morning.png"), hour=8, minute=5, seconds=12,
           status="85%", steps="812", day=3)
    render(os.path.join(OUT_DIR, "face-neg.png"), hour=23, minute=8, seconds=41,
           status="-12°  100%", steps="12,345", day=24)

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
    crayon.save(os.path.join(OUT_DOWNLOADS, "poke-watchface-v2.3-preview.png"))
    # 6:46 — 2.3.0 에서 배를 닫은 6 이 두 번 나오는 시각(12시간제 표기). 1.0배속 8fps GIF 로 한 무리(16초)를 담는다.
    render(os.path.join(OUT_DIR, "face-646.png"), hour=6, minute=46, seconds=rest_seconds(),
           colors=CRAYON).save(os.path.join(OUT_DOWNLOADS, "poke-watchface-v2.3-646.png"))
    frames = []
    for i in range(8 * 10):
        t = 8.0 + i / 10.0          # 46분 8~16초 — 무리 하나가 그대로 머무는 구간
        img = draw_face(hour=6, minute=46, seconds=t, colors=CRAYON)
        frames.append(img.convert("RGB").convert("P", palette=Image.ADAPTIVE, colors=256))
    gif = os.path.join(OUT_DOWNLOADS, "poke-watchface-v2.3-motion.gif")
    frames[0].save(gif, save_all=True, append_images=frames[1:], duration=100, loop=0,
                   optimize=True)
    print("saved:", os.path.relpath(OUT_RES, ROOT))


if __name__ == "__main__":
    main()
