#!/usr/bin/env python3
"""watchface.xml 의 포켓몬 무대를 실제 식 그대로 계산해 검사한다.

`tools/wff_gen.py` 가 만든 x·y·scaleX 문자열을 **WFF 산술식 파서**로 읽어 시간을 흘려 보내며
다음을 확인한다. 미리보기 그림이 아니라 기기에서 평가될 그 식을 그대로 계산하는 것이 요점이다.

  1) 반지름이 125~173 (지시 하한·상한) 안에 있고 원형 가장자리(225)를 넘지 않는가 —
     상한은 스프라이트 상자(84px)까지 따져 R + 42 <= 215 (R <= 173) 를 본다
  2) 스프라이트 잉크가 중앙 글자와 얼마나 가까이 오는가 (참고 — 2.2+ 는 숫자 코앞까지
     들어오는 것을 허용하고, 글자는 앞 레이어라 가려지지 않는다)
  3) 60초·분·시 경계에서 순간이동하지 않는가 (연속성)
  4) scaleX 가 실제 진행 방향(dx/dt 부호)과 맞는가 — 그림은 왼쪽을 보므로 오른쪽 진행이 −1
  5) 이웃과 잉크가 겹치는 시간 (참고 통계)

무대 움직임은 60초 주기(모든 주파수가 6°/s 의 배수, 모든 주기·홉이 60의 약수)이고 무리 교대가
20초라, 서로 다른 장면은 240초 안에 모두 나온다 → 0~240초를 훑는다.

사용: python3 tools/wff_check.py
종료 코드 1 이면 위반이 있다.
"""
from __future__ import annotations

import math
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WATCHFACE = os.path.join(ROOT, "app", "src", "main", "res", "raw", "watchface.xml")
DRAWABLE = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")

import wff_gen as GEN  # noqa: E402 — 무대 기하·글자 자리는 생성기와 같은 값을 쓴다

C = GEN.C
HALF = GEN.HALF               # 42 — 84px 스프라이트 상자의 반지름
SAFE_MIN, SAFE_MAX = GEN.SAFE_MIN, GEN.SAFE_MAX      # 지시 밴드 126~183
HARD_MIN, HARD_MAX = SAFE_MIN - 3.0, SAFE_MAX + 0.5    # 검사 허용 범위 (홉 ±2.5px 포함 실측)
# 2.3.0 — 16마리씩 여섯 무리가 126~183px 를 쓰므로 상자(84px) 모서리는 원(225)에 닿는다.
# 그 모서리는 투명하므로, 가장자리는 **잉크 네모**로 잰다(원 밖으로 나간 잉크가 없어야 한다).
EDGE_PAD = GEN.EDGE_PAD                               # 원형 가장자리에서 잉크까지 최소 여유
STEP = 0.1                   # 검사 시간 간격(초)


# ------------------------------------------------------------------ 식 파서
class ExprError(Exception):
    pass


_TOKEN = re.compile(r"""
      \s+
    | (?P<num>\d+\.\d*|\.\d+|\d+)
    | (?P<src>\[[A-Z_0-9.]+\])
    | (?P<name>[A-Za-z_][A-Za-z_0-9]*)
    | (?P<op><=|>=|==|!=|&&|\|\||[+\-*/%()?:,<>!])
""", re.X)


def tokenize(text: str):
    text = (text.replace("&gt;", ">").replace("&lt;", "<").replace("&amp;", "&")
            .replace("&quot;", '"').replace("&apos;", "'"))
    out, pos = [], 0
    while pos < len(text):
        m = _TOKEN.match(text, pos)
        if not m:
            raise ExprError(f"해석할 수 없는 문자: {text[pos:pos + 12]!r}")
        pos = m.end()
        if m.lastgroup:
            out.append((m.lastgroup, m.group()))
    return out


