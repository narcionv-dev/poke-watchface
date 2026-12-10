"""크레파스 손글씨 글리프 생성 (숫자 · 한글 요일 · 기호 · 발자국).

초등학교 1~3학년이 크레파스로 종이에 직접 쓴 것처럼:
  - 숫자 0~9 각 4가지 변형 (모양·기울기·비율·획 굵기가 다르다)
  - 요일 한글 월화수목금토일 각 3가지 변형
  - 마침표 · 쉼표 · 괄호 · 발자국 아이콘
  - 한 획 안에서도 굵기가 들쭉날쭉하고 겹획 자국·종이 결이 남는다

모든 글리프는 baseline(아래 여백 PAD_BOTTOM px)을 공유하며,
앱은 glyphs.json의 w/h/baseline으로 크기와 위치를 맞춘다.
"""
from __future__ import annotations

import json
import math
import os
import random

from PIL import Image, ImageDraw, ImageFilter

SS = 3  # 슈퍼샘플링 배율

# 캔버스 규격: (가로, 세로, baseline)
CANVAS = {
    "digit": (62, 92, 84),
    "hangul": (48, 56, 46),
    "dot": (18, 20, 18),
    "comma": (18, 26, 20),
    "paren": (22, 60, 52),
    "colon": (24, 60, 52),
    "foot": (30, 34, 26),
}


def _lerp(a, b, t):
    return a + (b - a) * t


def _resample(points, step=1.0):
    out = []
    for i in range(len(points) - 1):
        x0, y0 = points[i]
        x1, y1 = points[i + 1]
        d = math.hypot(x1 - x0, y1 - y0)
        n = max(1, int(d / step))
        for k in range(n):
            t = k / n
            out.append((_lerp(x0, x1, t), _lerp(y0, y1, t)))
    out.append(points[-1])
    return out


def _wobble(points, rnd, amp=1.1, freq=0.13):
    ph1, ph2, ph3 = rnd.uniform(0, 6.28), rnd.uniform(0, 6.28), rnd.uniform(0, 6.28)
    out = []
    for i, (x, y) in enumerate(points):
        dx = (math.sin(i * freq + ph1) * amp
              + math.sin(i * freq * 2.7 + ph2) * amp * 0.35
              + rnd.uniform(-0.3, 0.3))
        dy = (math.cos(i * freq * 1.3 + ph3) * amp * 0.8
              + math.sin(i * freq * 3.1 + ph1) * amp * 0.25
              + rnd.uniform(-0.3, 0.3))
        out.append((x + dx, y + dy))
    return out


def _arc(cx, cy, rx, ry, a0, a1, n=30):
    return [(cx + math.cos(math.radians(_lerp(a0, a1, i / n))) * rx,
             cy + math.sin(math.radians(_lerp(a0, a1, i / n))) * ry) for i in range(n + 1)]


# --------------------------------------------------------------- 숫자 뼈대
def _digit_skeletons():
    s = {}
    s["0"] = [[(34, 8), (24, 12), (17, 28), (16, 52), (20, 74), (31, 83), (43, 74),
               (47, 48), (44, 22), (36, 9)]]
    s["1"] = [[(26, 22), (33, 10), (34, 40), (34, 72), (33, 83)]]
    s["2"] = [[(17, 24), (22, 12), (33, 8), (43, 13), (44, 26), (38, 38), (24, 56),
               (16, 70), (16, 82), (46, 82)]]
    s["3"] = [[(17, 17), (27, 8), (40, 10), (45, 22), (38, 36), (28, 44)],
              [(28, 44), (40, 48), (47, 62), (44, 76), (31, 84), (18, 77)]]
    s["4"] = [[(38, 8), (36, 30), (20, 52), (14, 60), (47, 58)],
              [(39, 8), (39, 40), (39, 66), (39, 84)]]
    s["5"] = [[(45, 9), (21, 8), (19, 38), (33, 33), (45, 40), (48, 56), (44, 74),
               (30, 84), (17, 79)]]
    s["6"] = [[(42, 9), (27, 14), (18, 34), (16, 58), (22, 78), (34, 84), (46, 74),
               (46, 56), (36, 46), (22, 52), (17, 64)]]
    s["7"] = [[(15, 10), (47, 10), (36, 36), (26, 62), (23, 84)]]
    s["8"] = [[(33, 44), (22, 36), (20, 22), (29, 9), (41, 13), (44, 26), (34, 42),
               (22, 52), (17, 68), (24, 82), (38, 83), (47, 70), (43, 54), (33, 44)]]
    s["9"] = [[(46, 34), (38, 45), (24, 47), (16, 36), (19, 19), (31, 9), (43, 14),
               (47, 28), (44, 50), (38, 70), (28, 83)]]
    return s


