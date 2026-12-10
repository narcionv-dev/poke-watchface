"""포켓몬 스프라이트 + 크레파스 글리프를 앱 assets로 생성한다.

  python3 gen_assets.py sprites    # 원본 내려받기 + assets/sprites (24종 × 2프레임)
  python3 gen_assets.py glyphs     # assets/glyphs, glyphs.json (크레파스 손글씨, 매번 조금씩 다름)
  python3 gen_assets.py contact    # downloads/poke-watchface-sprites-v2.png (스프라이트 검수)
  python3 gen_assets.py digits     # preview-out/digits.png (글리프 검수)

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
    {
        "sprites": cmd_sprites,
        "glyphs": cmd_glyphs,
        "weekday": cmd_weekday,
        "signs": cmd_signs,
        "icons": cmd_icons,
        "digits_only": cmd_digits_only,
        "digit3": lambda: cmd_digits_only([3]),
        "contact": cmd_contact,
        "digits": cmd_digits,
    }[cmd]()
