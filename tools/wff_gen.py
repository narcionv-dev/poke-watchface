#!/usr/bin/env python3
"""watchface.xml 의 반복 구역을 만든다 — 포켓몬 무대(54종 · 4무리)와 시간 숫자 5칸.

손으로 54마리 × (2프레임 + Transform 3줄)을 쓰면 오타가 나기 쉬워서 이 스크립트가
watchface.xml 안의 표시 구역만 다시 채운다:

    <!-- BEGIN GENERATED: pokemon_stage (tools/wff_gen.py) -->
    …
    <!-- END GENERATED: pokemon_stage -->

    <!-- BEGIN GENERATED: time_digits (tools/wff_gen.py) -->
    …
    <!-- END GENERATED: time_digits -->

나머지(다이얼·눈금·날짜·상태줄·걸음수·AOD 시계)는 watchface.xml 에 직접 쓴다.

무대 기하 (450 기준, 중심 225,225)
  · 스프라이트 82×82 (48도트 × 1.7) → 상자 반지름 41
    WFF 의 x·y 는 상자의 **좌상단**이다(중심이 아니다) → 중심 좌표에서 반지름 41 을 뺀 값을 쓴다.
    (같은 이유로 시간 숫자도 중심에서 상자 폭/2 를 뺀다.)
  · 궤도 두 줄: 바깥 170 · 안쪽 166 (지시 범위 155~170). 한 바퀴 60초(6°/s) 같은 방향·
    같은 속도라 무리끼리 상대 위치가 변하지 않는다 → 겹침은 배치로만 정해진다.
  · 자리는 '글자 폭만큼 자리를 나눠 갖는' 방식(kerning): 잉크가 넓은 아이는 각도를 더
    차지하고, 이웃 사이 빈틈은 모두 같다. 그래서 큰 날개(lugia)도 옆 아이와 닿지 않는다.
  · 홉: y 에 -4.5 * (0.5 + 0.5 sin) → 2.4초 주기로 0~4.5px 튄다.
  · scaleX: 진행 방향(cos θ) 부호로 좌우 반전. 2*floor(cos+1)-1 → ±1
  · 20초마다 다음 무리(14·14·13·13마리)로 바뀌고 80초에 54종이 한 바퀴 돈다.

시간 숫자 (자리별 색 + 그림책 흔들림)
  · 시·분 네 자리와 ':' 를 따로 그린다 → 자리마다 [CONFIGURATION.timeColor.N] 색을 준다.
  · 글자 폭이 자리마다 달라서(1은 24px, 2는 52px …) x 를 폭 표로 계산해 자연스럽게 붙인다.
  · INTERACTIVE 에서만 x·y·angle 을 미세하게 흔든다(주기는 모두 60초의 약수).
  · AOD 에서는 이 묶음이 alpha 0 으로 숨고, 흔들림 없는 TimeText 한 벌만 남는다.

사용:
    python3 tools/wff_gen.py            # watchface.xml 구역 다시 채우기
    python3 tools/wff_gen.py --check    # 파일을 고치지 않고 통계만
"""
from __future__ import annotations

import math
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WATCHFACE = os.path.join(ROOT, "app", "src", "main", "res", "raw", "watchface.xml")
DRAWABLE = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")

# ---------------------------------------------------------------- 무대 기하
SIDE = 450
C = SIDE / 2
SPRITE = 82
HALF = SPRITE / 2
SPEED = 6.0            # 도/초 — 60초에 한 바퀴
R_OUT = 170.0
R_IN = 166.0
R_MEAN = (R_OUT + R_IN) / 2
HOP_AMP = 4.5
HOP_RATE = 150.0       # 도/초 (6의 배수 → 60초 주기와 맞물린다)
HERD_SECONDS = 20      # 무리 하나가 머무는 시간
HERD_COUNT = 4

# 무리 크기 — 14+14+13+13 = 54 (1·2세대 전부)
HERD_SIZES = (14, 14, 13, 13)

# 시간 숫자
TIME_SIZE = 95
COLON_PX = 34 * TIME_SIZE / 97          # 콜론 글리프 폭(95 기준)
DIGIT_PX = {                            # glyph_<n>_v0.png 잉크 폭(97 상자) × 95/97
    0: 51, 1: 24, 2: 53, 3: 46, 4: 47, 5: 49, 6: 48, 7: 48, 8: 48, 9: 50,
}
DIGIT_PX = {k: round(v * TIME_SIZE / 97, 1) for k, v in DIGIT_PX.items()}
TIME_Y = 167
DIGIT_BOX_W = 66

