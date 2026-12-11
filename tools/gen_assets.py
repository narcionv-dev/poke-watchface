"""포켓몬 스프라이트 + 크레파스 글리프를 앱 assets로 생성한다.

  python3 gen_assets.py sprites    # 원본 내려받기 + assets/sprites (24종 × 2프레임)
  python3 gen_assets.py glyphs     # assets/glyphs, glyphs.json (크레파스 손글씨, 매번 조금씩 다름)
  python3 gen_assets.py contact    # downloads/poke-watchface-sprites-v2.png (스프라이트 검수)
  python3 gen_assets.py digits     # preview-out/digits.png (글리프 검수)
  python3 gen_assets.py background # 잔디 배경(tools/assets-src/bg_grass.png) — 포켓몬 슬립 스타일 연두 풀밭
  python3 gen_assets.py letters    # 오전·오후 표시용 알파벳 A·M·P (12시간제, 2.2.2)

포켓몬 스프라이트는 msikma/pokesprite 의 정통 픽셀 아이콘을 그대로 쓴다(투명 PNG,
굵은 검정 외곽선). 자세한 규칙은 tools/sprites.py 참고.
"""
from __future__ import annotations

import json
import os
import sys

from PIL import Image, ImageDraw, ImageFont

import glyphs
import sprites

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
ASSETS = os.path.join(ROOT, "tools", "assets-src")
SPRITE_DIR = os.path.join(ASSETS, "sprites")
GLYPH_DIR = os.path.join(ASSETS, "glyphs")
OUT_DIR = os.path.join(ROOT, "preview-out")

# 검수 시트 라벨용 한글 폰트 (없으면 영문만)
KO_FONT = "/workspace/.local/share/fonts/NotoSansCJK-Regular.ttc"


def _font(size: int) -> ImageFont.FreeTypeFont:
    if os.path.isfile(KO_FONT):
        return ImageFont.truetype(KO_FONT, size)
    return ImageFont.load_default()


def kind_of(name: str) -> str:
    if name.startswith("icon_"):
        return "icon"
    if name[0] in "AMP" and name[1] == "_":
        return "letter"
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
    if name.startswith("pct"):
        return "pct"
    if name.startswith("deg"):
        return "deg"
    if name.startswith("minus"):
        return "minus"
    return "hangul"


def cmd_sprites():
    sprites.fetch()
    sprites.build(SPRITE_DIR)


def cmd_glyphs():
    """크레파스 글리프 재생성 — 손글씨 변형이 난수라서 결과가 매번 조금씩 달라진다."""
    os.makedirs(GLYPH_DIR, exist_ok=True)
    glyph_imgs = glyphs.build_all()
    for name, img in glyph_imgs.items():
        img.save(os.path.join(GLYPH_DIR, f"{name}.png"))
    meta = glyphs.manifest(glyph_imgs, kind_of)
    with open(os.path.join(ASSETS, "glyphs.json"), "w", encoding="utf-8") as fp:
        json.dump({"glyphs": meta}, fp, ensure_ascii=False, indent=1)
    print(f"glyphs={len(glyph_imgs)}")


def _save_glyphs(fresh, title):
    """만든 글리프를 assets에 저장하고, 기존 메타데이터는 그대로 둔 채 해당 항목만 갈아끼운다."""
    os.makedirs(GLYPH_DIR, exist_ok=True)
    for name, img in fresh.items():
        img.save(os.path.join(GLYPH_DIR, f"{name}.png"))
    path = os.path.join(ASSETS, "glyphs.json")
    with open(path, encoding="utf-8") as fp:
        doc = json.load(fp)
    doc["glyphs"].update(glyphs.manifest(fresh, kind_of))
    with open(path, "w", encoding="utf-8") as fp:
        json.dump(doc, fp, ensure_ascii=False, indent=1)
    print(f"{title}={len(fresh)}")


def cmd_weekday():
    """요일 한글 7자 + 발자국만 다시 만든다.

    숫자·기호·콜론은 그대로 두고, 요일 받침이 뭉개지는 문제만 고칠 때 쓴다.
    """
    fresh = {}
    for ch in "월화수목금토일":
        for v in range(3):
            fresh[f"{ch}_v{v}"] = glyphs._hangul(ch, v)
    for v in range(2):
        fresh[f"foot_v{v}"] = glyphs._foot(v)
    _save_glyphs(glyphs._crop_all(fresh), "weekday glyphs")


def cmd_signs():
    """기호(%, 도, 영하) + 발자국만 다시 만든다 — 잔량·날씨 표시용."""
    _save_glyphs(glyphs.build_signs(), "sign glyphs")


def cmd_icons():
    """하단 정보용 픽셀 아이콘(해·배터리·발도장)만 다시 만든다."""
    _save_glyphs(glyphs.build_icons(), "pixel icons")


def cmd_letters():
    """오전·오후 표시(AM / PM)용 알파벳 A·M·P 만 다시 만든다."""
    _save_glyphs(glyphs.build_letters(), "letter glyphs")