FUNCS = {
    "sin": (1, math.sin), "cos": (1, math.cos), "tan": (1, math.tan),
    "asin": (1, math.asin), "acos": (1, math.acos), "atan": (1, math.atan),
    "abs": (1, abs), "floor": (1, math.floor), "ceil": (1, math.ceil),
    "fract": (1, lambda x: x - math.floor(x)),
    "round": (1, round), "sqrt": (1, math.sqrt), "pow": (2, math.pow),
    "rad": (1, math.radians), "deg": (1, math.degrees),
    "clamp": (3, lambda x, lo, hi: max(lo, min(hi, x))),
    "min": (2, min), "max": (2, max),
}


class Parser:
    """WFF 산술식 부분집합 → 파이썬 클로저 (한 번만 파싱하고 여러 번 계산).

    숫자 · [DATA_SOURCE] · 함수 · + - * / % · 비교 · ?: 를 지원한다.
    """

    def __init__(self, text: str):
        self.tokens = tokenize(text)
        self.i = 0

    def peek(self):
        return self.tokens[self.i] if self.i < len(self.tokens) else (None, None)

    def take(self, value=None):
        kind, tok = self.peek()
        if tok is None or (value is not None and tok != value):
            raise ExprError(f"'{value}' 를 기대했다: {tok!r}")
        self.i += 1
        return tok

    def parse(self):
        fn = self.ternary()
        if self.i != len(self.tokens):
            raise ExprError(f"남은 토큰: {self.tokens[self.i:]}")
        return fn

    def ternary(self):
        cond = self.logical()
        if self.peek()[1] == "?":
            self.take("?")
            a = self.ternary()
            self.take(":")
            b = self.ternary()
            return lambda t, m: (a(t, m) if cond(t, m) else b(t, m))
        return cond

    def logical(self):
        left = self.compare()
        while self.peek()[1] in ("&&", "||"):
            op = self.take()
            right = self.compare()
            if op == "&&":
                left = (lambda l, r: lambda t, m: bool(l(t, m)) and bool(r(t, m)))(left, right)
            else:
                left = (lambda l, r: lambda t, m: bool(l(t, m)) or bool(r(t, m)))(left, right)
        return left

    def compare(self):
        left = self.additive()
        kind, tok = self.peek()
        if tok in ("<", "<=", ">", ">=", "==", "!="):
            self.take()
            right = self.additive()
            ops = {
                "<": lambda a, b: a < b, "<=": lambda a, b: a <= b,
                ">": lambda a, b: a > b, ">=": lambda a, b: a >= b,
                "==": lambda a, b: a == b, "!=": lambda a, b: a != b,
            }
            op = ops[tok]
            return lambda t, m, l=left, r=right, o=op: o(l(t, m), r(t, m))
        return left

    def additive(self):
        value = self.multiplicative()
        while self.peek()[1] in ("+", "-"):
            op = self.take()
            rhs = self.multiplicative()
            if op == "+":
                value = (lambda l, r: lambda t, m: l(t, m) + r(t, m))(value, rhs)
            else:
                value = (lambda l, r: lambda t, m: l(t, m) - r(t, m))(value, rhs)
        return value

    def multiplicative(self):
        value = self.unary()
        while self.peek()[1] in ("*", "/", "%"):
            op = self.take()
            rhs = self.unary()
            if op == "*":
                value = (lambda l, r: lambda t, m: l(t, m) * r(t, m))(value, rhs)
            elif op == "/":
                value = (lambda l, r: lambda t, m: l(t, m) / r(t, m) if r(t, m) else 0.0)(value, rhs)
            else:
                value = (lambda l, r: lambda t, m: math.fmod(l(t, m), r(t, m)))(value, rhs)
        return value

    def unary(self):
        if self.peek()[1] in ("-", "+", "!"):
            op = self.take()
            value = self.unary()
            if op == "-":
                return lambda t, m: -value(t, m)
            if op == "!":
                return lambda t, m: not value(t, m)
            return value
        return self.atom()

    def atom(self):
        kind, tok = self.peek()
        if kind == "num":
            self.take()
            number = float(tok)
            return lambda t, m: number
        if kind == "src":
            self.take()
            if tok == "[SECOND_MILLISECOND]":
                return lambda t, m: t
            if tok == "[MINUTE]":
                return lambda t, m: float(m)
            raise ExprError(f"이 검사기가 모르는 데이터 소스: {tok}")
        if kind == "name":
            self.take()
            if self.peek()[1] != "(":
                raise ExprError(f"모르는 이름: {tok}")
            if tok not in FUNCS:
                raise ExprError(f"모르는 함수: {tok}")
            arity, fn = FUNCS[tok]
            self.take("(")
            args = [self.ternary()]
            while self.peek()[1] == ",":
                self.take(",")
                args.append(self.ternary())
            self.take(")")
            if len(args) != arity:
                raise ExprError(f"{tok} 인자 {len(args)}개 (기대 {arity})")
            if arity == 1:
                return lambda t, m: fn(args[0](t, m))
            if arity == 2:
                return lambda t, m: fn(args[0](t, m), args[1](t, m))
            return lambda t, m: fn(args[0](t, m), args[1](t, m), args[2](t, m))
        if tok == "(":
            self.take("(")
            value = self.ternary()
            self.take(")")
            return value
        raise ExprError(f"예상치 못한 토큰: {tok!r}")


