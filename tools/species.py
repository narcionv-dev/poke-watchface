"""1·2세대 픽셀 포켓몬 18종 스프라이트 (32x32, 2프레임).

모두 오른쪽을 바라보는 3/4 시점으로 그리고, 왼쪽으로 갈 때 앱이 좌우 반전한다.
"""
from __future__ import annotations

from pixlib import Grid, mix

W = H = 32
EYE = "#241c2b"
SHINE = "#ffffff"


# ------------------------------------------------------------ 공통 부품
def eyes(g, lx, rx, y, h=2, look=0, color=EYE, shine=True):
    for x, yy in ((lx, y), (rx, y)):
        g.rect(x, yy, x + 1, yy + h - 1, color)
    if shine:
        g.set(lx + 1, y, SHINE)
        g.set(rx + 1, y, SHINE)


def mouth_w(g, cx, cy, color="#3a2530"):
    g.set(cx - 1, cy, color)
    g.set(cx, cy + 1, color)
    g.set(cx + 1, cy, color)


def mouth_open(g, cx, cy, color="#3a2530", tongue=None):
    g.rect(cx - 1, cy, cx + 1, cy + 1, color)
    if tongue:
        g.set(cx, cy + 1, tongue)


def legs(g, body, dark, f, lx=12, rx=18, y=26, w=3):
    """두 발. f=0 벌어짐 / f=1 모임."""
    dy = 0 if f == 0 else -1
    g.ellipse(lx - (1 if f else 0), y + (1 if f else 0), w / 2, 2, body)
    g.ellipse(rx + (1 if f else 0), y + dy, w / 2, 2, mix(body, 0.9))


def ear_long(g, x, y, tx, ty, w, body, tip, f=0):
    """뾰족하고 긴 귀 (피카츄·이브이·피츄)."""
    g.tri((x - w, y + 3), (x + w, y + 3), (tx + (1 if f else -1), ty), body)
    # 검은 끝
    mx = (x + tx) / 2
    my = (y + ty) / 2
    g.tri((mx - w * 0.6, my + 1), (mx + w * 0.6, my + 1), (tx, ty), tip)


def tail_flame(g, x, y, f, scale=1.0):
    """꼬리 불꽃 (파이리·브케인)."""
    o = 0 if f == 0 else 1
    g.poly([(x, y + 4), (x + 3, y + 3), (x + 4, y - 2 - o), (x + 6, y - 5 - o),
            (x + 7, y - 1 - o), (x + 7, y + 5), (x + 4, y + 7)], "#ff8a1e")
    g.poly([(x + 2, y + 3), (x + 4, y - 1 - o), (x + 6, y + 1), (x + 5, y + 4)], "#ffd24a")
    g.poly([(x + 3, y + 3), (x + 4, y + 1), (x + 5, y + 3)], "#fff3b0")


def leaf(g, x, y, f, color="#6cbf4f"):
    g.ellipse(x, y, 4, 2.5, color)
    g.ellipse(x, y, 3, 1.5, mix(color, 1.25))


# ------------------------------------------------------------ 1세대
def pikachu(g: Grid, f):
    body = "#f8d33a"
    tip = "#4a3524"
    px = 15
    # 꼬리 (몸 뒤)
    o = 0 if f == 0 else 1
    g.poly([(20, 22), (27, 19 - o), (24, 18 - o), (28, 14 - o), (24, 15 - o), (22, 19)], body)
    # 몸
    g.ellipse(px, 21.5, 6, 5.5, body)
    # 머리
    g.ellipse(px, 13, 8.5, 7.5, body)
    # 볼
    g.ellipse(9, 16.5, 2.2, 2.2, "#ef4b35")
    g.ellipse(21, 16, 2.2, 2.2, "#ef4b35")
    # 귀
    ear_long(g, 9, 7, 5, 1, 2.2, body, tip, f)
    ear_long(g, 21, 6, 26, 1, 2.2, body, tip, f)
    # 눈·입
    eyes(g, 11, 18, 11)
    mouth_w(g, 15, 16)
    # 발
    legs(g, body, None, f, 12, 18, 26, 3)
    g.outline(mix(body, 0.45))


