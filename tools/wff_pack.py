#!/usr/bin/env python3
"""WFF 리소스 팩 — tools/assets-src 의 크레파스 글리프·포켓몬 도트를
`app/src/main/res/drawable-nodpi/` 로 옮긴다.

WFF(Watch Face Format)는 APK `assets/` 를 읽지 못하므로 모든 그림이
`res/drawable-nodpi/` 의 리소스여야 한다. 리소스 이름은
`[a-z0-9_]` 만 쓸 수 있고 숫자로 시작할 수 없다(aapt2 규칙).

글리프는 `<BitmapFont><Character>` 로 쓰이므로 **모두 같은 높이(97px)의 상자**에
같은 베이스라인(84px)으로 앉도록 다시 그린다. 글리프마다 em(84/80/52/46…)이 달라서
그대로 두면 WFF 가 baseline 을 글리프 상자 아래쪽에 맞춰 `°`·`.` 같은 기호가
엉뚱한 높이에 붙는다. 여기서 84em 기준으로 확대·축소해 상자 하나로 통일한다.

사용:
    python3 tools/wff_pack.py            # 생성
    python3 tools/wff_pack.py --check    # 생성 없이 개수·이름만 검사
"""
from __future__ import annotations

import json
import os
import shutil
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "tools", "assets-src")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")

# BitmapFont 상자 — 디자인 em 84, ascent 84, descent 13(콜론·괄호가 가장 아래로 내려간다)
BOX_H = 97
BASELINE = 84
TARGET_EM = 84
SPACE_W = 14  # 띄어쓰기 글리프 폭(px)

# 포켓몬 스프라이트 — 원본 48도트를 **최근접(NEAREST)** 으로 84px 에 맞춘다.
# 2.2 는 82px, 2.2+ 는 74px 상자를 썼고, 2.2.2 는 더 크게 보이도록 84px 로 키웠다(까바 요청).
# WFF 가 그릴 때 다시 줄이지 않도록 PNG 자체를 84px 로 넣어 픽셀 가장자리를 또렷하게 둔다.
SPRITE_PX = 84

# 꾸미기 '잔디 배경' 토글용 450×450 도트 연두 풀밭 — tools/gen_assets.py background 로 굽는다.
BG_SRC = os.path.join(SRC, "bg_grass.png")
BG_NAME = "bg_grass_v0"

# 한글 요일 글리프 파일 이름(월_v0.png) → 리소스 이름(glyph_wd_mon_v0.png)
WEEKDAY = {"월": "mon", "화": "tue", "수": "wed", "목": "thu", "금": "fri", "토": "sat", "일": "sun"}

# 오전·오후 표시용 알파벳(A_v0.png) → 리소스 이름(glyph_a_v0.png) — 리소스는 소문자만 쓴다
LETTER = {"A": "a", "M": "m", "P": "p"}

# 글리프 키(d0_v0, colon_v0 …) → 리소스 이름
SYMBOL = {
    "dot": "dot",
    "colon": "colon",
    "comma": "comma",
    "lparen": "lparen",
    "rparen": "rparen",
    "pct": "pct",
    "deg": "deg",
    "minus": "minus",
}


def resource_name(key: str) -> str:
    """glyphs.json 키를 aapt2 가 받는 리소스 이름으로."""
    if key.startswith("icon_"):
        return key                     # icon_sun_v0 … 아이콘은 이름 그대로
    if key.startswith("d") and key[1].isdigit():
        digit, ver = key[1], key.split("_v")[1]
        return f"glyph_{digit}_v{ver}"
    if key.startswith("foot"):
        return f"glyph_foot_{key.split('_v')[1]}"
    base, ver = key.split("_v")
    if base in WEEKDAY:
        return f"glyph_wd_{WEEKDAY[base]}_v{ver}"
    if base in LETTER:
        return f"glyph_{LETTER[base]}_v{ver}"
    if base in SYMBOL:
        return f"glyph_{SYMBOL[base]}_v{ver}"
    raise SystemExit(f"모르는 글리프 키: {key}")


