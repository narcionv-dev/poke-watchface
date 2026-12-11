#!/usr/bin/env python3
"""watchface.xml 의 반복 구역을 만든다 — 포켓몬 무대(96종 · 6무리 · 2.1 제각각 움직임)와 시간 숫자 5칸,
하단 정보 줄(픽셀 아이콘 + 숫자).

손으로 96마리 × (2프레임 + Transform 3~4줄)을 쓰면 오타가 나기 쉬워서 이 스크립트가
watchface.xml 안의 표시 구역만 다시 채운다:

    <!-- BEGIN GENERATED: pokemon_stage (tools/wff_gen.py) -->
    …
    <!-- END GENERATED: pokemon_stage -->

    <!-- BEGIN GENERATED: time_digits (tools/wff_gen.py) -->
    …
    <!-- END GENERATED: time_digits -->

나머지(다이얼·날짜·상태줄·걸음수·AOD 시계)는 watchface.xml 에 직접 쓴다.

2.1 — 회전목마를 걷어내고 마리마다 다른 움직임을 준다
2.2 — 스프라이트 64px · 궤도 162~175px · 시간 110px · 하단 픽셀 아이콘 (움직임은 2.1 그대로)
2.2+ — 궤도를 크게 넓히고 로밍 두 마리 · 자유로운 궤적 (PR #5 후속)
2.2++ — 스프라이트 74px (상자 반지름 37)
2.2.2 — 스프라이트 84px (상자 반지름 42) · 궤도 바깥 170px · 12시간제 AM/PM 기본
2.3.0 — 96종 · 6무리 × 16마리 · 궤도 126~183px (스프라이트마다 잉크가 원형 가장자리에 닿지 않는 선까지)
=====================================================
2.0 은 54마리가 모두 6°/s 로 같은 방향으로 돌아 회전목마처럼 보였다. 2.1 은 세 가지
역할을 섞어 "무리"가 아니라 "떼"처럼 보이게 한다.

  · 로밍(roam)  — 한 바퀴 크게 도는 아이. 무리마다 **2마리**가 서로 반대 방향으로 돈다.
                  속도는 12·18·24·30°/s 중 무리마다 다른 조합이고, 두 마리도 반지름 파동
                  진폭·위상이 달라 서로 다른 높이에서 스쳐 지나간다.
  · 산책(pace)  — 제 호(弧)를 왕복하는 아이. 삼각파라 일정한 걸음 속도로 걷다가 끝에서
                  돌아선다. 진폭(±3~15°)·주기(5~30초)·위상·걸음 속도(2~9°/s)가 마리마다
                  다르고, 절반은 잔떨림 성분을, 셋 중 하나는 느린 두 번째 성분을 더 갖는다
                  (호의 한가운데서 방향을 트는 자유로운 궤적).
  · 꼼지락(fidget) — 산책 진폭이 아주 작은 아이. 반지름 파동과 홉이 커서 제자리에서
                  들썩인다.

모든 아이가 함께 갖는 것
  · 반지름 파동 R = R0 + A·sin(rad(wr·T + pr)) — 원 궤도가 아니라 안팎으로 꼬물거린다.
    2.3.0 은 진폭 A = 16~26px 로 키워 **126~183px 밴드**를 쓴다: 어떤 아이는 시계
    숫자 코앞(≈126px)까지 쑥 들어왔다가 바깥(≈183px)까지 나가고, 어떤 아이는 밴드의
    안쪽이나 바깥쪽만 크게 돈다. 큰 잉크를 가진 아이는 상자(반지름 42)가 아니라 **잉크**가
    원형 가장자리에 닿지 않는 선까지만 나간다(tools/wff_gen.py: circle_cap).
  · 홉 — 마리마다 높이·주기·리듬이 다르다(부드러운 홉 / 딱딱 내려앉는 홉 / 두 번 튀는 홉).
  · 기울기(선택) — 걷는 동안 몸을 ±1~3.5° 살랑 기울인다.

시계 식 (WFF v2 · 값은 모두 도 단위)
  T  = ([MINUTE] * 60 + [SECOND_MILLISECOND])      ← 분·초를 이어 붙인 연속 시간(초)
  로밍  θ = s·T + θ0                                s ∈ {±6, ±12, ±18}°/s → 60초에 정수 바퀴
  산책  θ = θ0 + Σ Hk·(4·|fract(T/Pk + qk) − 0.5| − 1)
        삼각파: 주기 Pk(60의 약수) 동안 ±Hk 도를 일정 속도로 왕복한다.
  홉    y 에 −A·(0.5 + 0.5·sin(rad(w·T + p)))  (또는 |sin| / 두 성분 곱)
  scaleX 는 **실제 진행 방향(dx/dt 부호)** 에서 뽑는다:
        vx ∝ A·wr·cos(rad(wr·T+pr))·sin θ + R·θ′·cos θ
        θ′ = s (로밍) 또는 Σ Hk·(4/Pk)·sign(0.5 − fract(T/Pk+qk)) (산책)
        scaleX = (vx > 0 ? −1 : +1)   ← 스프라이트 원본이 **왼쪽**을 보므로 오른쪽으로 갈 때 뒤집는다.

60초 주기 연속성
  주파수는 모두 6°/s 의 정수배(360°/60s), 삼각파 주기는 모두 60의 약수라 t=60(분 경계)과
  t=3600(시 경계)에서 값이 그대로 이어진다. 시간식도 [MINUTE]*60 + [SECOND_MILLISECOND] 라
  분이 바뀌는 순간에도 끊기지 않는다 → 순간이동(튐) 없음. (tools/wff_check.py 가 검사한다.)

무대 기하 (450 기준, 중심 225,225)
  · 스프라이트 84×84 (48도트 최근접 확대) → 상자 반지름 42
    WFF 의 x·y 는 상자의 **좌상단**이다(중심이 아니다) → 중심 좌표에서 반지름 42 를 뺀 값을 쓴다.
  · 자리는 '글자 폭만큼 자리를 나눠 갖는' 방식(kerning): 잉크가 넓은 아이는 각도를 더 차지한다.
  · 16초마다 다음 무리(16마리씩 여섯 무리)로 바뀌고 96초에 96종이 한 바퀴 돈다.
  · 자리 사이 여유(clearance) 안에서만 흔들리므로 산책하는 아이끼리는 겹치지 않는다.
    겹침은 한 바퀴 도는 로밍이 옆을 스쳐 지나갈 때뿐이다.

시간 숫자 (자리별 색 + 그림책 흔들림)
  · 시·분 네 자리와 ':' 를 따로 그린다 → 자리마다 [CONFIGURATION.timeColor.N] 색을 준다.
  · 글자 폭이 자리마다 달라서(1은 24px, 2는 52px …) x 를 폭 표로 계산해 자연스럽게 붙인다.
  · INTERACTIVE 에서만 x·y·angle 로 흔든다 — 2.2.3 부터 y 는 진폭 11~12.6px(왕복 22~25px)로
    위아래로 크게, x·angle 은 예전처럼 미세하게(주기는 모두 60초의 약수).
  · AOD 에서는 이 묶음이 alpha 0 으로 숨고, 흔들림 없는 TimeText 한 벌만 남는다.

사용:
    python3 tools/wff_gen.py            # watchface.xml 구역 다시 채우기
    python3 tools/wff_gen.py --check    # 파일을 고치지 않고 통계만
"""
from __future__ import annotations

import hashlib
import math
import os
import re
import sys
from dataclasses import dataclass

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WATCHFACE = os.path.join(ROOT, "app", "src", "main", "res", "raw", "watchface.xml")
DRAWABLE = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")

# ---------------------------------------------------------------- 무대 기하
SIDE = 450.0
C = SIDE / 2
# 2.2 — 스프라이트를 82px 에서 64px 로 줄인다(아담한 픽셀 캐릭터, 가운데 시간이 넓어진다)
# 2.2+ — 실기에서 조금 더 크게 보이도록 64px → 74px
# 2.2.2 — 한 번 더 키운다: 74px → 84px (까바 요청 "포켓몬 사이즈 조금더 키워")
SPRITE = 84
HALF = SPRITE / 2              # 42 — 스프라이트 상자의 반지름
BOX = C - HALF                 # 183 — WFF x·y 는 상자 좌상단