def charmander(g: Grid, f):
    body = "#f1843c"
    belly = "#f8dc9a"
    tail_flame(g, 22, 21, f)
    g.ellipse(15, 21.5, 6, 5.5, body)
    g.ellipse(15, 22, 3.6, 4, belly)
    g.ellipse(15, 12.5, 8, 7.5, body)
    # 눈
    eyes(g, 11, 18, 10)
    # 입
    g.line(13, 16, 17, 16, "#7a3a24")
    g.set(13, 15, "#7a3a24")
    g.set(17, 15, "#7a3a24")
    legs(g, body, None, f, 12, 18, 26, 3)
    g.outline(mix(body, 0.42))


def squirtle(g: Grid, f):
    body = "#8fd0e8"
    shell = "#b0712f"
    belly = "#f8e9b8"
    o = 0 if f == 0 else 1
    # 꼬리
    g.poly([(22, 25), (27, 22 - o), (27, 26), (23, 28)], body)
    # 등껍질 (뒤쪽에 두르고 배는 앞쪽)
    g.ellipse(15, 22, 8.4, 6.6, shell)
    g.ellipse(15, 22, 7.4, 5.6, mix(shell, 1.28))
    g.ring(15, 22, 6.2, 4.4, mix(shell, 0.7))
    # 배
    g.ellipse(15.5, 23, 4.8, 3.8, belly)
    g.ring(15.5, 23, 4.4, 3.2, mix(belly, 0.84))
    # 팔
    g.ellipse(8.5, 20.5, 2.2, 2.8, body)
    g.ellipse(22.5, 20.5, 2.2, 2.8, body)
    # 머리
    g.ellipse(15, 12, 8, 7.4, body)
    g.ellipse(15, 13.5, 6, 4.6, mix(body, 1.14))
    eyes(g, 11, 18, 10)
    mouth_w(g, 15, 16, "#2f5f78")
    legs(g, body, None, f, 12, 18, 27.5, 3)
    g.outline(mix(body, 0.45))


def bulbasaur(g: Grid, f):
    body = "#8ccb63"
    bulb = "#57a34f"
    spot = "#3d7d42"
    o = 0 if f == 0 else 1
    # 다리 4개
    for lx in (9, 13, 19, 23):
        g.ellipse(lx, 27 + (0 if f == 0 else -1), 2.2, 2, mix(body, 0.92))
    # 몸통 (옆으로 긴 네발)
    g.ellipse(15, 22.5, 10, 5, body)
    # 등에 붙은 구근
    g.ellipse(13, 14, 7.4, 6.2, bulb)
    g.ellipse(11, 12, 3.4, 2.6, mix(bulb, 1.28))
    g.ellipse(16.5, 16.5, 2.8, 2.2, mix(bulb, 0.8))
    g.set(9, 11, mix(bulb, 1.45))
    g.set(15, 10, spot)
    # 머리 (오른쪽 앞)
    g.ellipse(23, 20.5, 5.6, 4.8, body)
    g.tri((27, 17.5), (30, 16 - o), (27, 20), body)
    g.tri((20, 17.5), (18, 14 - o), (22, 18), body)
    # 눈·입
    g.rect(23, 19, 24, 20, EYE)
    g.set(23, 19, SHINE)
    g.set(27, 23, "#3d6030")
    g.set(26, 24, "#3d6030")
    # 앞발
    g.ellipse(28, 24.5, 1.8, 1.6, mix(body, 1.08))
    g.outline(mix(body, 0.45))