# 자리별 흔들림 (진폭 x·y·각, x주기·y주기 각주기, 위상)
WOBBLE = [
    (1.1, 2.2, 2.6, 48.0, 66.0, 20.0),
    (0.9, 1.8, -2.2, 66.0, 48.0, 140.0),
    (1.2, 2.4, 2.4, 78.0, 60.0, 250.0),
    (1.0, 2.0, -2.6, 54.0, 72.0, 310.0),
    (0.8, 1.6, 2.0, 60.0, 54.0, 80.0),
]
TIME_COLORS = (
    "[CONFIGURATION.timeColor.0]",   # 시 십의 자리 — 코랄
    "[CONFIGURATION.timeColor.1]",   # 시 일의 자리 — 하늘
    "[CONFIGURATION.timeColor.4]",   # 콜론 — 연보라
    "[CONFIGURATION.timeColor.2]",   # 분 십의 자리 — 노랑
    "[CONFIGURATION.timeColor.3]",   # 분 일의 자리 — 민트
)


# ------------------------------------------------------------------ 무리 구성
def species() -> list[str]:
    """drawable-nodpi 의 spr_<종>_0.png 54종을 이름순으로."""
    names = [m.group(1) for m in
             (re.fullmatch(r"spr_(.+)_0\.png", f) for f in os.listdir(DRAWABLE)) if m]
    return sorted(names)


def ink_width(name: str) -> float:
    """82px 로 그렸을 때 잉크 가로 폭 (알파 기준)."""
    from PIL import Image

    im = Image.open(os.path.join(DRAWABLE, f"spr_{name}_0.png")).convert("RGBA")
    left, _, right, _ = im.getchannel("A").getbbox()
    return (right - left) * SPRITE / im.width