def cmd_digits_only(digits=None):
    """숫자 변형만 다시 만든다 — 손글씨 모양을 다듬을 때.

    손글씨 변형은 난수라서 0~9 를 통째로 다시 굽으면 상관없는 숫자까지 모양이 바뀐다.
    한 숫자만 고칠 때는 `digit3` 처럼 그 숫자만 굽는다.
    """
    fresh = {}
    for d in (range(10) if digits is None else digits):
        for v in range(4):
            fresh[f"d{d}_v{v}"] = glyphs._digit(str(d), v)
    _save_glyphs(glyphs._crop_all(fresh), "digit glyphs")


def cmd_background():
    """450×450 도트 잔디 배경(bg_grass) — 포켓몬 슬립(Pokémon Sleep) 스타일의 밝고 상큼한 풀밭.

    밤하늘·달 없이 화면 전체가 연두→초록 풀밭이다. 위쪽은 연한 연두(#74d15a),
    아래쪽은 싱그러운 초록(#48ad42)으로 부드럽게 잇고, 그 위에 도트 풀포기·작은
    흰/노랑/분홍 꽃·은은한 잔디 결을 얹는다. 한 칸을 3px(150×150)로 찍고 마지막에
    NEAREST 로 3배 확대해 모서리가 또렷한 픽셀 그림이 된다.

    밝은 바탕에서도 흰·파스텔 글자가 읽히도록 톤은 '중명도 파스텔 그린'에 두고,
    시간·날짜·하단 글자 뒤에는 watchface.xml 이 은은한 어두운 그림자를 깐다
    (그림자 몫까지 계산해 배경 자체는 너무 밝히지 않는다).
    """
    import math
    import random

    rnd = random.Random(20261210)
    cell = 3
    n = 450 // cell

    top = (0x7C, 0xD9, 0x62)       # 위 — 연한 연두
    bottom = (0x4C, 0xB8, 0x45)    # 아래 — 싱그러운 초록
    # 4×4 베이어 행렬 — 8비트 단계 사이를 도트로 섞어 띠가 보이지 않게 한다
    bayer = ((0, 8, 2, 10), (12, 4, 14, 6), (3, 11, 1, 9), (15, 7, 13, 5))

    px = [[(0, 0, 0)] * n for _ in range(n)]
    for x in range(n):
        for y in range(n):
            t = (y / (n - 1)) ** 0.92
            d = (bayer[y % 4][x % 4] / 16.0 - 0.5) * 4.0
            px[y][x] = tuple(round(top[i] + (bottom[i] - top[i]) * t + d) for i in range(3))

    # 잔디 결 — 가로로 지나가는 아주 옅은 밝고 어두운 결
    for _ in range(210):
        gy = rnd.randrange(n)
        gx = rnd.randrange(n)
        length = rnd.randrange(4, 15)
        shade = 2 if rnd.random() < 0.5 else -2
        for k in range(length):
            xx = gx + k
            if xx < n:
                r, g, b = px[gy][xx]
                px[gy][xx] = (r + shade, g + shade, b + shade)

    # 도트 풀포기 — 가운데 잎은 곧게, 양옆 잎은 바깥으로 기운 세 갈래 부챗살.
    # (세로획만 세우면 'ㅜ' 처럼 보여서, 잎마다 한 칸씩 옆으로 비켜 가며 자라게 한다.)
    dark = (0x45, 0xA2, 0x3B)
    deep = (0x3D, 0x93, 0x36)
    light = (0x9A, 0xE6, 0x78)
    for _ in range(105):
        fx = rnd.randrange(3, n - 3)
        fy = rnd.randrange(6, n - 1)
        col = deep if rnd.random() < 0.32 else dark
        tip = light if rnd.random() < 0.65 else col
        tall = rnd.randrange(3, 6)
        for k in range(tall):                        # 가운데 잎
            px[fy - k][fx] = tip if k == tall - 1 else col
        for side in (-1, 1):                         # 양옆 잎 — 낮고, 끝으로 갈수록 바깥으로
            h = max(2, tall - rnd.randrange(1, 3))
            for k in range(h):
                dx = side * (1 if k < h - 1 else 2)
                px[fy - k][fx + dx] = tip if k == h - 1 else col
        if rnd.random() < 0.35:                      # 옆에 아주 작은 새순
            px[fy][fx + 3 * (1 if rnd.random() < 0.5 else -1)] = light

    # 작은 꽃 — 흰 꽃잎+노란 꽃술, 분홍 꽃, 노란 꽃. 가운데 글자 자리는 피해 한두 송이만.
    def flower(cx: int, cy: int, petal, heart):
        """꽃잎 여덟 장이 가운데 꽃술을 둘러싼 5×5 데이지 — 15px 라 꽃으로 또렷하게 읽힌다."""
        for dx, dy in ((0, -2), (-1, -1), (1, -1), (-2, 0), (2, 0), (-1, 1), (1, 1), (0, 2)):
            px[cy + dy][cx + dx] = petal
        px[cy][cx] = heart
        if rnd.random() < 0.6:                       # 꽃 아래 작은 잎 한 장
            px[cy + 3][cx] = dark

    white_petal, pink_petal, yellow_petal = (0xF7, 0xFB, 0xEE), (0xF4, 0xA8, 0xC4), (0xFF, 0xE2, 0x79)
    heart_yellow, heart_orange = (0xFF, 0xD2, 0x4E), (0xF5, 0x9A, 0x54)

    placed = []
    for _ in range(30):
        for _try in range(40):
            fx = rnd.randrange(6, n - 6)
            fy = rnd.randrange(6, n - 6)
            r = math.hypot(fx - n / 2, fy - n / 2)
            if r < 30:
                continue                         # 시계 한가운데는 비워 둔다
            if any(math.hypot(fx - a, fy - b) < 12 for a, b in placed):
                continue
            break
        else:
            continue
        placed.append((fx, fy))
        roll = rnd.random()
        if roll < 0.5:
            flower(fx, fy, white_petal, heart_yellow)
        elif roll < 0.78:
            flower(fx, fy, pink_petal, heart_yellow)
        else:
            flower(fx, fy, yellow_petal, heart_orange)

    img = Image.new("RGB", (n, n))
    img.putdata([px[y][x] for y in range(n) for x in range(n)])
    big = img.resize((450, 450), Image.NEAREST)
    big.save(os.path.join(ASSETS, "bg_grass.png"))
    print("background:", big.size, os.path.join(ASSETS, "bg_grass.png"))


