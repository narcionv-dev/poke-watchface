"""1·2세대 포켓몬 스프라이트 (정통 픽셀 도트, 48x48 · 2프레임).

원본은 msikma/pokesprite 의 `pokemon-gen8/regular` 아이콘(68x56, 투명 PNG)을 쓴다.
굵은 1px 검은 외곽선과 3~4단계 도트 음영이 있는, 닌텐도 메뉴 아이콘 그대로의
정통 픽셀 아트다. (https://github.com/msikma/pokesprite)

  * 원본 픽셀을 한 개도 버리거나 섞지 않는다. 크롭 → 정수 위치 배치만 한다.
  * 모든 스프라이트는 48x48 캔버스, 발바닥(지면) 줄 = 46 에 맞춘다.
  * 2프레임은 1px 위로 든 "스텝" 프레임 — 픽셀을 다시 계산하지 않아 뭉개지지 않는다.
"""
from __future__ import annotations

import hashlib
import json
import os
import urllib.request

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SRC_DIR = os.path.join(HERE, "sprite-src")
ASSETS = os.path.join(ROOT, "tools", "assets-src", "sprites")

BASE = "https://raw.githubusercontent.com/msikma/pokesprite/master/pokemon-gen8/regular"

CANVAS = 48
GROUND = 46      # 발바닥이 놓이는 줄 (이 줄의 아래쪽 끝이 지면)
STEP = 1         # 2프레임에서 위로 드는 픽셀