def interleave_by_width(names: list[str]) -> list[str]:
    """폭 큰 순으로 반씩 나눠 큰·작은·큰·작은 … — 궤도가 고르게 보이도록."""
    ordered = sorted(names, key=lambda n: (-ink_width(n), n))
    half = (len(ordered) + 1) // 2
    big, small = ordered[:half], ordered[half:]
    return [big[i // 2] if i % 2 == 0 else small[i // 2] for i in range(len(ordered))]


def herds() -> list[list[str]]:
    """54종을 14·14·13·13 네 무리로 나눈다."""
    all_species = species()
    out, i = [], 0
    for size in HERD_SIZES:
        out.append(interleave_by_width(all_species[i:i + size]))
        i += size
    if i != len(all_species):
        raise SystemExit(f"무리 크기 합({i})와 종 수({len(all_species)})가 다르다")
    return out


def stage_slots(herd: list[str]) -> list[tuple[float, float]]:
    """무리 → [(반지름, 위상도)] — 잉크 폭만큼 자리를 나눠 갖고 이웃 빈틈은 같다.

    한 바퀴 둘레(2πR)에서 아이들 폭을 빼고 남은 것을 똑같이 나눠 gap 으로 쓰고,
    폭의 절반씩을 차지하며 한 바퀴를 채운다. 그래서 큰 아이 옆에는 자동으로
    넓은 각도가 배정된다(겹침 방지). 반지름은 바깥/안쪽을 번갈아 쓴다.
    """
    n = len(herd)
    widths = [ink_width(name) for name in herd]
    # 넓은 날개를 가진 아이(lugia 77px 등)는 옆 아이 쪽으로도 뻗어서, 폭이 55px 을 넘는
    # 만큼 각도를 더 준다. 그만큼 이웃이 밀려나 잉크가 스치지 않는다(계산으로 확인).
    shares = [w + max(0.0, w - 55.0) for w in widths]
    gap = (2 * math.pi * R_MEAN - sum(shares)) / n
    out, arc = [], shares[0] / 2 + gap / 2
    for i, name in enumerate(herd):
        if i:
            arc += shares[i - 1] / 2 + gap + shares[i] / 2
        out.append((R_OUT if i % 2 == 0 else R_IN, math.degrees(arc / R_MEAN)))
    return out


def herd_of(seconds_in_hour: float) -> int:
    return int(seconds_in_hour // HERD_SECONDS) % HERD_COUNT


def sprite_xy(radius: float, phase: float, seconds: float, hop_phase: float) -> tuple[float, float]:
    """(반지름, 위상) 자리의 스프라이트 중심 — XML 의 Transform 과 같은 식."""
    rad = math.radians(SPEED * seconds + phase)
    hop = HOP_AMP * (0.5 + 0.5 * math.sin(math.radians(HOP_RATE * seconds + hop_phase)))
    return C + radius * math.sin(rad), C - radius * math.cos(rad) - hop


def stage_positions(seconds_in_hour: float) -> list[tuple[str, float, float, int]]:
    """미리보기가 같은 자리를 그릴 수 있게 시간 → (종, 중심x, 중심y, scaleX) 목록."""
    herd_index = herd_of(seconds_in_hour)
    herd = herds()[herd_index]
    out = []
    for idx, (name, (radius, phase)) in enumerate(zip(herd, stage_slots(herd))):
        x, y = sprite_xy(radius, phase, seconds_in_hour, _hop_phase(herd_index, idx))
        rad = math.radians(SPEED * seconds_in_hour + phase)
        out.append((name, x, y, 1 if math.cos(rad) >= 0 else -1))
    return out


def _num(v: float) -> str:
    """1.0 → 1, 170.0 → 170 (XML 식을 짧게)."""
    return str(int(v)) if float(v).is_integer() else f"{v:g}"


def _hop_phase(herd_index: int, slot: int) -> float:
    return (herd_index * 137 + slot * 47) % 360


def pokemon_xml(name: str, radius: float, phase: float, hop_phase: float, indent: str) -> str:
    t = "[SECOND_MILLISECOND]"
    ang = f"rad({_num(SPEED)} * {t} + {_num(phase)})"
    return (
        f'{indent}<PartAnimatedImage x="184" y="14" width="{SPRITE}" height="{SPRITE}" name="poke_{name}">\n'
        f'{indent}  <AnimationController play="ON_VISIBLE" repeat="TRUE"/>\n'
        f'{indent}  <SequenceImages frameRate="4">\n'
        f'{indent}    <Image resource="spr_{name}_0"/>\n'
        f'{indent}    <Image resource="spr_{name}_1"/>\n'
        f'{indent}  </SequenceImages>\n'
        f'{indent}  <Transform target="x" value="{C - HALF:g} + {_num(radius)} * sin({ang})"/>\n'
        f'{indent}  <Transform target="y" value="{C - HALF:g} - {_num(radius)} * cos({ang})'
        f' - {_num(HOP_AMP)} * (0.5 + 0.5 * sin(rad({_num(HOP_RATE)} * {t} + {_num(hop_phase)})))"/>\n'
        f'{indent}  <Transform target="scaleX" value="2 * floor(cos({ang}) + 1) - 1"/>\n'
        f'{indent}</PartAnimatedImage>\n'
    )


def stage_block() -> str:
    sizes = "·".join(str(s) for s in HERD_SIZES)
    lines = [
        f"      <!-- 시간대별 무리 교대 — {HERD_SECONDS}초마다 다음 무리, "
        f"{HERD_SECONDS * HERD_COUNT}초에 한 바퀴.\n"
        f"           {len(species())}종이 {sizes}마리 네 무리로 나뉜다. -->\n"
        "      <Condition>\n"
        "        <Expressions>\n"
    ]
    for i in range(HERD_COUNT):
        lines.append(
            f'          <Expression name="herd_{i}"><![CDATA[floor(([MINUTE] * 60 + [SECOND]) / '
            f"{HERD_SECONDS}) % {HERD_COUNT} == {i}]]></Expression>\n"
        )
    lines.append("        </Expressions>\n")
    for h, group in enumerate(herds()):
        lines.append(f'        <Compare expression="herd_{h}">\n')
        lines.append(f'          <Group name="herd_{h}" x="0" y="0" width="{SIDE}" height="{SIDE}">\n')
        for slot, (name, (radius, phase)) in enumerate(zip(group, stage_slots(group))):
            lines.append(pokemon_xml(name, radius, phase, _hop_phase(h, slot), "            "))
        lines.append("          </Group>\n        </Compare>\n")
    lines.append("      </Condition>\n")
    return "".join(lines)


# ------------------------------------------------------------ 시간 숫자 5칸
def _digit_width_expr(digit_expr: str) -> str:
    """자리 값 → 글리프 폭(px). 1·2만 눈에 띄게 다르고 나머지는 47 안팎."""
    return (
        f"({digit_expr} == 1 ? {_num(DIGIT_PX[1])} : "
        f"({digit_expr} == 2 ? {_num(DIGIT_PX[2])} : 47.5))"
    )


def time_digits_block() -> str:
    digits = [
        "floor([HOUR_0_23] / 10)",
        "[HOUR_0_23] % 10",
        "floor([MINUTE] / 10)",
        "[MINUTE] % 10",
    ]
    w = [_digit_width_expr(d) for d in digits]
    colon = _num(COLON_PX)
    # 가운데 정렬 기준 자리별 중심 x (합성 폭 W = w0+w1+':'+w2+w3)
    centers = [
        f"{C:g} - ({w[1]} + {colon} + {w[2]} + {w[3]}) / 2",
        f"{C:g} + ({w[0]} - {colon} - {w[2]} - {w[3]}) / 2",
        f"{C:g} + ({w[0]} + {w[1]} - {w[2]} - {w[3]}) / 2",
        f"{C:g} + ({w[0]} + {w[1]} + {colon} - {w[3]}) / 2",
        f"{C:g} + ({w[0]} + {w[1]} + {colon} + {w[2]}) / 2",
    ]
    names = ["digit_h1", "digit_h2", "colon", "digit_m1", "digit_m2"]
    values = [digits[0], digits[1], ":", digits[2], digits[3]]
    comments = [
        "시 십의 자리 — 코랄",
        "시 일의 자리 — 하늘",
        "콜론 — 연보라",
        "분 십의 자리 — 노랑",
        "분 일의 자리 — 민트",
    ]
    out = []
    for k in range(5):
        ax, ay, aa, fx, fy, ph = WOBBLE[k]
        wob_x = f" + {_num(ax)} * sin(rad({_num(fx)} * [SECOND_MILLISECOND] + {_num(ph)}))"
        wob_y = f" + {_num(ay)} * sin(rad({_num(fy)} * [SECOND_MILLISECOND] + {_num(ph + 33)}))"
        sign = "" if aa >= 0 else "-"
        wob_a = (f"{sign}{_num(abs(aa))} * sin(rad({_num(fx + 18)} * [SECOND_MILLISECOND]"
                 f" + {_num(ph + 11)}))")
        out.append(f"      <!-- {comments[k]} -->\n")
        if values[k] == ":":
            # Template 은 Parameter 가 하나는 있어야 해서(XSD), 콜론은 글리프를 MASK 로
            # 그려 tintColor 로 색을 준다. 글자 상자(97) 그대로라 baseline 이 맞는다.
            out.append(
                f'      <PartImage x="0" y="{TIME_Y}" width="{round(COLON_PX)}" height="{TIME_SIZE}"'
                f' name="{names[k]}" renderMode="MASK" tintColor="{TIME_COLORS[k]}">\n'
                f'        <Image resource="glyph_colon_v0"/>\n'
                f'        <Transform target="x" value="({centers[k]}) - {COLON_PX / 2:g}{wob_x}"/>\n'
                f'        <Transform target="y" value="{TIME_Y}{wob_y}"/>\n'
                f'        <Transform target="angle" value="{wob_a}"/>\n'
                f"      </PartImage>\n"
            )
            continue
        out.append(
            f'      <PartText x="0" y="{TIME_Y}" width="{DIGIT_BOX_W}" height="{TIME_SIZE}" name="{names[k]}">\n'
            f'        <Text align="CENTER">\n'
            f'          <BitmapFont family="crayon" size="{TIME_SIZE}" color="{TIME_COLORS[k]}">\n'
            f'            <Template>%s<Parameter expression=\'numberFormat("#", {values[k]})\'/></Template>\n'
            f"          </BitmapFont>\n"
            f"        </Text>\n"
            f'        <Transform target="x" value="({centers[k]}) - {DIGIT_BOX_W / 2:g}{wob_x}"/>\n'
            f'        <Transform target="y" value="{TIME_Y}{wob_y}"/>\n'
            f'        <Transform target="angle" value="{wob_a}"/>\n'
            f"      </PartText>\n"
        )
    return "".join(out)


def _replace_block(text: str, name: str, body: str) -> str:
    pattern = re.compile(
        rf"(<!-- BEGIN GENERATED: {name}[^\n]*-->\n).*?(<!-- END GENERATED: {name} -->)", re.S
    )
    if not pattern.search(text):
        raise SystemExit(f"watchface.xml 에 '{name}' 생성 구역 표시가 없다")
    return pattern.sub(lambda m: m.group(1) + body + "      " + m.group(2), text, count=1)


def main(argv: list[str]) -> int:
    text = open(WATCHFACE, encoding="utf-8").read()
    stage, digits = stage_block(), time_digits_block()
    if "--check" in argv:
        print("무리:", [len(h) for h in herds()])
        print("stage", len(stage), "bytes / digits", len(digits), "bytes")
        return 0
    text = _replace_block(text, "pokemon_stage", stage)
    text = _replace_block(text, "time_digits", digits)
    open(WATCHFACE, "w", encoding="utf-8").write(text)
    print("watchface.xml 갱신:", [len(h) for h in herds()])
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