def _checker(w: int, h: int, cell: int) -> Image.Image:
    """사용자가 보낸 참고 이미지처럼 회색 체크 판 — 투명 배경 검수용."""
    im = Image.new("RGB", (w, h), (255, 255, 255))
    px = im.load()
    for y in range(h):
        for x in range(w):
            if ((x // cell) + (y // cell)) % 2:
                px[x, y] = (204, 204, 204)
    return im


def cmd_contact():
    """전체 종 × 2프레임을 확대한 검수 시트 — docs/sprites.png와 downloads/ 사본."""
    docs = os.path.join(ROOT, "docs")
    os.makedirs(docs, exist_ok=True)
    out = os.path.abspath(os.path.join(ROOT, "..", "..", "downloads"))
    os.makedirs(out, exist_ok=True)
    zoom, cols = 5, 6
    cell_w, cell_h = sprites.CANVAS * zoom * 2 + 26, sprites.CANVAS * zoom + 30
    rows = (len(sprites.SPECIES) + cols - 1) // cols
    sheet = _checker(cols * cell_w, rows * cell_h, 10)
    d = ImageDraw.Draw(sheet)
    font = _font(19)
    for i, (sid, name, ko, en, gen) in enumerate(sprites.SPECIES):
        cx, cy = (i % cols) * cell_w, (i // cols) * cell_h
        for f in (0, 1):
            img = Image.open(os.path.join(SPRITE_DIR, f"{sid}_{f}.png")).convert("RGBA")
            big = img.resize((img.width * zoom, img.height * zoom), Image.NEAREST)
            sheet.paste(big, (cx + 8 + f * (sprites.CANVAS * zoom + 10), cy + 24), big)
        d.text((cx + 10, cy + 5), f"{ko} {en} · {gen}세대", font=font, fill=(30, 30, 40))
    sheet.save(os.path.join(docs, "sprites.png"))
    sheet.save(os.path.join(out, "poke-watchface-sprites-v3.png"))
    print("sprites sheet:", sheet.size, f"{len(sprites.SPECIES)}종")


def cmd_digits():
    os.makedirs(OUT_DIR, exist_ok=True)
    items = list(glyphs.build_all().items())
    zoom = 2
    row_w = 1700
    row_h = 0
    for _name, img in items:
        row_h = max(row_h, img.height * zoom)
    row_h += 22
    x = y = 0
    rows = []
    for name, img in items:
        if x + img.width * zoom > row_w:
            x = 0
            y += row_h
        rows.append((name, img, x, y))
        x += img.width * zoom + 12
    sheet = Image.new("RGB", (row_w, y + row_h), (26, 30, 42))
    d = ImageDraw.Draw(sheet)
    for name, img, px, py in rows:
        im = img.resize((img.width * zoom, img.height * zoom), Image.LANCZOS)
        sheet.paste(im, (px, py + 18), im)
        d.text((px, py + 2), name, fill=(230, 230, 240))
    sheet.save(os.path.join(OUT_DIR, "digits.png"))
    print("digits:", sheet.size)


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "sprites"
    {
        "sprites": cmd_sprites,
        "glyphs": cmd_glyphs,
        "weekday": cmd_weekday,
        "signs": cmd_signs,
        "icons": cmd_icons,
        "letters": cmd_letters,
        "background": cmd_background,
        "digits_only": cmd_digits_only,
        "digit3": lambda: cmd_digits_only([3]),
        # 2.3.0 — 6 의 배(아래 동그라미)가 중간에 끊겨 보이던 것을 닫은 뒤 다시 굽는다.
        "digit6": lambda: cmd_digits_only([6]),
        "contact": cmd_contact,
        "digits": cmd_digits,
    }[cmd]()