# --------------------------------------------------------------- 한글 뼈대
# 48x56 캔버스, baseline 46. 자모를 손으로 그린 자리에 놓는다.
def _hangul_skeletons():
    s = {}
    # 월 : ㅇ + ㅓ + ㄹ
    s["월"] = [_arc(13, 12.5, 7.0, 6.6, 20, 380),
              [(32, 4), (32, 30)], [(32, 16), (25, 16)],
              [(8, 33), (38, 33), (38, 39.5), (8, 39.5), (8, 46), (38, 46)]]
    # 화 : ㅎ + ㅗ + ㅏ
    s["화"] = [[(12, 5), (23, 5)], [(8, 9), (27, 9)], _arc(17, 17, 6.2, 5.6, 0, 360),
              [(16, 26), (16, 31)], [(4, 31), (30, 31)],
              [(39, 4), (39, 40)], [(39, 21), (45, 21)]]
    # 수 : ㅅ + ㅜ
    s["수"] = [[(10, 4), (22, 26), (34, 4)],
              [(6, 36), (42, 36)], [(24, 36), (24, 45)]]
    # 목 : ㅁ + ㄱ + ㅗ
    s["목"] = [[(7, 6), (22, 6), (22, 21), (7, 21), (7, 6)],
              [(31, 5), (42, 5), (42, 19)],
              [(22, 30), (22, 34)], [(6, 34), (42, 34)]]
    # 금 : ㄱ + ㅡ + ㅁ
    s["금"] = [[(11, 4), (36, 4), (36, 14)],
              [(6, 23), (42, 23)],
              [(13, 31), (34, 31), (34, 46), (13, 46), (13, 31)]]
    # 토 : ㅌ + ㅗ
    s["토"] = [[(7, 4), (7, 22)], [(7, 4), (31, 4)], [(7, 13), (27, 13)], [(7, 22), (31, 22)],
              [(20, 30), (20, 35)], [(4, 35), (44, 35)]]
    # 일 : ㅇ + ㅣ + ㄹ
    s["일"] = [_arc(14, 12, 7.0, 6.6, 0, 360),
              [(34, 3), (34, 25)],
              [(7, 31), (39, 31), (39, 38.5), (7, 38.5), (7, 46), (39, 46)]]
    return s


# --------------------------------------------------------------- 손버릇
# 숫자 변형: (기울기, 가로비, 세로비, 굵기, 흔들림, 주기, 겹획확률, 삐침)
DIGIT_STYLE = [
    (-5.0, 1.00, 1.00, 7.6, 1.05, 0.10, 0.0, 0.0),
    (4.0, 0.90, 0.97, 6.5, 1.45, 0.16, 0.55, 1.0),
    (-1.0, 1.07, 1.02, 8.2, 0.80, 0.07, 0.0, 0.0),
    (7.0, 0.96, 1.05, 6.9, 1.20, 0.22, 0.85, 0.7),
]
HANGUL_STYLE = [
    (-3.0, 1.00, 1.00, 3.9, 0.70, 0.09),
    (3.5, 0.93, 1.03, 3.4, 1.05, 0.15),
    (-1.0, 1.06, 0.97, 4.4, 0.85, 0.12),
]