# 연속 시간 — 분이 바뀌어도 이어진다 ([SECOND_MILLISECOND] 만 쓰면 60초마다 되감긴다)
CLOCK = "([MINUTE] * 60 + [SECOND_MILLISECOND])"

# 반지름 안전 범위(지시값) — 이 밴드 안에서 시계 근처까지 쑥 들어왔다 바깥까지 나간다
SAFE_MIN = 126.0
# 2.3.0 — 96종을 16마리씩 여섯 무리로. 16마리가 한 궤도에 서면 자리 사이가 좁아
# 바깥을 183px 까지 밀어 원을 넓게 쓴다(까바 지시 "반지름 126~183px").
# 상자(84px) 모서리는 원(225)에 닿을 수 있지만, 그 모서리는 투명하고 **잉크**는
# 스프라이트마다 circle_cap() 으로 재어 가장자리 2px 안쪽에 머문다.
SAFE_MAX = 183.0
ORBIT_R_MEAN = 166.0           # 자리(kerning)를 나누는 기준 반지름 — 16마리가 설 수 있게 바깥으로
# 파동의 실제 끝 — 홉(최대 2.5px)까지 더해도 잉크가 원형 가장자리를 넘지 않도록 조금 안쪽
R_INNER = 126.0
R_OUTER = 183.0
R_MIN_AMP = 16.0               # 반지름 파동 진폭 A — 아이마다 16~22px
R_MAX_AMP = 22.0               # 16마리가 빽빽해 큰 진폭은 이웃과 포개진다 — 22px 까지
# 원형 가장자리(반지름 225)에서 잉크까지 남기는 최소 여유
EDGE_PAD = 2.0
EDGE_MARGIN = C - (SAFE_MAX + HALF)   # 상자 기준 −0px — 실제 여유는 잉크로 잰다

# ---------------------------------------------------------------- 글자 배치
# 위→아래 네 층: 날짜(35) · 시간(110) · 날씨·배터리(25) · 걸음수(25)
DATE_SIZE = 35
DATE_BASELINE = 152.0
DATE_COLOR = "#fff7eccc"       # 날짜·요일 크림색
TIME_SIZE = 110
TIME_Y = 172                   # 시간 글자 상자 위 — baseline ≈ 267 (잉크 가운데 = 225)
INFO_SIZE = 26
# 2.2.3 — 시간 숫자가 위아래로 크게(왕복 22~25px) 움직이므로 하단 두 줄을 6px 내린다.
# 숫자 잉크 바닥(274)에서 날씨 줄 잉크 위(291.5)까지 17px 이 남아 어떤 순간에도 겹치지 않는다.
INFO_BASELINE = 314.0
STEPS_BASELINE = 346.0
INFO_Y = round(INFO_BASELINE - 84 * INFO_SIZE / 97)     # 292
STEPS_Y = round(STEPS_BASELINE - 84 * INFO_SIZE / 97)   # 323

# 하단 정보용 픽셀 아이콘 — res/drawable-nodpi 로 꾸러 오는 22x22 · 24x14
ICON_SUN = (22, 22)
ICON_BATTERY = (24, 14)
ICON_PAW = (22, 22)
ICON_GAP = 4                   # 아이콘 ↔ 숫자
ICON_ROW_GAP = 8               # 온도 묶음 ↔ 배터리 묶음
TEMP_BOX = 47                  # "-12°" 가 들어가는 글자 상자
BATT_BOX = 52                  # "100%" 가 들어가는 글자 상자
STEPS_BOX = 80                 # "12,345" 가 들어가는 글자 상자

HERD_SECONDS = 16      # 무리 하나가 머무는 시간
HERD_COUNT = 6
HERD_SIZES = (16, 16, 16, 16, 16, 16)   # 96 (1·2세대 96종)

# 로밍 속도 — 무리마다 두 마리, 서로 반대 방향. 시계(+)·반시계(−)를 섞고 크기도 다르게.
ROAM_SPEEDS = (
    (30.0, -18.0),
    (-24.0, 18.0),
    (18.0, -30.0),
    (-18.0, 24.0),
    (24.0, -24.0),
    (-30.0, 30.0),
)
# 무리 안에서 로밍 두 마리가 서는 자리(비율) — 그 근처에서 가장 홀쭉한 아이(반 바퀴 떨어져)
ROAM_FRACTIONS = (0.25, 0.75)

# 시간 숫자
TIME_COLON_PX = 34 * TIME_SIZE / 97     # 콜론 글리프 폭(110 기준) — 아래에서 실제 PNG 폭으로 대신한다
COLON_PX = TIME_COLON_PX


def _glyph_px(ch: str) -> float:
    """글리프 PNG 의 가로 폭(px, 97 상자 그대로)."""
    from PIL import Image

    name = {
        ":": "glyph_colon_v0", ",": "glyph_comma_v0", ".": "glyph_dot_v0",
        "%": "glyph_pct_v0", "°": "glyph_deg_v0", "-": "glyph_minus_v0",
        "(": "glyph_lparen_v0", ")": "glyph_rparen_v0", " ": "glyph_space",
    }.get(ch, f"glyph_{ch}_v0")
    return Image.open(os.path.join(DRAWABLE, name + ".png")).width


DIGIT_PX = {d: round(_glyph_px(str(d)) * TIME_SIZE / 97, 1) for d in range(10)}
DEFAULT_DIGIT_PX = round(_glyph_px("8") * TIME_SIZE / 97, 1)   # 보통 폭(3·5·6·7·8)
COLON_PX = round(_glyph_px(":") * TIME_SIZE / 97, 1)
TIME_COLON_PX = COLON_PX
DIGIT_BOX_W = 72

# 자리별 흔들림 (진폭 x·y·각, x주기·y주기 각주기, 위상)
# 2.2.3 — 까바 요청 "글씨 더 크게 움직이게 해줘 위아래로"(숫자): y 진폭을 1.6~2.4px 에서
# 11~12.6px 로 올려 한 자리가 왕복 22~25px 를 오르내린다. x(0.8~1.2px)·angle(2~2.6°)은
# 그대로 두어 좌우로는 조용히, 위아래로만 크게 꾸물거린다.
# y 는 네 자리가 같은 6초 주기(60°/s)를 쓰고 위상만 10°씩 늦춰 왼쪽→오른쪽으로 살짝 물결이
# 지나가듯 함께 오르내린다. 자리마다 주기가 다르면 큰 진폭에서 숫자가 제각각 튀어 고장처럼 보였다.
WOBBLE = [
    (1.1, 11.0, 2.6, 48.0, 60.0, 20.0),
    (0.9, 12.6, -2.2, 66.0, 60.0, 30.0),
    (1.2, 11.8, 2.4, 78.0, 60.0, 40.0),
    (1.0, 12.4, -2.6, 54.0, 60.0, 50.0),
    (0.8, 12.0, 2.0, 60.0, 60.0, 60.0),
]
TIME_COLORS = (
    "[CONFIGURATION.timeColor.0]",   # 시 십의 자리 — 코랄
    "[CONFIGURATION.timeColor.1]",   # 시 일의 자리 — 하늘
    "[CONFIGURATION.timeColor.4]",   # 콜론 — 연보라
    "[CONFIGURATION.timeColor.2]",   # 분 십의 자리 — 노랑
    "[CONFIGURATION.timeColor.3]",   # 분 일의 자리 — 민트
)

# 잔디 배경을 켰을 때 밝은 풀밭 위에서도 글자가 읽히도록 까는 어두운 그림자.
# 시간 숫자(110px)는 3px, 날짜·하단 글자(35·26px)는 2px 아래·오른쪽으로 비껴 그린다.
# WFF v2 에는 글자 테두리(shadow) 속성이 없어서, 같은 글자를 진초록 반투명으로 한 번 더
# 그려 그림자로 쓴다. 잔디를 끈 기본 다크 다이얼에서는 어두운 바탕과 거의 같은 색이라
# 눈에 띄지 않는다(그래서 조건 없이 늘 깔아 둔다 — 레이어·조건을 늘리지 않는다).
SHADOW_COLOR = "#99103312"       # AARRGGBB — 진초록 60%
TIME_SHADOW = 3                  # 시간 숫자 테두리 두께(px)
INFO_SHADOW = 2                  # 날짜·날씨·걸음수 테두리 두께(px)
SHADOW_RING = ((-1, 0), (1, 0), (0, -1), (0, 1))   # 단위 테두리 방향 — 아래에서 두께를 곱한다