def compile_expr(text: str):
    return Parser(text).parse()


# ------------------------------------------------------------------ 잉크 상자
_INK: dict[str, tuple[float, float, float, float]] = {}


def ink(name: str):
    """(좌, 위, 폭, 높이) — 스프라이트 상자 안에서의 잉크 경계."""
    if name not in _INK:
        from PIL import Image
        im = Image.open(os.path.join(DRAWABLE, f"spr_{name}_0.png")).convert("RGBA")
        left, top, right, bottom = im.getchannel("A").getbbox()
        s = GEN.SPRITE / im.width
        _INK[name] = (left * s, top * s, (right - left) * s, (bottom - top) * s)
    return _INK[name]


def ink_rect(x: float, y: float, name: str):
    dx, dy, w, h = ink(name)
    return x + dx, y + dy, w, h


def rect_gap(a, b) -> float:
    """두 네모의 여유(px) — 떨어져 있으면 >0, 겹치면 <0(겹친 깊이)."""
    dx = max(b[0] - (a[0] + a[2]), a[0] - (b[0] + b[2]))
    dy = max(b[1] - (a[1] + a[3]), a[1] - (b[1] + b[3]))
    if dx >= 0 or dy >= 0:
        return max(dx, 0.0) + max(dy, 0.0) if dx >= 0 and dy >= 0 else max(dx, dy)
    return max(dx, dy)


def overlap_area(a, b) -> float:
    w = min(a[0] + a[2], b[0] + b[2]) - max(a[0], b[0])
    h = min(a[1] + a[3], b[1] + b[3]) - max(a[1], b[1])
    return w * h if w > 0 and h > 0 else 0.0


# ------------------------------------------------------------- 시간 숫자 흔들림
_GINK: dict[tuple[str, float], tuple[float, float, float, float]] = {}


def glyph_ink(ch: str, size: float):
    """글리프 잉크 상자 (글자 상자 좌상단 기준) — size 로 키운 뒤의 값."""
    key = (ch, round(size, 2))
    if key not in _GINK:
        from PIL import Image
        name = "glyph_colon_v0" if ch == ":" else f"glyph_{ch}_v0"
        im = Image.open(os.path.join(DRAWABLE, name + ".png")).convert("RGBA")
        left, top, right, bottom = im.getchannel("A").getbbox()
        k = size / 97.0                     # 글리프 PNG 는 97 상자
        _GINK[key] = (left * k, top * k, (right - left) * k, (bottom - top) * k)
    return _GINK[key]