def eevee(g: Grid, f):
    body = "#b58150"
    cream = "#f2e4c4"
    tip = "#f6ead0"
    o = 0 if f == 0 else 1
    # 꼬리 (크고 복슬복슬)
    g.ellipse(23, 20 - o, 4.2, 5, body)
    g.ellipse(24, 18 - o, 3.2, 3.4, tip)
    g.ellipse(25, 20 - o, 2, 2.2, mix(tip, 0.92))
    # 몸
    g.ellipse(15, 21, 6.4, 5.6, body)
    # 목 털
    g.ellipse(15, 17.5, 5.4, 3, cream)
    # 머리
    g.ellipse(15, 12, 8, 7, body)
    # 귀 (크고 뾰족)
    ear_long(g, 8.5, 6, 4, 0, 2.6, body, mix(body, 0.8), f)
    ear_long(g, 21.5, 6, 27, 0, 2.6, body, mix(body, 0.8), f)
    eyes(g, 11, 18, 10, h=3)
    # 코·입
    g.set(15, 14, "#5a3b28")
    g.set(14, 16, "#5a3b28")
    g.set(16, 16, "#5a3b28")
    legs(g, body, None, f, 12, 18, 26, 3.2)
    g.outline(mix(body, 0.45))


def jigglypuff(g: Grid, f):
    body = "#f7a9c6"
    dark = mix(body, 0.7)
    o = 0 if f == 0 else 1
    # 귀
    g.poly([(7, 10), (6, 3 - o), (12, 7)], body)
    g.poly([(23, 10), (25, 3 - o), (19, 7)], body)
    # 몸
    g.ellipse(15, 17, 10, 9.5, body)
    # 앞머리 컬
    g.ellipse(15, 8.6, 2.6, 1.8, mix(body, 0.85))
    # 눈
    g.ellipse(10.5, 15, 2, 2.6, "#3aa0d8")
    g.ellipse(19.5, 15, 2, 2.6, "#3aa0d8")
    g.set(10, 14, SHINE)
    g.set(19, 14, SHINE)
    # 입
    g.set(14, 19, "#a83f5c")
    g.set(15, 19, "#a83f5c")
    g.set(16, 19, "#a83f5c")
    # 발
    legs(g, body, None, f, 11, 19, 26, 3)
    g.outline(mix(body, 0.5))


def psyduck(g: Grid, f):
    body = "#f7d34d"
    bill = "#e8a52e"
    o = 0 if f == 0 else 1
    # 머리 (둥글고 큼)
    g.ellipse(14, 12.5, 8.2, 7.2, body)
    # 머리 위 짧은 깃 세 가닥
    for hx in (10, 14, 18):
        g.line(hx, 6, hx + (1 if hx > 14 else -1), 3 - o, mix(body, 0.72))
    # 몸
    g.ellipse(15, 21.5, 6.2, 5.4, body)
    g.ellipse(15, 22.5, 3.8, 3.6, mix(body, 1.14))
    # 팔
    g.ellipse(8.6, 20.5, 2.0, 2.6, body)
    g.ellipse(21.4, 20.5, 2.0, 2.6, body)
    # 오리 부리 (앞으로 길게)
    g.ellipse(21, 16.5, 4.6, 2.3, mix(bill, 0.75))
    g.ellipse(21, 16.3, 4.0, 1.7, bill)
    g.set(18, 17, mix(bill, 0.65))
    # 눈 (크고 동그랗게, 가까이)
    g.ellipse(10.5, 11.5, 2.0, 2.2, "#ffffff")
    g.ellipse(17, 11.5, 2.0, 2.2, "#ffffff")
    g.ellipse(11, 11.5, 1.1, 1.2, EYE)
    g.ellipse(17.5, 11.5, 1.1, 1.2, EYE)
    g.set(10, 11, SHINE)
    g.set(17, 11, SHINE)
    legs(g, body, None, f, 12, 18, 26, 3)
    g.outline(mix(body, 0.45))