HOP_RATES = (30.0, 60.0, 90.0, 120.0, 150.0, 180.0, 240.0)   # 도/초 — 모두 6의 배수
SWING_PERIODS = (5.0, 6.0, 7.5, 10.0, 12.0, 15.0, 20.0, 30.0)  # 초 — 모두 60의 약수
FLUTTER_PERIODS = (5.0, 6.0, 7.5, 10.0)                      # 초 — 모두 60의 약수
RADIUS_RATES = (6.0, 12.0, 18.0, 24.0, 30.0)                 # 도/초 — 모두 6의 배수


# ------------------------------------------------------------------ 무리 구성
def species() -> list[str]:
    """drawable-nodpi 의 spr_<종>_0.png 96종을 이름순으로."""
    names = [m.group(1) for m in
             (re.fullmatch(r"spr_(.+)_0\.png", f) for f in os.listdir(DRAWABLE)) if m]
    return sorted(names)


def ink_width(name: str) -> float:
    """스프라이트 상자(84px) 안에서의 잉크 가로 폭 — 두 프레임 중 넓은 쪽."""
    from PIL import Image

    widest = 0.0
    for frame in (0, 1):
        path = os.path.join(DRAWABLE, f"spr_{name}_{frame}.png")
        if not os.path.exists(path):
            continue
        im = Image.open(path).convert("RGBA")
        left, _, right, _ = im.getchannel("A").getbbox()
        widest = max(widest, (right - left) * SPRITE / im.width)
    return widest


def ink_offset(name: str) -> float:
    """스프라이트 중심에서 잉크 네모의 가장 먼 모서리까지 거리(px) — 두 프레임 중 큰 쪽.

    상자(84px)는 투명한 모서리까지 포함하므로 원형 가장자리 여유를 잴 때는 상자 반지름
    42 가 아니라 실제 잉크까지의 거리를 쓴다. 그래야 넓은 날개(갸라도스 등)가 원 밖으로
    잘리지 않으면서, 몸이 작은 아이는 상자보다 더 바깥(183px)까지 나갈 수 있다.
    """
    from PIL import Image

    far = 0.0
    for frame in (0, 1):
        path = os.path.join(DRAWABLE, f"spr_{name}_{frame}.png")
        if not os.path.exists(path):
            continue
        im = Image.open(path).convert("RGBA")
        box = im.getchannel("A").getbbox()
        if box is None:
            continue
        scale = SPRITE / im.width
        left, top, right, bottom = (v * scale for v in box)
        dx = max(abs(left - HALF), abs(right - HALF))
        dy = max(abs(top - HALF), abs(bottom - HALF))
        far = max(far, math.hypot(dx, dy))
    return far


def circle_cap(name: str, hop_amp: float) -> float:
    """이 아이의 잉크가 원형 가장자리(반지름 225)에 닿지 않는 가장 바깥 반지름(px)."""
    return C - EDGE_PAD - hop_amp - ink_offset(name)