def _crayon_stroke(mask, points, width, rnd):
    """왁스 질감의 굵은 획. 한 획 안에서도 굵기가 들쭉날쭉하다."""
    d = ImageDraw.Draw(mask)
    pts = _resample(points, 0.45)
    n = len(pts)
    ph, ph2 = rnd.uniform(0, 6.28), rnd.uniform(0, 6.28)
    for i, (x, y) in enumerate(pts):
        t = i / max(1, n - 1)
        mod = (1.0
               + 0.20 * math.sin(i * 0.37 + ph)
               + 0.13 * math.sin(i * 0.11 + ph2)
               + 0.08 * rnd.uniform(-1, 1))
        taper = 0.72 + 0.28 * min(1.0, min(t, 1 - t) * 6.0)
        w = max(1.2, width * mod * taper)
        r = w / 2
        d.ellipse([x - r * 1.06, y - r * 0.94, x + r * 1.06, y + r * 0.94], fill=255)


def _grain(mask, rnd, strength=0.30):
    """왁스처럼 종이 결이 남도록 입자를 뺀다 (가로 긁힘 + 얼룩)."""
    w, h = mask.size
    px = mask.load()
    noise = Image.new("L", (w, h), 0)
    npx = noise.load()
    for y in range(h):
        streak = rnd.random()
        for x in range(w):
            if rnd.random() * 0.7 + streak * 0.3 < strength:
                npx[x, y] = 255
    soft = noise.filter(ImageFilter.GaussianBlur(1.0))
    spx = soft.load()
    for y in range(h):
        for x in range(w):
            if spx[x, y] > 105:
                px[x, y] = 0
    return mask


def _wax_color(mask, rnd, tint, base=(255, 246, 224)):
    img = Image.new("RGBA", mask.size, (0, 0, 0, 0))
    blot = Image.new("L", (8, 8), 0)
    bpx = blot.load()
    for y in range(8):
        for x in range(8):
            bpx[x, y] = rnd.randint(0, 255)
    blot = blot.resize(mask.size, Image.BICUBIC)
    lpx, mpx = blot.load(), mask.load()
    w, h = mask.size
    for y in range(h):
        for x in range(w):
            a = mpx[x, y]
            if a < 6:
                continue
            t = lpx[x, y] / 255 * 0.55
            r = int(_lerp(base[0], tint[0], t))
            g = int(_lerp(base[1], tint[1], t))
            b = int(_lerp(base[2], tint[2], t))
            img.putpixel((x, y), (min(255, r + int(a * 0.05)), min(255, g + int(a * 0.04)),
                                  min(255, b + int(a * 0.02)), a))
    return img


def _finish(big, kind, tilt, rnd, tint):
    glow = big.filter(ImageFilter.GaussianBlur(0.55 * SS))
    big = Image.composite(big, glow, big.point(lambda v: 255 if v > 140 else 0))
    w, h, baseline = CANVAS[kind]
    big = big.rotate(tilt, resample=Image.BICUBIC, center=(w * SS / 2, baseline * SS))
    mask = big.resize((w, h), Image.LANCZOS)
    return _wax_color(mask, rnd, tint)


def _draw_polys(key, kind, polys, style, tint):
    rnd = random.Random(abs(hash((key, style))) & 0xFFFFFF)
    tilt, sx, sy = style[0], style[1], style[2]
    thick = style[3]
    amp, freq = style[4], style[5]
    retrace = style[6] if len(style) > 6 else 0.0
    over = style[7] if len(style) > 7 else 0.0

    w, h, baseline = CANVAS[kind]
    cx0 = w / 2
    shear = rnd.uniform(-0.05, 0.05)

    def deform(pts):
        out = []
        for x, y in pts:
            nx = cx0 + (x - cx0) * sx
            ny = baseline - (baseline - y) * sy
            nx += (baseline - ny) * shear
            out.append((nx, ny))
        return out

    big = Image.new("L", (w * SS, h * SS), 0)
    for poly in polys:
        pts = [(x * SS, y * SS) for x, y in deform(poly)]
        pts = _wobble(pts, rnd, amp=amp * SS, freq=freq)
        if over > 0 and len(pts) > 4:
            ex, ey = pts[-1]
            px_, py_ = pts[-3]
            vx, vy = ex - px_, ey - py_
            ln = math.hypot(vx, vy) or 1.0
            pts.append((ex + vx / ln * over * 1.6 * SS, ey + vy / ln * over * 1.6 * SS))
        _crayon_stroke(big, pts, thick * SS, rnd)
        if retrace > 0 and rnd.random() < retrace:
            off = rnd.uniform(0.7, 1.7) * SS
            _crayon_stroke(big, [(x + rnd.uniform(-off, off), y + rnd.uniform(-off, off)) for x, y in pts],
                           thick * SS * rnd.uniform(0.55, 0.8), rnd)
    big = _grain(big, rnd, strength=0.24 + 0.04 * (style[0] % 3))
    return _finish(big, kind, tilt, rnd, tint)