def gengar(g: Grid, f):
    body = "#8a6bb0"
    dark = mix(body, 0.6)
    o = 0 if f == 0 else 1
    # 가시
    for sx in (11, 15, 19):
        g.tri((sx - 2, 9), (sx, 3 - o), (sx + 2, 9), body)
    # 몸
    g.ellipse(15, 18, 10, 9.5, body)
    # 귀
    g.tri((6, 10), (2, 2), (11, 7), body)
    g.tri((24, 10), (29, 2), (20, 7), body)
    # 눈
    g.ellipse(10.5, 16, 1.8, 2.2, "#f4f0e8")
    g.ellipse(19.5, 16, 1.8, 2.2, "#f4f0e8")
    g.set(10, 16, "#c8384f")
    g.set(11, 16, "#c8384f")
    g.set(19, 16, "#c8384f")
    g.set(20, 16, "#c8384f")
    # 웃는 입
    g.line(11, 20, 19, 20, "#3a2848")
    g.set(11, 19, "#3a2848")
    g.set(19, 19, "#3a2848")
    g.set(15, 21, "#3a2848")
    # 발
    legs(g, body, None, f, 11, 19, 25, 3.4)
    g.outline(mix(body, 0.42))


def snorlax(g: Grid, f):
    body = "#3f7593"
    belly = "#e9ddb8"
    o = 0 if f == 0 else 1
    # 큰 몸
    g.ellipse(15, 20, 11.5, 9.5, body)
    g.ellipse(15, 21, 7.5, 7, belly)
    # 머리
    g.ellipse(15, 10.5, 8, 6.5, body)
    # 귀
    g.tri((7, 7), (4, 2), (10, 5), body)
    g.tri((23, 7), (27, 2), (20, 5), body)
    # 눈 (감은 듯)
    g.line(10, 10, 13, 10 + o, "#20303a")
    g.line(17, 10 + o, 20, 10, "#20303a")
    # 입
    g.line(12, 14, 18, 14, "#20303a")
    g.set(13, 15, "#f4efe0")
    g.set(17, 15, "#f4efe0")
    # 발
    g.ellipse(9, 27, 4, 2.4, body)
    g.ellipse(21, 27, 4, 2.4, body)
    g.outline(mix(body, 0.42))


def pidgey(g: Grid, f):
    body = "#c9a06b"
    cream = "#f2e2c2"
    wing = "#a87c4b"
    o = 0 if f == 0 else 1
    # 꼬리 깃
    g.poly([(10, 22), (2, 18 - o), (3, 22 - o), (11, 25)], wing)
    # 몸 (둥근 새)
    g.ellipse(17, 20, 7.6, 6.8, body)
    g.ellipse(18, 21.5, 5.2, 4.6, cream)
    # 머리
    g.ellipse(17, 12, 6.4, 5.8, body)
    # 볼
    g.ellipse(20, 14, 3.4, 2.6, cream)
    # 벼슬 (머리 위 두 갈래)
    g.tri((15, 7), (13, 2 - o), (19, 6), cream)
    g.tri((18, 6), (20, 1 - o), (23, 7), cream)
    # 부리
    g.tri((22, 13), (28, 14), (22, 16), "#e8b04a")
    g.set(24, 14, "#c98f2e")
    # 눈
    g.set(20, 11, EYE)
    g.set(21, 11, EYE)
    g.set(19, 11, EYE)
    g.set(19, 10, "#2b2b2b")
    # 날개
    g.ellipse(10.5, 19.5, 3.0, 4.4, wing)
    g.ellipse(10.5, 18.5, 1.6, 2.4, mix(wing, 1.2))
    # 발
    g.line(15, 26, 15, 29, "#e8b04a")
    g.line(20, 26, 20, 29, "#e8b04a")
    g.set(14, 29, "#e8b04a")
    g.set(15, 29, "#e8b04a")
    g.set(19, 29, "#e8b04a")
    g.set(20, 29, "#e8b04a")
    g.outline(mix(body, 0.45))