def check_time_wobble(problems: list[str]) -> tuple[float, str, float, str]:
    """시간 숫자가 위아래로 크게 흔들려도 날짜·하단 두 줄과 겹치지 않는가.

    2.2.3 에서 y 진폭을 1.6~2.4px → 11~12.6px 로 올렸다. 자리마다 WOBBLE 식 그대로
    0.05초 간격으로 60초를 흘려보내며 (기울기까지 넣은) 잉크 끝이 날짜 잉크 바닥과
    날씨·걸음수 줄 잉크 위에서 얼마나 떨어지는지 잰다. 0px 미만이면 겹친 것이다.
    """
    # 흔들리지 않는 이웃 — 날짜 한 줄, 하단 두 줄 (글자 상자 → 잉크 상자)
    rects = {name: (x, y, w, h) for name, x, y, w, h in GEN.text_rects()}
    def ink_box(name: str):
        x, y, w, h = rects[name]
        _, top, _, high = glyph_ink("8", h)      # 숫자 잉크는 상자 안 2/97~89/97
        return x, y + top, w, high

    date = ink_box("date")
    date_bottom = date[1] + date[3]
    info_top = min(ink_box("status")[1], ink_box("steps")[1])

    worst_up = (1e9, "", 0.0)       # (여유, 자리, 시각)
    worst_down = (1e9, "", 0.0)
    for k, (ax, ay, aa, fx, fy, ph) in enumerate(GEN.WOBBLE):
        if not (10.0 <= ay <= 13.0):
            problems.append(f"시간 {k}번 자리 y 진폭 {ay}px — 10~13px 밖이다")
        if ax > 1.5 or abs(aa) > 3.0:
            problems.append(f"시간 {k}번 자리 x·angle 이 너무 크다: {ax}px · {aa}°")
        # 그 자리에 올 수 있는 글리프 전부(깊은 0·3·9, 높은 3, 얇은 1 …)
        glyphs = ["0", "3", "9"] if k != 2 else [":"]
        for ch in glyphs:
            _, top, w, high = glyph_ink(ch, GEN.TIME_SIZE)
            for i in range(1200):                       # 60초 · 0.05초 간격
                t = i * 0.05
                dy = ay * math.sin(math.radians(fy * t + ph + 33))
                ang = aa * math.sin(math.radians((fx + 18) * t + ph + 11))
                a = math.radians(ang)
                drot = (w * abs(math.sin(a)) + high * abs(math.cos(a))) - high
                up = GEN.TIME_Y + top + dy - drot / 2 - date_bottom
                down = info_top - (GEN.TIME_Y + top + high + dy + drot / 2)
                if up < worst_up[0]:
                    worst_up = (up, f"{k}번 자리 {ch}", t)
                if down < worst_down[0]:
                    worst_down = (down, f"{k}번 자리 {ch}", t)
    if worst_up[0] < 0.0:
        problems.append(f"시간 숫자가 날짜와 겹친다: {worst_up[1]} @{worst_up[2]:.2f}s")
    if worst_down[0] < 0.0:
        problems.append(f"시간 숫자가 날씨·걸음수 줄과 겹친다: {worst_down[1]} @{worst_down[2]:.2f}s")
    return worst_up[0], worst_up[1], worst_down[0], worst_down[1]



# ------------------------------------------------------------------ 검사
def expected() -> tuple[int, tuple[int, ...]]:
    """wff_gen 이 만들 무리 수·무리 크기 (같은 저장소의 생성기 설정)."""
    import wff_gen

    return wff_gen.HERD_COUNT, tuple(wff_gen.HERD_SIZES)


def load_parts():
    tree = ET.parse(WATCHFACE)
    groups = {}
    for group in tree.iter("Group"):
        name = group.get("name") or ""
        if not name.startswith("herd_"):
            continue
        parts = []
        for part in group.findall("PartAnimatedImage"):
            tr = {t.get("target"): t.get("value") for t in part.findall("Transform")}
            parts.append({
                "xml": part.get("name"),
                "species": part.get("name")[len("poke_"):],
                "x": compile_expr(tr["x"]),
                "y": compile_expr(tr["y"]),
                "scale": compile_expr(tr["scaleX"]),
            })
        groups[int(name.split("_")[1])] = parts
    return groups