# --------------------------------------------------------------- 글리프들
def _digit(key, variant):
    style = DIGIT_STYLE[variant % len(DIGIT_STYLE)]
    tint = [(255, 226, 160), (255, 238, 200), (255, 250, 235), (255, 232, 176)][variant % 4]
    return _draw_polys(("d", key, variant), "digit", _digit_skeletons()[key], style, tint)


def _hangul(key, variant):
    style = HANGUL_STYLE[variant % len(HANGUL_STYLE)]
    tint = [(255, 232, 180), (255, 244, 214), (255, 222, 150)][variant % 3]
    return _draw_polys(("h", key, variant), "hangul", _hangul_skeletons()[key], style, tint)


def _dot(variant):
    kind = "dot"
    w, h, baseline = CANVAS[kind]
    rnd = random.Random(500 + variant)
    big = Image.new("L", (w * SS, h * SS), 0)
    cx = w / 2 + (-1.2 if variant % 2 == 0 else 1.4)
    pts = _arc(cx * SS, (baseline - 2.5) * SS, 2.6 * SS, 2.4 * SS, 0, 360, 22)
    _crayon_stroke(big, pts, 5.4 * SS, rnd)
    big = _grain(big, rnd, 0.2)
    return _finish(big, kind, -2 if variant % 2 == 0 else 3, rnd, (255, 238, 200))


def _comma(variant):
    kind = "comma"
    w, h, baseline = CANVAS[kind]
    rnd = random.Random(700 + variant)
    big = Image.new("L", (w * SS, h * SS), 0)
    x = w / 2
    pts = [(x, baseline - 6), (x + (-1.5 if variant % 2 else 1.5), baseline + 1),
           (x - 2.5, baseline + 6)]
    _crayon_stroke(big, [(px * SS, py * SS) for px, py in pts], 4.4 * SS, rnd)
    big = _grain(big, rnd, 0.2)
    return _finish(big, kind, 0, rnd, (255, 236, 196))


def _paren(open_side, variant):
    kind = "paren"
    w, h, baseline = CANVAS[kind]
    rnd = random.Random(800 + variant + (0 if open_side else 7))
    big = Image.new("L", (w * SS, h * SS), 0)
    if open_side:
        # "(" — 오른쪽에 중심을 둔 원의 왼쪽 호
        pts = _arc(w * 1.02 * SS, (baseline - 21) * SS, 11 * SS, 24 * SS, 118, 242, 26)
    else:
        # ")" — 왼쪽에 중심을 둔 원의 오른쪽 호
        pts = _arc(w * -0.02 * SS, (baseline - 21) * SS, 11 * SS, 24 * SS, 298, 422, 26)
    _crayon_stroke(big, pts, 6.4 * SS, rnd)
    big = _grain(big, rnd, 0.22)
    return _finish(big, kind, (-3 if variant % 2 == 0 else 2) * (1 if open_side else -1),
                   rnd, (255, 240, 208))