def load_metrics() -> dict:
    with open(os.path.join(SRC, "glyphs.json"), encoding="utf-8") as fh:
        return json.load(fh)["glyphs"]


def pack_glyphs(metrics: dict, write: bool) -> list[str]:
    out_dir = os.path.join(SRC, "glyphs")
    names = []
    for key, m in metrics.items():
        name = resource_name(key)
        names.append(name)
        if not write:
            continue
        src = Image.open(os.path.join(out_dir, f"{key}.png")).convert("RGBA")
        if key.startswith(("foot", "icon_")):
            # 발자국·픽셀 아이콘은 글자가 아니라 아이콘이라 PartImage 로 쓴다 — 원본 크기 그대로.
            src.save(os.path.join(OUT, f"{name}.png"))
            continue
        scale = TARGET_EM / m["em"]
        w = max(1, round(m["w"] * scale))
        h = max(1, round(m["h"] * scale))
        top = BASELINE - round(m["baseline"] * scale)
        if top < 0 or top + h > BOX_H:
            raise SystemExit(f"{key}: 상자 밖으로 나감 (top={top}, h={h})")
        canvas = Image.new("RGBA", (w, BOX_H), (0, 0, 0, 0))
        canvas.paste(src.resize((w, h), Image.LANCZOS), (0, top))
        canvas.save(os.path.join(OUT, f"{name}.png"))

    # 띄어쓰기 — BitmapFont 에 공백 글리프가 없으면 `12.10 (목)` 이 붙어 버린다.
    names.append("glyph_space")
    if write:
        Image.new("RGBA", (SPACE_W, BOX_H), (0, 0, 0, 0)).save(os.path.join(OUT, "glyph_space.png"))
    return names


def pack_sprites(write: bool) -> list[str]:
    src_dir = os.path.join(SRC, "sprites")
    names = []
    for fn in sorted(os.listdir(src_dir)):
        if not fn.endswith(".png"):
            continue
        species, frame = fn[:-4].rsplit("_", 1)
        name = f"spr_{species}_{frame}"
        names.append(name)
        if write:
            src = Image.open(os.path.join(src_dir, fn)).convert("RGBA")
            if src.size != (SPRITE_PX, SPRITE_PX):
                # 도트를 섞지 않는 최근접 확대 — 가장자리가 흐려지지 않는다
                src = src.resize((SPRITE_PX, SPRITE_PX), Image.NEAREST)
            src.save(os.path.join(OUT, f"{name}.png"))
    return names


def pack_background(write: bool) -> list[str]:
    """배경 그림 — 450×450 그대로 넣는다(WFF 가 늘리거나 줄이지 않는다)."""
    if not os.path.isfile(BG_SRC):
        raise SystemExit("배경 원본이 없다 — python3 tools/gen_assets.py background")
    if write:
        Image.open(BG_SRC).convert("RGBA").save(os.path.join(OUT, f"{BG_NAME}.png"))
    return [BG_NAME]


def main() -> None:
    check = "--check" in sys.argv
    if not check:
        os.makedirs(OUT, exist_ok=True)
        for fn in os.listdir(OUT):
            if fn.startswith(("glyph_", "spr_")):
                os.remove(os.path.join(OUT, fn))
    metrics = load_metrics()
    glyphs = pack_glyphs(metrics, write=not check)
    sprites = pack_sprites(write=not check)
    backgrounds = pack_background(write=not check)
    bad = [n for n in glyphs + sprites + backgrounds
           if not n.replace("_", "").isalnum() or n[0].isdigit()]
    if bad:
        raise SystemExit(f"리소스 이름 규칙 위반: {bad}")
    print(f"glyphs={len(glyphs)} sprites={len(sprites)} backgrounds={len(backgrounds)} "
          f"→ {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main()