# ------------------------------------------------------------ 2세대
def chikorita(g: Grid, f):
    body = "#c3e79c"
    leafc = "#5aa84e"
    o = 0 if f == 0 else 1
    # 다리 네 개
    for lx in (10, 14, 19, 23):
        g.ellipse(lx, 27 + (0 if f == 0 else -1), 2.0, 1.8, mix(body, 0.92))
    # 몸통
    g.ellipse(15, 22, 8, 5, body)
    g.ellipse(12, 23, 4.6, 3, mix(body, 1.1))
    # 머리 (목이 있는 앞머리)
    g.ellipse(14, 15, 7.2, 6.2, body)
    g.ellipse(20, 16, 4.2, 3.6, body)
    g.set(24, 16, mix(body, 0.85))
    # 눈 (크게)
    g.ellipse(11.5, 14, 1.4, 1.8, EYE)
    g.ellipse(17, 14, 1.4, 1.8, EYE)
    g.set(11, 13, SHINE)
    g.set(16, 13, SHINE)
    # 입
    g.set(21, 18, "#3f6b34")
    g.set(22, 18, "#3f6b34")
    # 머리 위 큰 잎 (옆으로 기울어짐)
    g.poly([(13, 11), (8, 5 - o), (14, 3 - o), (22, 5 - o), (18, 10)], mix(leafc, 0.62))
    g.poly([(13.5, 10), (9.5, 5.5 - o), (14, 4 - o), (20.5, 5.5 - o), (17.5, 9.5)], leafc)
    g.line(10, 8 - o, 17.5, 5.5 - o, mix(leafc, 0.72))
    g.line(15, 9, 18, 4.5 - o, mix(leafc, 1.25))
    g.outline(mix(body, 0.45))


def cyndaquil(g: Grid, f):
    body = "#5aa8a6"
    cream = "#f6eab6"
    o = 0 if f == 0 else 1
    # 등 불꽃
    g.poly([(21, 20), (24, 14 - o), (26, 18 - o), (28, 12 - o), (28, 20), (25, 22)], "#ff9a2e")
    g.poly([(23, 19), (25, 16 - o), (26, 19), (26, 21)], "#ffd85a")
    # 몸
    g.ellipse(15, 21, 7.5, 5.6, body)
    g.ellipse(15, 22.5, 5, 3.6, cream)
    # 머리
    g.ellipse(14, 13, 6.6, 6, body)
    # 주둥이
    g.ellipse(19, 15, 3.2, 2.4, body)
    # 눈 (감은 듯 반달)
    g.line(10, 12, 13, 12, EYE)
    g.set(10, 11, EYE)
    g.set(13, 11, EYE)
    g.line(17, 12, 19, 12, EYE)
    g.set(17, 11, EYE)
    g.set(19, 11, EYE)
    # 코
    g.set(21, 15, "#2d4f52")
    # 발
    legs(g, body, None, f, 12, 18, 26, 3)
    g.outline(mix(body, 0.42))


def totodile(g: Grid, f):
    body = "#7cc0e0"
    belly = "#f2e7bc"
    spike = "#e2604f"
    o = 0 if f == 0 else 1
    # 꼬리
    g.poly([(21, 24), (27, 20 - o), (28, 25), (23, 27)], body)
    # 몸
    g.ellipse(15, 21, 6.8, 5.8, body)
    g.ellipse(15.5, 22, 4.4, 4, belly)
    # 등 가시 (몸 위에 얹는다)
    for sx, sy in ((9, 16), (12, 15), (15, 15), (18, 16)):
        g.tri((sx - 2, sy + 3), (sx, sy - 2 - o), (sx + 2, sy + 3), mix(spike, 0.7))
        g.tri((sx - 1.2, sy + 2.4), (sx, sy - 1.2 - o), (sx + 1.2, sy + 2.4), spike)
    # 머리 (악어 주둥이)
    g.ellipse(13.5, 13, 6.8, 5.8, body)
    g.poly([(15, 12.5), (25, 13.5), (25, 16.5), (15, 17)], body)
    g.set(25, 13, body)
    g.set(25, 16, body)
    g.line(16, 15.5, 24, 15.5, "#2f5f78")
    # 이빨
    for tx in (18, 21, 24):
        g.set(tx, 15, "#ffffff")
    eyes(g, 10, 15, 10)
    legs(g, body, None, f, 12, 18, 26, 3.2)
    g.outline(mix(body, 0.42))