# (앱 id, pokesprite 파일명, 한국어, 영어, 세대)
SPECIES = [
    # 1세대 — 관동
    ("pikachu", "pikachu", "피카츄", "Pikachu", 1),
    ("charmander", "charmander", "파이리", "Charmander", 1),
    ("squirtle", "squirtle", "꼬부기", "Squirtle", 1),
    ("bulbasaur", "bulbasaur", "이상해씨", "Bulbasaur", 1),
    ("eevee", "eevee", "이브이", "Eevee", 1),
    ("jigglypuff", "jigglypuff", "푸린", "Jigglypuff", 1),
    ("psyduck", "psyduck", "고라파덕", "Psyduck", 1),
    ("gengar", "gengar", "팬텀", "Gengar", 1),
    ("snorlax", "snorlax", "잠만보", "Snorlax", 1),
    ("pidgey", "pidgey", "구구", "Pidgey", 1),
    ("charizard", "charizard", "리자몽", "Charizard", 1),
    ("magikarp", "magikarp", "잉어킹", "Magikarp", 1),
    ("mewtwo", "mewtwo", "뮤츠", "Mewtwo", 1),
    # 2세대 — 성도
    ("chikorita", "chikorita", "치코리타", "Chikorita", 2),
    ("cyndaquil", "cyndaquil", "브케인", "Cyndaquil", 2),
    ("totodile", "totodile", "리아코", "Totodile", 2),
    ("togepi", "togepi", "토게피", "Togepi", 2),
    ("marill", "marill", "마릴", "Marill", 2),
    ("mareep", "mareep", "메리프", "Mareep", 2),
    ("furret", "furret", "꼬리선", "Furret", 2),
    ("pichu", "pichu", "피츄", "Pichu", 2),
    ("heracross", "heracross", "헤라크로스", "Heracross", 2),
    ("skarmory", "skarmory", "무장조", "Skarmory", 2),
    ("lugia", "lugia", "루기아", "Lugia", 2),
    # ── 50종 확장 (v1.3) — 1·2세대만. 3세대 이후는 넣지 않는다.
    # 1세대 — 관동
    ("meowth", "meowth", "냐옹", "Meowth", 1),
    ("vulpix", "vulpix", "식스테일", "Vulpix", 1),
    ("arcanine", "arcanine", "윈디", "Arcanine", 1),
    ("slowpoke", "slowpoke", "야돈", "Slowpoke", 1),
    ("lapras", "lapras", "라프라스", "Lapras", 1),
    ("dragonite", "dragonite", "망나뇽", "Dragonite", 1),
    ("ditto", "ditto", "메타몽", "Ditto", 1),
    ("vaporeon", "vaporeon", "샤미드", "Vaporeon", 1),
    ("jolteon", "jolteon", "쥬피썬더", "Jolteon", 1),
    ("flareon", "flareon", "부스터", "Flareon", 1),
    ("blastoise", "blastoise", "거북왕", "Blastoise", 1),
    ("venusaur", "venusaur", "이상해꽃", "Venusaur", 1),
    ("gyarados", "gyarados", "갸라도스", "Gyarados", 1),
    ("mew", "mew", "뮤", "Mew", 1),
    ("gastly", "gastly", "고오스", "Gastly", 1),
    ("koffing", "koffing", "또가스", "Koffing", 1),
    ("farfetchd", "farfetchd", "파오리", "Farfetch'd", 1),
    # 2세대 — 성도
    ("typhlosion", "typhlosion", "블레이범", "Typhlosion", 2),
    ("meganium", "meganium", "메가니움", "Meganium", 2),
    ("feraligatr", "feraligatr", "장크로다일", "Feraligatr", 2),
    ("espeon", "espeon", "에브이", "Espeon", 2),
    ("umbreon", "umbreon", "블래키", "Umbreon", 2),
    ("wooper", "wooper", "우파", "Wooper", 2),
    ("quagsire", "quagsire", "누오", "Quagsire", 2),
    ("ampharos", "ampharos", "전룡", "Ampharos", 2),
    ("scizor", "scizor", "핫삼", "Scizor", 2),
    ("corsola", "corsola", "코리갑", "Corsola", 2),
    ("celebi", "celebi", "세레비", "Celebi", 2),
    # 칠색조(46x49)는 48x45 본문 한계를 넘어 리사이즈 없이는 못 넣는다 → 폴리곤2로 대체
    ("porygon2", "porygon2", "폴리곤2", "Porygon2", 2),
    ("tyranitar", "tyranitar", "마기라스", "Tyranitar", 2),
    # ── 96종 확장 (2.3.0) — 54종에서 42종을 더해 여섯 무리 × 16마리.
    # 1·2세대만. 프리져(44x46)·칠색조(46x49)만 48x45 본문 한계를 넘어 뺐다.
    # 1세대 — 관동
    ("raichu", "raichu", "라이츄", "Raichu", 1),
    ("clefairy", "clefairy", "삐삐", "Clefairy", 1),
    ("ninetales", "ninetales", "나인테일", "Ninetales", 1),
    ("growlithe", "growlithe", "가디", "Growlithe", 1),
    ("zubat", "zubat", "주뱃", "Zubat", 1),
    ("alakazam", "alakazam", "후딘", "Alakazam", 1),
    ("machamp", "machamp", "괴력몬", "Machamp", 1),
    ("haunter", "haunter", "고우스트", "Haunter", 1),
    ("onix", "onix", "롱스톤", "Onix", 1),
    ("hitmonlee", "hitmonlee", "시라소몬", "Hitmonlee", 1),
    ("chansey", "chansey", "럭키", "Chansey", 1),
    ("kangaskhan", "kangaskhan", "캥카", "Kangaskhan", 1),
    ("scyther", "scyther", "스라크", "Scyther", 1),
    ("electabuzz", "electabuzz", "에레브", "Electabuzz", 1),
    ("magmar", "magmar", "마그마", "Magmar", 1),
    ("tauros", "tauros", "켄타로스", "Tauros", 1),
    ("aerodactyl", "aerodactyl", "프테라", "Aerodactyl", 1),
    ("zapdos", "zapdos", "썬더", "Zapdos", 1),
    ("moltres", "moltres", "파이어", "Moltres", 1),
    ("dratini", "dratini", "미뇽", "Dratini", 1),
    ("dragonair", "dragonair", "신뇽", "Dragonair", 1),
    ("porygon", "porygon", "폴리곤", "Porygon", 1),
    ("starmie", "starmie", "아쿠스타", "Starmie", 1),
    ("mr_mime", "mr-mime", "마임맨", "Mr. Mime", 1),
    # 2세대 — 성도
    ("crobat", "crobat", "크로뱃", "Crobat", 2),
    ("togetic", "togetic", "토게틱", "Togetic", 2),
    ("bellossom", "bellossom", "아르코", "Bellossom", 2),
    ("murkrow", "murkrow", "니로우", "Murkrow", 2),
    ("slowking", "slowking", "야도킹", "Slowking", 2),
    ("misdreavus", "misdreavus", "무우마", "Misdreavus", 2),
    ("wobbuffet", "wobbuffet", "마자용", "Wobbuffet", 2),
    ("gligar", "gligar", "글라이거", "Gligar", 2),
    ("teddiursa", "teddiursa", "깜지곰", "Teddiursa", 2),
    ("ursaring", "ursaring", "링곰", "Ursaring", 2),
    ("houndoom", "houndoom", "헬가", "Houndoom", 2),
    ("kingdra", "kingdra", "킹드라", "Kingdra", 2),
    ("miltank", "miltank", "밀탱크", "Miltank", 2),
    ("blissey", "blissey", "해피너스", "Blissey", 2),
    ("sudowoodo", "sudowoodo", "꼬지모", "Sudowoodo", 2),
    ("raikou", "raikou", "라이코", "Raikou", 2),
    ("entei", "entei", "앤테이", "Entei", 2),
    ("suicune", "suicune", "스이쿤", "Suicune", 2),
]