def _colon(variant):
    """콜론(:) — 아이가 찍은 두 점. 위아래 크기도 조금 다르다."""
    kind = "colon"
    w, h, baseline = CANVAS[kind]
    rnd = random.Random(1300 + variant)
    big = Image.new("L", (w * SS, h * SS), 0)
    for i, (cy, rr) in enumerate(((baseline - 34, 2.6), (baseline - 12, 3.0))):
        cx = w / 2 + rnd.uniform(-1.2, 1.2)
        pts = _arc(cx * SS, (cy + rnd.uniform(-0.8, 0.8)) * SS, rr * SS, rr * SS * 0.95, 0, 360, 20)
        _crayon_stroke(big, pts, (5.6 if i == 0 else 6.4) * SS, rnd)
    big = _grain(big, rnd, 0.2)
    return _finish(big, kind, -2 if variant % 2 == 0 else 3, rnd, (255, 240, 206))


def _foot(variant):
    """크레파스로 톡톡 찍은 발자국 (발바닥 + 발가락 네 개)."""
    kind = "foot"
    w, h, baseline = CANVAS[kind]
    rnd = random.Random(1000 + variant)
    big = Image.new("L", (w * SS, h * SS), 0)
    cx = w * 0.5 + (0.7 if variant % 2 else -0.6)
    # 발바닥 (꽉 찬 타원)
    g = Grid = None
    d = ImageDraw.Draw(big)
    d.ellipse([(cx - 5.4) * SS, (baseline - 15) * SS, (cx + 5.4) * SS, (baseline + 1) * SS], fill=255)
    # 발가락
    for tx, ty, tr in ((-6.6, -19.5, 1.9), (-3.0, -21.5, 2.0), (1.2, -21.0, 1.9), (4.9, -18.6, 1.7)):
        tcx = cx + tx + (0.6 if variant % 2 else -0.4)
        d.ellipse([(tcx - tr) * SS, (baseline + ty - tr) * SS,
                   (tcx + tr) * SS, (baseline + ty + tr) * SS], fill=255)
    # 발바닥 안쪽 살짝 파인 자국
    d.ellipse([(cx - 2.2) * SS, (baseline - 10) * SS, (cx + 2.2) * SS, (baseline - 3) * SS], fill=90)
    big = _grain(big, rnd, 0.18)
    return _finish(big, kind, -4 if variant % 2 == 0 else 5, rnd, (255, 234, 186))


GLYPHS = {}  # name -> image


def build_all():
    out = {}
    for d in range(10):
        for v in range(4):
            out[f"d{d}_v{v}"] = _digit(str(d), v)
    for ch in "월화수목금토일":
        for v in range(3):
            out[f"{ch}_v{v}"] = _hangul(ch, v)
    for v in range(2):
        out[f"dot_v{v}"] = _dot(v)
        out[f"colon_v{v}"] = _colon(v)
        out[f"comma_v{v}"] = _comma(v)
        out[f"lparen_v{v}"] = _paren(True, v)
        out[f"rparen_v{v}"] = _paren(False, v)
        out[f"foot_v{v}"] = _foot(v)
    return _crop_all(out)


def _crop_all(items):
    """세로는 baseline 기준 그대로, 가로는 내용에 맞춰 여백만 남긴다."""
    out = {}
    for name, img in items.items():
        bbox = img.getchannel("A").getbbox()
        if bbox:
            x0, _y0, x1, _y1 = bbox
            img = img.crop((max(0, x0 - 3), 0, min(img.width, x1 + 3), img.height))
        out[name] = img
    return out


# 글리프 종류별 '글자 크기'(em) — 이 값을 기준으로 줄마다 같은 크기로 맞춘다.
# em = 같은 글줄에서 눈에 보이는 글자 크기(디자인 폰트 크기).
EM = {"digit": 84, "hangul": 46, "dot": 52, "comma": 52, "paren": 52, "foot": 50, "colon": 52}


def manifest(glyphs, kind_lookup):
    """앱이 글리프 크기·baseline·em을 알 수 있게 하는 메타데이터."""
    entries = {}
    for name, img in glyphs.items():
        kind = kind_lookup(name)
        _w, _h, baseline = CANVAS[kind]
        entries[name] = {"w": img.width, "h": img.height, "baseline": baseline, "em": EM[kind]}
    return entries


if __name__ == "__main__":
    os.makedirs("preview-out", exist_ok=True)
    for name, img in build_all().items():
        img.save(f"preview-out/{name}.png")
    print("ok")