def togepi(g: Grid, f):
    shell = "#f6efdc"
    red = "#e2574c"
    blue = "#5b9fd4"
    skin = "#f8f0d8"
    o = 0 if f == 0 else 1
    # 껍질(몸통)
    g.ellipse(15, 20, 8.5, 8, shell)
    # 삼각형 무늬
    g.tri((8, 22), (11, 22), (9.5, 26), red)
    g.tri((19, 22), (22, 22), (20.5, 26), red)
    g.tri((12, 27), (15, 27), (13.5, 30), blue)
    g.tri((17, 27), (20, 27), (18.5, 30), blue)
    # 머리
    g.ellipse(15, 12, 7.4, 6.6, skin)
    # 머리 가시
    g.tri((11, 7), (9, 2 - o), (14, 6), skin)
    g.tri((15, 6), (15, 1 - o), (18, 6), skin)
    g.tri((19, 7), (21, 2 - o), (22, 7), skin)
    eyes(g, 11, 18, 11)
    mouth_w(g, 15, 15)
    # 볼
    g.ellipse(9, 14, 1.6, 1.4, "#f4b8b0")
    g.ellipse(21, 14, 1.6, 1.4, "#f4b8b0")
    g.outline(mix(shell, 0.55))


def marill(g: Grid, f):
    body = "#6ab6e8"
    belly = "#f4f2e4"
    o = 0 if f == 0 else 1
    # 꼬리 (지그재그 + 공)
    g.poly([(22, 19), (27, 15 - o), (26, 20), (29, 18 - o), (27, 23), (23, 23)], "#e8a33d")
    g.ellipse(29, 17 - o, 2, 2, body)
    # 몸
    g.ellipse(15, 20, 7.6, 6.8, body)
    g.ellipse(15.5, 21.5, 4.6, 4.4, belly)
    # 귀 (동글동글)
    g.ellipse(6, 12, 3.4, 3.6, body)
    g.ellipse(6, 12, 1.8, 2, mix(body, 0.8))
    g.ellipse(24, 11, 3.4, 3.6, body)
    g.ellipse(24, 11, 1.8, 2, mix(body, 0.8))
    # 머리
    g.ellipse(15, 12, 7.6, 6.8, body)
    eyes(g, 11, 18, 11)
    g.set(15, 14, "#2b4f68")
    g.set(14, 15, "#2b4f68")
    g.set(16, 15, "#2b4f68")
    legs(g, body, None, f, 11, 19, 26, 3.2)
    g.outline(mix(body, 0.45))


def mareep(g: Grid, f):
    wool = "#f9ecb4"
    body = "#f2cf4a"
    o = 0 if f == 0 else 1
    # 구름 털
    for cx, cy, r in ((10, 15, 4), (15, 13, 4.6), (20, 15, 4), (12, 19, 4), (18, 19, 4),
                      (15, 18, 4.6)):
        g.ellipse(cx, cy, r, r - 0.4, wool)
    # 얼굴
    g.ellipse(17, 17, 4.6, 4.2, body)
    # 귀
    g.tri((21, 15), (25, 12 - o), (22, 19), body)
    g.tri((13, 15), (9, 12 - o), (12, 19), body)
    # 눈
    g.set(16, 16, EYE)
    g.set(19, 16, EYE)
    g.set(16, 15, EYE)
    g.set(19, 15, EYE)
    g.set(18, 19, "#8a6a30")
    # 꼬리
    g.ellipse(7, 24, 2.6, 2.4, wool)
    # 발
    g.ellipse(12, 26, 2.2, 1.8, body)
    g.ellipse(18, 26, 2.2, 1.8, body)
    g.outline(mix(body, 0.5))