def fetch():
    """원본 아이콘을 tools/sprite-src 로 내려받고 출처·해시를 남긴다."""
    os.makedirs(SRC_DIR, exist_ok=True)
    manifest = {}
    for sid, name, *_ in SPECIES:
        path = os.path.join(SRC_DIR, f"{name}.png")
        if not os.path.isfile(path):
            url = f"{BASE}/{name}.png"
            with urllib.request.urlopen(url, timeout=30) as res:
                data = res.read()
            with open(path, "wb") as fp:
                fp.write(data)
        with open(path, "rb") as fp:
            digest = hashlib.sha256(fp.read()).hexdigest()
        manifest[sid] = {"source": f"{BASE}/{name}.png", "sha256": digest}
    with open(os.path.join(SRC_DIR, "sources.json"), "w", encoding="utf-8") as fp:
        json.dump(manifest, fp, ensure_ascii=False, indent=1)
    return manifest


def _normalize(img: Image.Image, lift: int) -> Image.Image:
    """투명 여백을 잘라 48x48 캔버스의 지면에 정수 위치로 올린다."""
    img = img.convert("RGBA")
    bbox = img.getbbox()
    if bbox is None:
        raise ValueError("빈 스프라이트")
    body = img.crop(bbox)
    w, h = body.size
    if w > CANVAS or h > GROUND - STEP:
        raise ValueError(f"캔버스보다 큼: {w}x{h}")
    canvas = Image.new("RGBA", (CANVAS, CANVAS), (0, 0, 0, 0))
    x = (CANVAS - w) // 2
    y = GROUND - h - lift
    canvas.paste(body, (x, y), body)
    return canvas


def build(out_dir: str = ASSETS):
    """assets/sprites/{id}_{frame}.png 생성."""
    os.makedirs(out_dir, exist_ok=True)
    for f in os.listdir(out_dir):
        if f.endswith(".png"):
            os.remove(os.path.join(out_dir, f))
    count = 0
    stats = []
    for sid, name, *_ in SPECIES:
        src = Image.open(os.path.join(SRC_DIR, f"{name}.png"))
        for frame, lift in ((0, 0), (1, STEP)):
            _normalize(src, lift).save(os.path.join(out_dir, f"{sid}_{frame}.png"))
            count += 1
        b = src.convert("RGBA").getbbox()
        stats.append({"id": sid, "ko": name, "w": b[2] - b[0], "h": b[3] - b[1]})
    print(f"sprites={count} species={len(SPECIES)}")
    return stats