def clock(t: float):
    """실제 시각(초) → (분, 분 안의 초) — 식의 [MINUTE], [SECOND_MILLISECOND]."""
    minute = int(t // 60) % 60
    local = t - math.floor(t / 60) * 60
    return minute, min(local, 59.999)


def check() -> int:
    groups = load_parts()
    problems: list[str] = []
    count, sizes = expected()
    if sorted(groups) != list(range(count)):
        problems.append(f"무리 묶음이 {count}개가 아니다: {sorted(groups)}")
    got_sizes = tuple(len(groups[h]) for h in sorted(groups))
    if got_sizes != sizes:
        problems.append(f"무리 크기가 {sizes} 가 아니다: {got_sizes}")
    names = [p["xml"] for parts in groups.values() for p in parts]
    if len(set(names)) != len(GEN.species()):
        problems.append(f"포켓몬이 {len(GEN.species())}마리가 아니다: {len(set(names))}")

    max_radius = (0.0, "")
    min_radius = (1e9, "")
    max_ink_edge = (0.0, "")
    min_text_gap = (1e9, "", "")
    max_step = (0.0, "")

    # 가운데 글자가 차지하는 네모 — 생성기(wff_gen)와 같은 값. 시간은 가장 넓은 00:00 기준.
    texts = GEN.text_rects()

    # 0~240초를 훑는다 (움직임 60초 주기 × 무리 교대 20초 → 240초에 모든 장면)
    overlap = {h: {"touch": 0, "n": 0, "worst": 0.0, "longest": 0.0, "runs": {}}
               for h in groups}
    steps = int(round(240 / STEP))
    for k in range(steps):
        t = round(k * STEP, 4)
        minute, local = clock(t)
        for h, parts in groups.items():
            rects = []
            for p in parts:
                x, y = p["x"](local, minute), p["y"](local, minute)
                cx, cy = x + HALF, y + HALF
                r = math.hypot(cx - C, cy - C)
                if r > max_radius[0]:
                    max_radius = (r, f"{p['species']}@{t:.1f}s")
                if r < min_radius[0]:
                    min_radius = (r, f"{p['species']}@{t:.1f}s")
                if r < HARD_MIN or r > HARD_MAX:
                    problems.append(
                        f"반지름 {r:.2f}px 가 {HARD_MIN:g}~{HARD_MAX:g} 밖: {p['species']} @{t:.1f}s")
                rect = ink_rect(x, y, p["species"])
                # 상자 모서리가 아니라 잉크가 원 밖으로 나가는지 — 잉크 네모의 가장 먼 모서리
                far = max(math.hypot(px - C, py - C)
                          for px in (rect[0], rect[0] + rect[2])
                          for py in (rect[1], rect[1] + rect[3]))
                if far > max_ink_edge[0]:
                    max_ink_edge = (far, f"{p['species']}@{t:.1f}s")
                if far > C - EDGE_PAD + 0.01:
                    problems.append(
                        f"원형 가장자리 침범: {p['species']} @{t:.1f}s "
                        f"(잉크 {far:.1f} > {C - EDGE_PAD:g})")
                rects.append((p["species"], rect))
                for name, tx, ty, tw, th in texts:
                    # 2.2+ 는 글자 코앞까지 들어오는 것을 허용한다 — 침범은 문제가 아니라 참고값.
                    gap = rect_gap(rect, (tx, ty, tw, th))
                    if gap < min_text_gap[0]:
                        min_text_gap = (gap, p["species"], name)
                # 연속성 — 0.1초에 5px 넘게 튀면 순간이동
                x2 = p["x"](min(local + STEP, 59.999), minute)
                y2 = p["y"](min(local + STEP, 59.999), minute)
                jump = math.hypot(x2 - x, y2 - y)
                if jump > max_step[0]:
                    max_step = (jump, f"{p['species']}@{t:.1f}s")
                # 설계상 가장 빠른 로밍(18°/s, r≈158)도 0.1초에 5px 남짓 — 그 두 배를 넘으면 튄 것
                if jump > 12.0:
                    problems.append(f"순간이동 {jump:.1f}px: {p['species']} @{t:.1f}s")
            # 겹침 통계 — 한 쌍이 얼마나 오래 스치는지까지
            stat = overlap[h]
            stat["n"] += 1
            hit = False
            for i in range(len(rects)):
                for j in range(i + 1, len(rects)):
                    area = overlap_area(rects[i][1], rects[j][1])
                    key = (rects[i][0], rects[j][0])
                    if area > 40:
                        hit = True
                        stat["worst"] = max(stat["worst"], area)
                        prev = stat["runs"].get(key, (0.0, 0.0))
                        stat["runs"][key] = (prev[0] + STEP, max(prev[1], prev[0] + STEP))
                    else:
                        prev = stat["runs"].get(key)
                        if prev:
                            stat["runs"][key] = (0.0, prev[1])
            if hit:
                stat["touch"] += 1

    # scaleX ↔ dx/dt (조밀하게 따로 훑는다). 삼각파 꼭짓점에서는 도함수가 존재하지 않아
    # 한 샘플만 어긋난다 → 연속 3샘플 이상 어긋날 때만 문제로 센다.
    mismatches = 0
    streak: dict[str, int] = {}
    for k in range(0, int(round(60 / 0.02))):
        t = round(k * 0.02, 4)
        minute, local = clock(t)
        for parts in groups.values():
            for p in parts:
                eps = 0.002
                dx = (p["x"](min(local + eps, 59.999), minute)
                      - p["x"](max(local - eps, 0.0), minute))
                if abs(dx) < 1e-3:
                    continue
                want = -1.0 if dx > 0 else 1.0
                got = p["scale"](local, minute)
                if abs(got - want) > 1e-6:
                    streak[p['species']] = streak.get(p['species'], 0) + 1
                    if streak[p['species']] == 3:
                        mismatches += 1
                        if mismatches <= 5:
                            problems.append(
                                f"scaleX 불일치: {p['species']} @{t:.2f}s scale={got} dx={dx:.4f}")
                else:
                    streak[p['species']] = 0
    if mismatches > 5:
        problems.append(f"scaleX 불일치 {mismatches}건 (연속 3샘플 이상)")

    # 분·시 경계 연속성 — 59.999초와 다음 분 0초의 위치가 이어지는가
    for m in range(60):
        for parts in groups.values():
            for p in parts:
                a = p["x"](59.999, m)
                b = p["x"](0.0, (m + 1) % 60)
                if abs(a - b) > 3.0:
                    problems.append(f"분 경계에서 끊김: {p['species']} {m}분 {a:.1f}→{b:.1f}")

    print(f"반지름 {min_radius[0]:.2f}~{max_radius[0]:.2f}px "
          f"(최소 {min_radius[1]} · 최대 {max_radius[1]}) · "
          f"글자까지 최소 {min_text_gap[0]:.1f}px ({min_text_gap[1]} ↔ {min_text_gap[2]}) · "
          f"한 걸음 최대 {max_step[0]:.2f}px · 잉크 가장자리 여유 {C - max_ink_edge[0]:.1f}px"
          f" ({max_ink_edge[1]})")
    up, up_part, down, _ = check_time_wobble(problems)
    print(f"시간 숫자 흔들림 — 날짜까지 최소 {up:.1f}px · 날씨·걸음수 줄까지 최소 {down:.1f}px "
          f"(가장 좁은 순간: {up_part})")
    for h in sorted(overlap):
        s = overlap[h]
        longest = max((v[1] for v in s["runs"].values()), default=0.0)
        print(f"  herd {h}: {len(groups[h])}마리 · 잉크 겹침 {s['touch'] / s['n'] * 100:5.1f}% · "
              f"최대 {s['worst']:5.0f}px² · 한 쌍이 가장 오래 스친 시간 {longest:.1f}s")
    if problems:
        print(f"❌ 문제 {len(problems)}건")
        for p in problems[:20]:
            print("   -", p)
        return 1
    print("✅ 무대 검사 통과 — 반지름·가장자리·연속성·scaleX")
    return 0


if __name__ == "__main__":
    raise SystemExit(check())