def furret(g: Grid, f):
    body = "#c89a63"
    cream = "#f2e6cc"
    o = 0 if f == 0 else 1
    # 긴 몸
    g.ellipse(14, 23, 9, 4.6, body)
    g.ellipse(14, 24.5, 7.4, 2.6, cream)
    # 꼬리
    g.ellipse(24, 21 - o, 2.6, 2.4, body)
    g.ellipse(26, 20 - o, 2.6, 2.4, cream)
    # 머리
    g.ellipse(10, 16, 6, 5.4, body)
    # 귀
    g.ellipse(7, 11, 2.4, 2.6, body)
    g.ellipse(13, 11, 2.4, 2.6, body)
    # 얼굴 무늬
    g.ellipse(9, 18, 3, 2.2, cream)
    eyes(g, 8, 13, 15)
    g.set(14, 17, "#5a3f28")
    # 앞발
    g.line(8, 22, 6, 26 + o, body)
    g.ellipse(6, 27, 2, 1.6, cream)
    g.ellipse(18, 27, 2, 1.6, cream)
    g.outline(mix(body, 0.45))


def pichu(g: Grid, f):
    body = "#f8e067"
    tip = "#3f3126"
    o = 0 if f == 0 else 1
    # 꼬리
    g.poly([(21, 23), (25, 20 - o), (23, 25), (27, 24), (24, 27)], body)
    # 몸
    g.ellipse(15, 21, 5.6, 5, body)
    # 머리 (살짝 크게)
    g.ellipse(15, 13.5, 8, 7, body)
    ear_long(g, 9.5, 7.5, 5, 1, 2.2, body, tip, f)
    ear_long(g, 20.5, 7.5, 26, 1, 2.2, body, tip, f)
    # 볼
    g.ellipse(9.5, 17, 2, 1.8, "#f2a2a8")
    g.ellipse(20.5, 17, 2, 1.8, "#f2a2a8")
    eyes(g, 11, 18, 12)
    mouth_w(g, 15, 17)
    # 목 털
    g.ellipse(14, 18.5, 2.4, 1.2, "#fdf4c8")
    legs(g, body, None, f, 12, 18, 26, 3)
    g.outline(mix(body, 0.45))


SPECIES = [
    # (id, 한국어, 영어, 1/2세대, 그리기 함수)
    ("pikachu", "피카츄", "Pikachu", 1, pikachu),
    ("charmander", "파이리", "Charmander", 1, charmander),
    ("squirtle", "꼬부기", "Squirtle", 1, squirtle),
    ("bulbasaur", "이상해씨", "Bulbasaur", 1, bulbasaur),
    ("eevee", "이브이", "Eevee", 1, eevee),
    ("jigglypuff", "푸린", "Jigglypuff", 1, jigglypuff),
    ("psyduck", "고라파덕", "Psyduck", 1, psyduck),
    ("gengar", "팬텀", "Gengar", 1, gengar),
    ("snorlax", "잠만보", "Snorlax", 1, snorlax),
    ("pidgey", "구구", "Pidgey", 1, pidgey),
    ("chikorita", "치코리타", "Chikorita", 2, chikorita),
    ("cyndaquil", "브케인", "Cyndaquil", 2, cyndaquil),
    ("totodile", "리아코", "Totodile", 2, totodile),
    ("togepi", "토게피", "Togepi", 2, togepi),
    ("marill", "마릴", "Marill", 2, marill),
    ("mareep", "메리프", "Mareep", 2, mareep),
    ("furret", "꼬리선", "Furret", 2, furret),
    ("pichu", "피츄", "Pichu", 2, pichu),
]