def interleave_by_width(names: list[str]) -> list[str]:
    """폭 큰 순으로 반씩 나눠 큰·작은·큰·작은 … — 궤도가 고르게 보이도록."""
    ordered = sorted(names, key=lambda n: (-ink_width(n), n))
    half = (len(ordered) + 1) // 2
    big, small = ordered[:half], ordered[half:]
    return [big[i // 2] if i % 2 == 0 else small[i // 2] for i in range(len(ordered))]


def herds() -> list[list[str]]:
    """96종을 HERD_SIZES 대로 나눈다 (2.3.0 은 16마리씩 여섯 무리)."""
    all_species = species()
    out, i = [], 0
    for size in HERD_SIZES:
        out.append(interleave_by_width(all_species[i:i + size]))
        i += size
    if i != len(all_species):
        raise SystemExit(f"무리 크기 합({i})와 종 수({len(all_species)})가 다르다")
    return out


def stage_slots(herd: list[str]) -> list[float]:
    """무리 → [기본 각도(도)] — 잉크 폭만큼 자리를 나눠 갖고 이웃 빈틈은 같다.
    한 바퀴 둘레(2πR)에서 아이들 폭을 빼고 남은 것을 똑같이 나눠 gap 으로 쓰고,
    폭의 절반씩을 차지하며 한 바퀴를 채운다. 그래서 큰 아이 옆에는 자동으로
    넓은 각도가 배정된다. (2.1 에서는 이 각도가 '제자리'이고, 각자 이 근처에서 움직인다.)
    """
    n = len(herd)
    r_mean = ORBIT_R_MEAN
    widths = [ink_width(name) for name in herd]
    # 2.3.0 — 16마리가 한 궤도에 서면 잉크 폭을 그대로 다 나눌 자리가 없다. 스프라이트
    # 네모는 투명한 모서리가 넓어서, 자리(kerning)는 **보이는 몸통(잉크 폭의 86%)** 을
    # 기준으로 나누고, 넓은 날개를 가진 아이(lugia 60px · onix 82px)만 조금 더 받는다.
    # 그래야 이웃끼리 실제로 겹치는 픽셀이 거의 남지 않는다(tools/wff_check.py 로 확인).
    shares = [w * 0.86 + max(0.0, w - 43.0) * 0.4 for w in widths]
    gap = (2 * math.pi * r_mean - sum(shares)) / n
    out, arc = [], shares[0] / 2 + gap / 2
    for i in range(n):
        if i:
            arc += shares[i - 1] / 2 + gap + shares[i] / 2
        out.append(math.degrees(arc / r_mean) % 360.0)
    return out


def slot_clearance(herd: list[str]) -> list[float]:
    """자리마다 양옆 이웃 잉크와의 여유(px) — 이만큼 안에서만 흔들리면 서로 닿지 않는다."""
    angles = stage_slots(herd)
    n = len(herd)
    widths = [ink_width(name) for name in herd]
    gaps = []
    for i in range(n):
        j = (i + 1) % n
        span = ORBIT_R_MEAN * math.radians((angles[j] - angles[i]) % 360.0)
        gaps.append(span - (widths[i] + widths[j]) / 2)
    return [min(gaps[i - 1], gaps[i]) for i in range(n)]


def herd_of(seconds_in_hour: float) -> int:
    return int(seconds_in_hour // HERD_SECONDS) % HERD_COUNT


# ------------------------------------------------------------------ 개별 움직임
def _unit(name: str, salt: str) -> float:
    """이름에서 뽑는 0~1 난수 — 실행할 때마다 같다(재현 가능한 배치)."""
    digest = hashlib.md5(f"{name}:{salt}".encode("utf-8")).digest()
    return int.from_bytes(digest[:4], "big") / 2 ** 32


def _pick(options, u: float):
    return options[min(len(options) - 1, int(u * len(options)))]


@dataclass(frozen=True)
class Member:
    """한 마리의 움직임 — XML 식과 미리보기 계산이 같은 값을 쓰도록 한 곳에 모은다."""

    name: str
    role: str                       # roam | pace | fidget
    angle0: float                   # 도
    speed: float                    # roam 전용 (도/초, 부호 = 방향)
    swings: tuple                   # pace/fidget: ((진폭 도, 주기 초, 위상 0~1), …)
    r0: float                       # 반지름 기준
    ra: float                       # 반지름 파동 진폭
    wr: float                       # 반지름 파동 각속도 (도/초)
    rp: float                       # 반지름 파동 위상 (도)
    hop_amp: float
    hop_rate: float
    hop_phase: float
    hop_kind: str                   # soft | snap | double
    hop_rate2: float = 0.0
    hop_phase2: float = 0.0
    tilt_amp: float = 0.0
    tilt_rate: float = 0.0
    tilt_phase: float = 0.0

    # ---------------------------------------------------------- 수치(미리보기용)
    def radius(self, t: float) -> float:
        return self.r0 + self.ra * math.sin(math.radians(self.wr * t + self.rp))

    def angle(self, t: float) -> float:
        theta = self.angle0 + (self.speed * t if self.role == "roam" else 0.0)
        for amp, period, phase in self.swings:
            theta += amp * _tri(t / period + phase)
        return theta

    def hop(self, t: float) -> float:
        if self.hop_kind == "snap":
            return self.hop_amp * abs(math.sin(math.radians(self.hop_rate * t + self.hop_phase)))
        if self.hop_kind == "double":
            return self.hop_amp * (0.5 + 0.5 * math.sin(
                math.radians(self.hop_rate * t + self.hop_phase))) * (
                0.55 + 0.45 * math.sin(math.radians(self.hop_rate2 * t + self.hop_phase2)))
        return self.hop_amp * (0.5 + 0.5 * math.sin(math.radians(self.hop_rate * t + self.hop_phase)))

    def tilt(self, t: float) -> float:
        if not self.tilt_amp:
            return 0.0
        return self.tilt_amp * math.sin(math.radians(self.tilt_rate * t + self.tilt_phase))

    def d_angle(self, t: float) -> float:
        """θ′ (도/초) — scaleX 를 정확히 맞추기 위한 해석적 도함수."""
        total = self.speed if self.role == "roam" else 0.0
        for amp, period, phase in self.swings:
            u = t / period + phase
            total += amp * (4.0 / period) * (-1.0 if (u - math.floor(u)) < 0.5 else 1.0)
        return total

    def vx(self, t: float) -> float:
        """dx/dt 에 비례하는 값(공통 π/180 은 생략) — 부호만 쓴다."""
        th = math.radians(self.angle(t))
        r = self.radius(t)
        dr = self.ra * self.wr * math.cos(math.radians(self.wr * t + self.rp))
        return dr * math.sin(th) + r * self.d_angle(t) * math.cos(th)

    def position(self, t: float):
        """스프라이트 중심 (cx, cy)."""
        th = math.radians(self.angle(t))
        r = self.radius(t)
        return C + r * math.sin(th), C - r * math.cos(th) - self.hop(t)

    def facing(self, t: float) -> int:
        """scaleX — 원본 그림이 왼쪽을 보므로 오른쪽으로 갈 때 −1."""
        return -1 if self.vx(t) > 0 else 1

    # ---------------------------------------------------------------- XML 식
    def expr_angle(self) -> str:
        terms = [f"{_num(self.speed)} * {CLOCK} + {_num(self.angle0)}" if self.role == "roam"
                 else _num(self.angle0)]
        for amp, period, phase in self.swings:
            terms.append(
                f"{_num(amp)} * (4 * abs(fract({CLOCK} / {_num(period)} + {_num(phase)}) - 0.5) - 1)"
            )
        return " + ".join(terms)

    def expr_radius(self) -> str:
        return (f"{_num(self.r0)} + {_num(self.ra)} * "
                f"sin(rad({_num(self.wr)} * {CLOCK} + {_num(self.rp)}))")

    def expr_hop(self) -> str:
        if self.hop_kind == "snap":
            return (f"{_num(self.hop_amp)} * abs(sin(rad({_num(self.hop_rate)} * {CLOCK} "
                    f"+ {_num(self.hop_phase)})))")
        if self.hop_kind == "double":
            return (f"{_num(self.hop_amp)} * (0.5 + 0.5 * sin(rad({_num(self.hop_rate)} * {CLOCK} "
                    f"+ {_num(self.hop_phase)}))) * (0.55 + 0.45 * sin(rad("
                    f"{_num(self.hop_rate2)} * {CLOCK} + {_num(self.hop_phase2)})))")
        return (f"{_num(self.hop_amp)} * (0.5 + 0.5 * sin(rad({_num(self.hop_rate)} * {CLOCK} "
                f"+ {_num(self.hop_phase)})))")

    def expr_d_angle(self) -> str:
        terms = [_num(self.speed)] if self.role == "roam" else []
        for amp, period, phase in self.swings:
            terms.append(
                f"{_num(amp)} * (4 / {_num(period)}) * "
                f"(0.5 &gt; fract({CLOCK} / {_num(period)} + {_num(phase)}) ? -1 : 1)"
            )
        if not terms:
            return "0"
        return " + ".join(terms).replace("+ -", "- ")

    def expr_vx(self) -> str:
        ang = self.expr_angle()
        return (f"{_num(self.ra)} * {_num(self.wr)} * "
                f"cos(rad({_num(self.wr)} * {CLOCK} + {_num(self.rp)})) * sin(rad({ang}))"
                f" + ({self.expr_radius()}) * ({self.expr_d_angle()}) * cos(rad({ang}))")

    def expr_tilt(self) -> str:
        return (f"{_num(self.tilt_amp)} * sin(rad({_num(self.tilt_rate)} * {CLOCK} "
                f"+ {_num(self.tilt_phase)}))")

    def describe(self) -> str:
        if self.role == "roam":
            way = "시계" if self.speed > 0 else "반시계"
            head = f"로밍 {_num(abs(self.speed))}°/s {way} + 흔들림 ±{_num(self.swings[0][0])}°"
        elif self.role == "fidget":
            amp, period, _ = self.swings[0]
            head = f"꼼지락 ±{_num(amp)}° / {_num(period)}초"
        else:
            amp, period, _ = self.swings[0]
            head = f"산책 ±{_num(amp)}° / {_num(period)}초"
        return (f"{head} · r {_num(self.r0)}±{_num(self.ra)} · "
                f"홉 {_num(self.hop_amp)}px/{_num(360.0 / self.hop_rate)}초")


def _tri(u: float) -> float:
    """−1~1 삼각파 — 일정한 속도로 걷다가 끝에서 돌아선다."""
    f = u - math.floor(u)
    return 4.0 * abs(f - 0.5) - 1.0


def _num(v: float) -> str:
    """1.0 → 1, 170.0 → 170, 0.25 → 0.25 (XML 식을 짧게)."""
    s = f"{float(v):.4f}".rstrip("0").rstrip(".")
    return s if s not in ("", "-0") else "0"


def _radius_wave(amp: float, place: float, outer: float = R_OUTER) -> float:
    """반지름 파동의 중심 — 안쪽 끝(R_INNER)과 바깥쪽 끝(outer) 사이 어디에 둘지.

    진폭이 밴드의 절반보다 크면(amp > (outer-R_INNER)/2) 안쪽·바깥쪽 끝을 둘 다 밴드
    안에 넣을 수 없다. 그때는 잉크가 원형 가장자리에 닿지 않도록 바깥 끝을 outer 에 맞춘다
    (안쪽 끝은 밴드 안쪽으로 들어간다).
    """
    inner = R_INNER + amp
    edge = outer - amp
    if edge < inner:
        return edge
    return inner + (edge - inner) * place


def make_member(name: str, role: str, angle0: float, roam_speed: float = 0.0,
                amp_budget: float = 6.0) -> Member:
    """이름에서 결정적으로 뽑은 개성 — 같은 종은 언제나 같은 움직임."""
    def u(salt: str) -> float:
        return _unit(name, salt)

    hop_kind = _pick(("soft", "snap", "double", "soft"), u("hop-kind"))
    # 스프라이트 상자에 맞춰 홉도 낮게 둔다(84px 상자에서 2px 이면 충분히 들썩인다).
    # 파동 측정 반지름에 홉이 더해지므로 상한을 2.5px 로 둔다.
    hop_amp = (0.7 + 1.3 * u("hop-amp")) if role == "roam" else (0.8 + 1.7 * u("hop-amp"))
    hop_rate = _pick(HOP_RATES, u("hop-rate"))
    hop_phase = 360.0 * u("hop-phase")
    hop_rate2 = _pick(HOP_RATES, u("hop-rate2"))
    hop_phase2 = 360.0 * u("hop-phase2")

    tilt = 0.0
    tilt_rate = tilt_phase = 0.0
    if u("tilt") < 0.6:
        tilt = 1.0 + 3.0 * u("tilt-amp")
        tilt_rate = _pick((12.0, 18.0, 24.0, 30.0), u("tilt-rate"))
        tilt_phase = 360.0 * u("tilt-phase")

    wr = _pick(RADIUS_RATES, u("radius-rate"))
    rp = 360.0 * u("radius-phase")

    # 반지름 파동 — 아이마다 진폭(16~26px)도, 밴드 안에서 어디를 크게 도는지(안쪽/바깥쪽)도
    # 다르다. 어떤 아이는 시계 숫자 코앞(≈126px)까지 쑥 들어왔다 바깥(≈183px)까지 나가고,
    # 어떤 아이는 밴드의 안쪽이나 바깥쪽만 크게 돈다.
    # 큰 잉크(넓은 날개·키 큰 몸)는 상자가 아니라 잉크가 원형 가장자리에 닿지 않는 선까지만 나간다.
    r_amp = R_MIN_AMP + (R_MAX_AMP - R_MIN_AMP) * u("r-amp")
    outer = min(R_OUTER, circle_cap(name, hop_amp))
    r_amp = min(r_amp, max(8.0, (outer - R_INNER) / 2.0))
    r0 = _radius_wave(r_amp, u("r-place"), outer)

    if role == "roam":
        # 큰 원을 돌면서도 각도가 천천히 흔들려 같은 자리를 정확히 다시 지나지 않는다.
        weave = 4.0 + 6.0 * u("weave-amp")
        swings = ((round(weave, 2), _pick((30.0, 60.0), u("weave-period")),
                   round(u("weave-phase"), 4)),)
        return Member(
            name=name, role=role, angle0=angle0, speed=roam_speed, swings=swings,
            r0=r0, ra=r_amp,
            wr=wr, rp=rp,
            hop_amp=hop_amp, hop_rate=hop_rate, hop_phase=hop_phase, hop_kind=hop_kind,
            hop_rate2=hop_rate2, hop_phase2=hop_phase2,
            tilt_amp=tilt, tilt_rate=tilt_rate, tilt_phase=tilt_phase,
        )

    # 산책 진폭 — 이웃과의 여유(amp_budget) 안에서만. 그 안에서도 아이마다 다르게.
    # 예산을 주 성분과 느린 성분으로 나눠 써서, 둘을 합쳐도 이웃 자리를 넘지 않는다.
    small = u("swing-amp")
    # 16마리씩 빽빽한 무리에서는 이웃 여유가 2~3° 뿐이다. 그 안에서도 최소 ±2.2° 는
    # 제자리에서 꼬물거리게 해, 무리가 통째로 멈춘 그림처럼 보이지 않게 한다.
    main = max(2.2, amp_budget * (0.32 + 0.68 * small ** 1.25))
    phase1 = u("swing-phase")
    # 걷는 속도(4·진폭/주기)가 2~9°/s — 느긋한 애, 빠릿한 애
    want = 1.5 + 8.5 * u("swing-speed")
    period1 = min(SWING_PERIODS, key=lambda p_: abs(4.0 * main / p_ - want))
    swings = [(round(main, 2), period1, round(phase1, 4))]

    # 셋 중 하나 — 호의 한가운데서 방향을 트는 느린 두 번째 성분(자유로운 배회)
    if u("wander") < 0.34:
        drift = max(0.8, amp_budget * (0.22 + 0.18 * u("wander-amp")))
        swings.append((round(drift, 2), _pick((20.0, 30.0, 60.0), u("wander-period")),
                       round(u("wander-phase"), 4)))

    if u("flutter") < 0.5:
        amp2 = 0.6 + 1.4 * u("flutter-amp")
        period2 = _pick(FLUTTER_PERIODS, u("flutter-period"))
        swings.append((round(amp2, 2), period2, round(u("flutter-phase"), 4)))

    return Member(
        name=name, role="fidget" if main < 4.0 else "pace", angle0=angle0, speed=0.0,
        swings=tuple(swings),
        r0=r0, ra=r_amp,
        wr=wr, rp=rp,
        hop_amp=hop_amp, hop_rate=hop_rate, hop_phase=hop_phase, hop_kind=hop_kind,
        hop_rate2=hop_rate2, hop_phase2=hop_phase2,
        tilt_amp=tilt, tilt_rate=tilt_rate, tilt_phase=tilt_phase,
    )


def herd_members() -> list[list[Member]]:
    """무리별 Member 목록 — 로밍이 앞(뒤에 그려짐), 산책·꼼지락이 뒤."""
    out = []
    for h, herd in enumerate(herds()):
        angles = stage_slots(herd)
        n = len(herd)
        roamers: list[int] = []
        for frac in ROAM_FRACTIONS:
            base = int(round(n * frac)) % n
            group = [i for i in range(base - 2, base + 3) if 0 <= i < n and i not in roamers]
            roamers.append(min(group, key=lambda i: ink_width(herd[i])))
        roamers.sort()
        roamers = set(roamers)
        budgets = slot_clearance(herd)
        members: list[Member] = []
        for k, slot in enumerate(sorted(roamers)):
            name = herd[slot]
            members.append(make_member(name, "roam", angles[slot], ROAM_SPEEDS[h][k % 2]))
        for slot, name in enumerate(herd):
            if slot in roamers:
                continue
            budget = max(1.2, (budgets[slot] - 2.0) * 0.72) * 180.0 / (math.pi * ORBIT_R_MEAN)
            members.append(make_member(name, "pace", angles[slot], amp_budget=budget))
        out.append(members)
    return out


_MEMBERS: list[list[Member]] | None = None


def members() -> list[list[Member]]:
    global _MEMBERS
    if _MEMBERS is None:
        _MEMBERS = herd_members()
    return _MEMBERS


def member_of(name: str) -> Member:
    for group in members():
        for m in group:
            if m.name == name:
                return m
    raise KeyError(name)


# ------------------------------------------------------------------ XML 조립
def member_xml(m: Member, indent: str) -> str:
    ang = m.expr_angle()
    radius = m.expr_radius()
    scale = f"(({m.expr_vx()}) &gt; 0 ? -1.0 : 1.0)"
    parts = [
        f'{indent}<!-- {m.describe()} -->\n',
        f'{indent}<PartAnimatedImage x="{_num(BOX)}" y="{_num(BOX)}" '
        f'width="{SPRITE}" height="{SPRITE}" name="poke_{m.name}">\n',
        f'{indent}  <AnimationController play="ON_VISIBLE" repeat="TRUE"/>\n',
        f'{indent}  <SequenceImages frameRate="4">\n',
        f'{indent}    <Image resource="spr_{m.name}_0"/>\n',
        f'{indent}    <Image resource="spr_{m.name}_1"/>\n',
        f'{indent}  </SequenceImages>\n',
        f'{indent}  <Transform target="x" value="{_num(BOX)} + ({radius}) * sin(rad({ang}))"/>\n',
        f'{indent}  <Transform target="y" value="{_num(BOX)} - ({radius}) * cos(rad({ang})) '
        f'- ({m.expr_hop()})"/>\n',
        f'{indent}  <Transform target="scaleX" value="{scale}"/>\n',
    ]
    if m.tilt_amp:
        parts.append(f'{indent}  <Transform target="angle" value="{m.expr_tilt()}"/>\n')
    parts.append(f'{indent}</PartAnimatedImage>\n')
    return "".join(parts)


def stage_block() -> str:
    sizes = "·".join(str(s) for s in HERD_SIZES)
    lines = [
        f"      <!-- 시간대별 무리 교대 — {HERD_SECONDS}초마다 다음 무리, "
        f"{HERD_SECONDS * HERD_COUNT}초에 한 바퀴.\n"
        f"           {len(species())}종이 {sizes}마리 {HERD_COUNT}무리로 나뉜다.\n"
        f"           한 마리마다 속도·방향·호·반지름 파동·홉 리듬이 다르다 "
        f"(자유 왕복 {R_INNER:g}~{R_OUTER:g}px · 로밍 2마리 · 2.3.0 84px). -->\n"
        "      <Condition>\n"
        "        <Expressions>\n"
    ]
    for i in range(HERD_COUNT):
        lines.append(
            f'          <Expression name="herd_{i}"><![CDATA[floor(([MINUTE] * 60 + [SECOND]) / '
            f"{HERD_SECONDS}) % {HERD_COUNT} == {i}]]></Expression>\n"
        )
    lines.append("        </Expressions>\n")
    for h, group in enumerate(members()):
        lines.append(f'        <Compare expression="herd_{h}">\n')
        lines.append(f'          <Group name="herd_{h}" x="0" y="0" '
                     f'width="{_num(SIDE)}" height="{_num(SIDE)}">\n')
        for m in group:
            lines.append(member_xml(m, "            "))
        lines.append("          </Group>\n        </Compare>\n")
    lines.append("      </Condition>\n")
    return "".join(lines)


# ------------------------------------------------------------ 미리보기용 좌표
def stage_positions(seconds_in_hour: float) -> list[tuple[str, float, float, int, float]]:
    """미리보기가 같은 자리를 그릴 수 있게 시간 → (종, 중심x, 중심y, scaleX, 각도)."""
    group = members()[herd_of(seconds_in_hour)]
    out = []
    for m in group:
        cx, cy = m.position(seconds_in_hour)
        out.append((m.name, cx, cy, m.facing(seconds_in_hour), m.tilt(seconds_in_hour)))
    return out


# ------------------------------------------------------------ 시간 숫자 5칸
def _digit_width_expr(digit_expr: str) -> str:
    """자리 값 → 글리프 폭(px). 1·2 만 눈에 띄게 다르고 나머지는 48/97 상자 폭."""
    return (
        f"({digit_expr} == 1 ? {_num(DIGIT_PX[1])} : "
        f"({digit_expr} == 2 ? {_num(DIGIT_PX[2])} : {_num(DEFAULT_DIGIT_PX)}))"
    )


# ------------------------------------------------- 12시간제 / 24시간제 (꾸미기)
# 기본은 12시간제 — 1~12시에 앞자리 0 없이 `8:32`, 오른쪽 위에 작은 AM/PM.
# 꾸미기에서 '24시간제'를 켜면 지금까지처럼 00~23 두 자리.
# hourFormat(DigitalClock)은 리터럴 enum 이라 식을 못 쓰므로 AOD 는 조건으로 두 벌을 가른다.
H12 = "[HOUR_1_12]"
H24 = "[HOUR_0_23]"
HOUR24_ON = "[CONFIGURATION.hour24] == &quot;TRUE&quot;"


def _mode(twenty_four: str, twelve: str) -> str:
    """'24시간제'가 켜지면 앞의 식, 기본(12시간제)이면 뒤의 식."""
    return f"({HOUR24_ON} ? {twenty_four} : {twelve})"


def hour_digits() -> tuple[str, str]:
    """(시 십의 자리, 시 일의 자리) 값 식 — 12시간제는 [HOUR_1_12] 기준."""
    return _mode(f"floor({H24} / 10)", "1"), _mode(f"{H24} % 10", f"{H12} % 10")


def hour_tens_width() -> str:
    """시 십의 자리가 차지하는 폭 — 12시간제 1~9시에는 0(자리를 비운다)."""
    return _mode(_digit_width_expr(f"floor({H24} / 10)"),
                 f"({H12} >= 10 ? {_num(DIGIT_PX[1])} : 0)")


def hour_tens_alpha() -> str:
    """시 십의 자리를 보일지 — 12시간제 1~9시에는 0(앞자리 0 생략).

    WFF 의 alpha 는 0(투명)~255(불투명) 단위다 — 0/1 이 아니다.
    """
    return _mode("255", f"({H12} >= 10 ? 255 : 0)")


def time_width() -> str:
    """시간 다섯 칸의 합성 폭 식(px) — 가운데 정렬과 AM/PM 자리가 함께 쓴다."""
    _tens, units = hour_digits()
    return (f"({hour_tens_width()} + {_digit_width_expr('(' + units + ')')} + "
            f"{_num(COLON_PX)} + {_digit_width_expr('floor([MINUTE] / 10)')} + "
            f"{_digit_width_expr('[MINUTE] % 10')})")


# ------------------------------------------------------- 하단 정보(아이콘 + 숫자)
def glyph_width(ch: str, size: float) -> float:
    """drawable-nodpi 의 글리프 PNG 폭 → 화면 폭(px)."""
    from PIL import Image

    name = {
        ":": "glyph_colon_v0", ".": "glyph_dot_v0", "(": "glyph_lparen_v0",
        ")": "glyph_rparen_v0", "%": "glyph_pct_v0", "°": "glyph_deg_v0",
        "-": "glyph_minus_v0", ",": "glyph_comma_v0", " ": "glyph_space",
        "일": "glyph_wd_sun_v0", "월": "glyph_wd_mon_v0", "화": "glyph_wd_tue_v0",
        "수": "glyph_wd_wed_v0", "목": "glyph_wd_thu_v0", "금": "glyph_wd_fri_v0",
        "토": "glyph_wd_sat_v0",
    }.get(ch, f"glyph_{ch}_v0")
    im = Image.open(os.path.join(DRAWABLE, name + ".png"))
    return im.width * size / 97.0


def text_width(text: str, size: float) -> float:
    return sum(glyph_width(ch, size) for ch in text)


def text_ink_half(text: str, size: float) -> float:
    """글줄이 실제로 칠하는 잉크의 가운데에서 가장 먼 거리(px).

    글리프 PNG 좌우에는 획이 잘리지 않도록 3px 썩 여백이 있다 — 자리 계산은 그 여백까지
    포함한 폭을 쓰지만, "포켓몬이 글자를 침범했나" 는 눈에 보이는 잉크로 따져야 한다.
    """
    from PIL import Image

    total, left, right = 0.0, None, None
    for ch in text:
        im = Image.open(os.path.join(DRAWABLE, _glyph_resource(ch) + ".png")).convert("RGBA")
        box = im.getchannel("A").getbbox()
        if box:
            lx = total + box[0] * size / 97.0
            rx = total + box[2] * size / 97.0
            left = lx if left is None else min(left, lx)
            right = rx if right is None else max(right, rx)
        total += im.width * size / 97.0
    if left is None:
        return total / 2
    center = total / 2
    return max(center - left, right - center)


def _glyph_resource(ch: str) -> str:
    return {
        ":": "glyph_colon_v0", ".": "glyph_dot_v0", ",": "glyph_comma_v0",
        "%": "glyph_pct_v0", "°": "glyph_deg_v0", "-": "glyph_minus_v0",
        "(": "glyph_lparen_v0", ")": "glyph_rparen_v0", " ": "glyph_space",
        "일": "glyph_wd_sun_v0", "월": "glyph_wd_mon_v0", "화": "glyph_wd_tue_v0",
        "수": "glyph_wd_wed_v0", "목": "glyph_wd_thu_v0", "금": "glyph_wd_fri_v0",
        "토": "glyph_wd_sat_v0",
    }.get(ch, f"glyph_{ch}_v0")


def status_layout() -> dict:
    """날씨 줄(해·온도·배터리·잔량)의 x 좌표 — 가운데 225 에 맞춘다."""
    sun_w, sun_h = ICON_SUN
    bat_w, bat_h = ICON_BATTERY
    full = sun_w + ICON_GAP + TEMP_BOX + ICON_ROW_GAP + bat_w + ICON_GAP + BATT_BOX
    only = bat_w + ICON_GAP + BATT_BOX
    x = C - full / 2
    out = {
        "sun": (round(x), round(INFO_Y + (INFO_SIZE - sun_h) / 2)),
        "temp": (round(x + sun_w + ICON_GAP), TEMP_BOX),
        "battery": (round(x + sun_w + ICON_GAP + TEMP_BOX + ICON_ROW_GAP),
                    round(INFO_Y + (INFO_SIZE - bat_h) / 2)),
        "batt_text": (round(x + sun_w + ICON_GAP + TEMP_BOX + ICON_ROW_GAP + bat_w + ICON_GAP),
                      BATT_BOX),
        "only_x": round(C - only / 2),
        "only_battery_y": round(INFO_Y + (INFO_SIZE - bat_h) / 2),
        "full_width": full,
        "only_width": only,
    }
    return out


def steps_layout() -> dict:
    """걸음수 줄(발도장 + 숫자)의 x 좌표."""
    paw_w, paw_h = ICON_PAW
    total = paw_w + ICON_GAP + STEPS_BOX
    x = C - total / 2
    return {
        "paw": (round(x), round(STEPS_Y + (INFO_SIZE - paw_h) / 2)),
        "text": (round(x + paw_w + ICON_GAP), STEPS_BOX),
        "width": total,
    }


def _text_part(x, y, w, h, template, color, indent) -> str:
    """PartText 한 벌 — 가운데 정렬, BitmapFont size=h(글자 상자 높이와 같다)."""
    return (f'{indent}<PartText x="{int(round(x))}" y="{int(round(y))}" width="{w}" height="{h}">\n'
            f'{indent}  <Text align="CENTER">\n'
            f'{indent}    <BitmapFont family="crayon" size="{h}" color="{color}">\n'
            f'{indent}      <Template>{template}</Template>\n'
            f'{indent}    </BitmapFont>\n'
            f'{indent}  </Text>\n'
            f'{indent}</PartText>\n')


def _ring_text(x, y, w, h, template, color, indent, ring=INFO_SHADOW) -> str:
    """글자 하나를 진초록 테두리(네 방향) + 본 글자로 — 밝은 잔디에서도 또렷하게."""
    out = [_text_part(x + dx * ring, y + dy * ring, w, h, template, SHADOW_COLOR, indent)
           for dx, dy in SHADOW_RING]
    out.append(_text_part(x, y, w, h, template, color, indent))
    return "".join(out)


def _ring_icon(res, x, y, w, h, indent, ring=INFO_SHADOW) -> str:
    """픽셀 아이콘도 같은 테두리 — 진초록 실루엣을 네 방향으로 한 번씩 깐다."""
    out = [f'{indent}<PartImage x="{x + dx * ring}" y="{y + dy * ring}" width="{w}" height="{h}" '
           f'tintColor="{SHADOW_COLOR}"><Image resource="{res}"/></PartImage>\n'
           for dx, dy in SHADOW_RING]
    out.append(f'{indent}<PartImage x="{x}" y="{y}" width="{w}" height="{h}">'
               f'<Image resource="{res}"/></PartImage>\n')
    return "".join(out)


def info_row_block() -> str:
    """날씨·배터리 줄과 걸음수 줄 — 작은 픽셀 아이콘 + 숫자.

    줄마다 아이콘과 숫자 상자를 통째로 가운데 정렬해 두어, 온도가 -12° 가 되거나
    잔량이 100% 가 되어도 좌우가 비슷하게 남는다.
    흰·파스텔 글자는 밝은 잔디 위에서 묻히기 쉬워, 숫자·아이콘마다 같은 것을 진초록으로
    INFO_SHADOW px 네 방향에 깔아 테두리처럼 쓴다(다크 다이얼에서는 거의 안 보인다).
    """
    st, sp = status_layout(), steps_layout()
    sun_w, sun_h = ICON_SUN
    bat_w, bat_h = ICON_BATTERY
    paw_w, paw_h = ICON_PAW
    temp_color = "#ffe8dcc0"
    temp_tpl = '%s°<Parameter expression=\'numberFormat("#", [WEATHER.TEMPERATURE])\'/>'
    batt_tpl = '%s%%<Parameter expression=\'numberFormat("#", [BATTERY_PERCENT])\'/>'
    steps_tpl = '%s<Parameter expression=\'numberFormat("#,###", [STEP_COUNT])\'/>'
    body = "          "
    out = []
    out.append("      <Condition>\n")
    out.append("        <Expressions>\n")
    out.append('          <Expression name="weather_ready"><![CDATA[[WEATHER.IS_AVAILABLE]]]></Expression>\n')
    out.append("        </Expressions>\n")
    out.append('        <Compare expression="weather_ready">\n')
    out.append(_ring_icon("icon_sun_v0", st["sun"][0], st["sun"][1], sun_w, sun_h, body))
    out.append(_ring_text(st["temp"][0], INFO_Y, TEMP_BOX, INFO_SIZE, temp_tpl, temp_color, body))
    out.append(_ring_icon("icon_battery_v0", st["battery"][0], st["battery"][1], bat_w, bat_h, body))
    out.append(_ring_text(st["batt_text"][0], INFO_Y, BATT_BOX, INFO_SIZE, batt_tpl, temp_color, body))
    out.append("        </Compare>\n")
    out.append("        <Default>\n")
    out.append(_ring_icon("icon_battery_v0", st["only_x"], st["battery"][1], bat_w, bat_h, body))
    out.append(_ring_text(st["only_x"] + bat_w + ICON_GAP, INFO_Y, BATT_BOX, INFO_SIZE,
                          batt_tpl, temp_color, body))
    out.append("        </Default>\n")
    out.append("      </Condition>\n")
    out.append(_ring_icon("icon_paw_v0", sp["paw"][0], sp["paw"][1], paw_w, paw_h, "      "))
    out.append(_ring_text(sp["text"][0], STEPS_Y, STEPS_BOX, INFO_SIZE, steps_tpl,
                          temp_color, "      "))
    return "".join(out)


def date_row_block() -> str:
    """날짜·요일 `12.10 (목)` — [DAY_OF_WEEK](1=일 … 7=토) 일곱 갈래 Condition.

    기기 언어에 따라 "목"·"목요일"·"Thu" 로 달라지는 [DAY_OF_WEEK_S] 대신 숫자로 갈라
    우리 크레파스 글리프만 쓴다. 갈래마다 진초록 테두리를 먼저 깔고 본 글자를 얹는다.
    """
    days = [("1", "일"), ("2", "월"), ("3", "화"), ("4", "수"), ("5", "목"), ("6", "금"), ("7", "토")]
    out = ["      <Condition>\n", "        <Expressions>\n"]
    for num, _ in days:
        out.append(f'          <Expression name="wd_{num}"><![CDATA[[DAY_OF_WEEK] == {num}]]></Expression>\n')
    out.append("        </Expressions>\n")
    for num, ch in days:
        tpl = (f'%s.%s ({ch})<Parameter expression="[MONTH]"/>'
               f'<Parameter expression="[DAY]"/>')
        out.append(f'        <Compare expression="wd_{num}">\n')
        out.append(_ring_text(0, 122, 450, DATE_SIZE, tpl, DATE_COLOR, "          "))
        out.append("        </Compare>\n")
    out.append("      </Condition>\n")
    return "".join(out)


def text_rects() -> list[tuple[str, float, float, float, float]]:
    """가운데 글자가 차지하는 네모들 (이름, 왼쪽, 위, 폭, 높이) — 무대 겹침 검사용.

    시간은 가장 넓은 조합(네 자리 모두 넓은 글리프)으로 잡아 두고, 오전/오후 배지는
    그 오른쪽 끝에서 시작하는 자리로 계산한다 — 어떤 시각에도 안전해야 한다.
    """
    st, sp = status_layout(), steps_layout()
    date_half = text_ink_half("12.10 (목)", DATE_SIZE) + 1
    time_half = text_ink_half("00:00", TIME_SIZE) + 1
    date_top = DATE_BASELINE - 84 * DATE_SIZE / 97 - 1
    widest = max(DIGIT_PX.values()) * 4 + COLON_PX      # 24시간제 네 자리 기준
    return [
        ("date", C - date_half, date_top, date_half * 2, DATE_SIZE),
        ("time", C - time_half, TIME_Y, time_half * 2, TIME_SIZE),
        ("ampm", C + widest / 2 + AMPM_GAP, AMPM_Y, AMPM_BOX, AMPM_SIZE),
        ("status", C - st["full_width"] / 2, INFO_Y, st["full_width"], INFO_SIZE),
        ("steps", C - sp["width"] / 2, STEPS_Y, sp["width"], INFO_SIZE),
    ]


# 오전/오후 배지 — 시간 오른쪽 위에 작게 붙는다(`8:32 PM`)
AMPM_SIZE = 38
AMPM_BOX = 92
AMPM_Y = 172
AMPM_GAP = 8
# 배지는 잔디·포켓몬 위에서도 읽혀야 한다 — 작은 글씨라 테두리를 시간 숫자와 같은 3px 로 두되,
# 더 진하고 불투명한 진초록(#e6103312)으로 깔아 밝은 풀밭과 알록달록한 포켓몬 위에서도 또렷하게.
AMPM_SHADOW = 3
AMPM_INK = "#e6103312"
AMPM_COLOR = "#fff7eccc"     # 날짜와 같은 크림색


def _ampm_part(name: str, tint: str, ox: int, oy: int) -> str:
    """오전·오후 배지 한 벌 — 시간 마지막 자리(분 일)와 같은 흔들림으로 함께 꾸물거린다."""
    ax, ay, aa, fx, fy, ph = WOBBLE[4]
    wob_x = f" + {_num(ax)} * sin(rad({_num(fx)} * [SECOND_MILLISECOND] + {_num(ph)}))"
    wob_y = f" + {_num(ay)} * sin(rad({_num(fy)} * [SECOND_MILLISECOND] + {_num(ph + 33)}))"
    sign = "" if aa >= 0 else "-"
    wob_a = (f"{sign}{_num(abs(aa))} * sin(rad({_num(fx + 18)} * [SECOND_MILLISECOND]"
             f" + {_num(ph + 11)}))")
    dx = f" - {abs(ox)}" if ox < 0 else (f" + {ox}" if ox else "")
    dy = f" - {abs(oy)}" if oy < 0 else (f" + {oy}" if oy else "")
    alpha = _mode("0", "255")   # 24시간제에서는 오전/오후를 감춘다 (alpha 는 0~255)
    return (
        f'      <PartText x="0" y="{AMPM_Y}" width="{AMPM_BOX}" height="{AMPM_SIZE}" '
        f'name="{name}" tintColor="{tint}">\n'
        f'        <Text align="START">\n'
        f'          <BitmapFont family="crayon" size="{AMPM_SIZE}" color="#ffffffff">\n'
        f"            <Template>%s<Parameter expression='[AMPM_STRING]'/></Template>\n"
        f'          </BitmapFont>\n'
        f'        </Text>\n'
        f'        <Transform target="x" value="({C:g} + {time_width()} / 2 + {AMPM_GAP})'
        f'{wob_x}{dx}"/>\n'
        f'        <Transform target="y" value="{AMPM_Y}{wob_y}{dy}"/>\n'
        f'        <Transform target="angle" value="{wob_a}"/>\n'
        f'        <Transform target="alpha" value="{alpha}"/>\n'
        f'      </PartText>\n'
    )


def time_digits_block(shadow: bool = False) -> str:
    """시·분 네 자리 + 콜론 + 오른쪽 위 오전/오후 배지.

    shadow=True 면 같은 글자를 진초록으로 TIME_SHADOW px 네 방향에 한 번씩 찍어
    테두리로 쓴다 — 밝은 잔디 배경에서도 파스텔 숫자가 또렷하게 읽힌다.
    그림자 파트는 이름만 `shadow0_digit_h1` 처럼 다르고 식·좌표는 본 글자와 똑같으며,
    같은 흔들림 식을 쓰므로 글자가 꾸물거려도 테두리가 같이 움직인다.

    12시간제(기본)는 1~9시에 시 십의 자리를 숨기고(alpha 0), 그만큼 폭을 0 으로 쳐서
    `8:32` 세 글자 + 콜론만으로 가운데 정렬한다. 10~12시는 `12:35` 처럼 네 글자 가운데 정렬.
    24시간제는 지금까지처럼 `08:32` 두 자리다.
    """
    tens, units = hour_digits()
    # 자리별 폭 — w[0] 시 십(12시간제 1~9시에는 0), w[1] 시 일, w[2] 분 십, w[3] 분 일
    w = [
        hour_tens_width(),
        _digit_width_expr(f"({units})"),
        _digit_width_expr("floor([MINUTE] / 10)"),
        _digit_width_expr("[MINUTE] % 10"),
    ]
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
    values = [tens, units, ":", "floor([MINUTE] / 10)", "[MINUTE] % 10"]
    comments = ["시 십의 자리 — 코랄 (12시간제 1~9시에는 숨김)", "시 일의 자리 — 하늘",
                "콜론 — 연보라", "분 십의 자리 — 노랑", "분 일의 자리 — 민트"]

    def part(k: int, name: str, tint: str, ox: int, oy: int) -> str:
        ax, ay, aa, fx, fy, ph = WOBBLE[k]
        wob_x = f" + {_num(ax)} * sin(rad({_num(fx)} * [SECOND_MILLISECOND] + {_num(ph)}))"
        wob_y = f" + {_num(ay)} * sin(rad({_num(fy)} * [SECOND_MILLISECOND] + {_num(ph + 33)}))"
        sign = "" if aa >= 0 else "-"
        wob_a = (f"{sign}{_num(abs(aa))} * sin(rad({_num(fx + 18)} * [SECOND_MILLISECOND]"
                 f" + {_num(ph + 11)}))")
        dx = f" - {abs(ox)}" if ox < 0 else (f" + {ox}" if ox else "")
        dy = f" - {abs(oy)}" if oy < 0 else (f" + {oy}" if oy else "")
        alpha = ""
        if k == 0:
            # 12시간제 1~9시 — 시 십의 자리(과 그 테두리)를 통째로 감춘다
            alpha = f'\n        <Transform target="alpha" value="{hour_tens_alpha()}"/>'
        if values[k] == ":":
            # Template 은 Parameter 가 하나는 있어야 해서(XSD), 콜론은 글리프 그림을 그대로
            # 놓고 tintColor 로 색을 준다. renderMode="MASK" 는 쓰지 않는다 — 기기에서
            # 알파 마스크로만 쓰여 아무것도 그려지지 않는다(2.2 실기기 버그).
            return (f'      <PartImage x="0" y="{TIME_Y}" width="{round(COLON_PX)}" '
                    f'height="{TIME_SIZE}" name="{name}" tintColor="{tint}">\n'
                    f'        <Image resource="glyph_colon_v0"/>\n'
                    f'        <Transform target="x" value="({centers[k]}) - {COLON_PX / 2:g}'
                    f'{wob_x}{dx}"/>\n'
                    f'        <Transform target="y" value="{TIME_Y}{wob_y}{dy}"/>\n'
                    f'        <Transform target="angle" value="{wob_a}"/>\n'
                    f'      </PartImage>\n')
        # 색은 바깥 <PartText tintColor="..."> 로 준다.
        # <BitmapFont color="[CONFIGURATION…]"> 는 WFF v2 기기에서 지원되지 않아(v4부터)
        # 투명하게 그려져 시간이 통째로 사라진다 — 그래서 안쪽은 리터럴 흰색만 둔다.
        return (f'      <PartText x="0" y="{TIME_Y}" width="{DIGIT_BOX_W}" height="{TIME_SIZE}" '
                f'name="{name}" tintColor="{tint}">\n'
                f'        <Text align="CENTER">\n'
                f'          <BitmapFont family="crayon" size="{TIME_SIZE}" color="#ffffffff">\n'
                f"            <Template>%s<Parameter expression='numberFormat(\"#\", {values[k]})'/></Template>\n"
                f'          </BitmapFont>\n'
                f'        </Text>\n'
                f'        <Transform target="x" value="({centers[k]}) - {DIGIT_BOX_W / 2:g}'
                f'{wob_x}{dx}"/>\n'
                f'        <Transform target="y" value="{TIME_Y}{wob_y}{dy}"/>\n'
                f'        <Transform target="angle" value="{wob_a}"/>{alpha}\n'
                f'      </PartText>\n')

    out = []
    if shadow:
        for i, (rx, ry) in enumerate(SHADOW_RING):
            for k in range(5):
                out.append(part(k, f"shadow{i}_{names[k]}", SHADOW_COLOR,
                                rx * TIME_SHADOW, ry * TIME_SHADOW))
            out.append(_ampm_part(f"shadow{i}_ampm", AMPM_INK,
                                  rx * AMPM_SHADOW, ry * AMPM_SHADOW))
        return "".join(out)
    for k in range(5):
        out.append(f"      <!-- {comments[k]} -->\n")
        out.append(part(k, names[k], TIME_COLORS[k], 0, 0))
    out.append("      <!-- 오전/오후 — 12시간제일 때만 (24시간제에서는 alpha 0) -->\n")
    out.append(_ampm_part("ampm", AMPM_COLOR, 0, 0))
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
    stage, digits, shadow = stage_block(), time_digits_block(), time_digits_block(shadow=True)
    info, date = info_row_block(), date_row_block()
    if "--check" in argv:
        print("무리:", [len(h) for h in herds()])
        print("stage", len(stage), "bytes / digits", len(digits), "bytes / info", len(info), "bytes")
        for h, group in enumerate(members()):
            roles = {r: sum(1 for m in group if m.role == r) for r in ("roam", "pace", "fidget")}
            print(f"  herd {h}: {roles}")
        return 0
    text = _replace_block(text, "pokemon_stage", stage)
    text = _replace_block(text, "date_row", date)
    text = _replace_block(text, "time_shadow", shadow)
    text = _replace_block(text, "time_digits", digits)
    text = _replace_block(text, "info_row", info)
    open(WATCHFACE, "w", encoding="utf-8").write(text)
    print("watchface.xml 갱신:", [len(h) for h in herds()])
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
