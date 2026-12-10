"""32x32 픽셀 스프라이트를 그리기 위한 작은 도구 모음.

색은 '#rrggbb' 문자열, 투명은 None.
"""
from __future__ import annotations

from PIL import Image


# ---------------------------------------------------------------- colors
def _rgb(c):
    c = c.lstrip("#")
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))


def mix(c, f, alpha=1.0):
    """c를 f배 밝기로 (f<1 어둡게, f>1 밝게). alpha<1이면 흰/검 쪽으로 섞는다."""
    r, g, b = _rgb(c)
    if f <= 1.0:
        r, g, b = (r * f, g * f, b * f)
    else:
        r = r + (255 - r) * (f - 1.0)
        g = g + (255 - g) * (f - 1.0)
        b = b + (255 - b) * (f - 1.0)
    return "#%02x%02x%02x" % (max(0, min(255, int(r))),
                              max(0, min(255, int(g))),
                              max(0, min(255, int(b))))


def pal(body):
    """기본 몸색에서 파생 색 세트."""
    return {
        "body": body,
        "dark": mix(body, 0.66),
        "deep": mix(body, 0.45),
        "light": mix(body, 1.28),
        "hi": mix(body, 1.55),
        "line": mix(body, 0.34),
    }


# ---------------------------------------------------------------- grid
class Grid:
    def __init__(self, w=32, h=32):
        self.w, self.h = w, h
        self.px = [[None] * w for _ in range(h)]

    # -- 기본
    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y][x]
        return None

    def set(self, x, y, c):
        if c is not None and 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = c

    def stamp(self, x, y, c, over=True):
        """over=False면 이미 칠해진 픽셀은 건드리지 않는다."""
        if over or self.get(x, y) is None:
            self.set(x, y, c)

    # -- 도형
    def rect(self, x0, y0, x1, y1, c):
        for y in range(int(y0), int(y1) + 1):
            for x in range(int(x0), int(x1) + 1):
                self.set(x, y, c)

    def ellipse(self, cx, cy, rx, ry, c):
        if rx <= 0 or ry <= 0:
            return
        for y in range(int(cy - ry - 1), int(cy + ry + 2)):
            for x in range(int(cx - rx - 1), int(cx + rx + 2)):
                if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1.0:
                    self.set(x, y, c)

    def ring(self, cx, cy, rx, ry, c, thick=1.0):
        for y in range(int(cy - ry - 2), int(cy + ry + 3)):
            for x in range(int(cx - rx - 2), int(cx + rx + 3)):
                d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
                inner = ((x - cx) / max(0.1, rx - thick)) ** 2 + ((y - cy) / max(0.1, ry - thick)) ** 2
                if inner > 1.0 and d <= 1.0:
                    self.set(x, y, c)

    def line(self, x0, y0, x1, y1, c, thick=1):
        """굵기 thick의 부드러운 선 (Bresenham + 정사각 브러시)."""
        x0, y0, x1, y1 = int(x0), int(y0), int(x1), int(y1)
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx = 1 if x0 < x1 else -1
        sy = 1 if y0 < y1 else -1
        err = dx + dy
        while True:
            self.dot(x0, y0, c, thick)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def dot(self, x, y, c, thick=1):
        if thick <= 1:
            self.set(x, y, c)
            return
        r = (thick - 1) / 2.0
        for yy in range(-2, 3):
            for xx in range(-2, 3):
                if xx * xx + yy * yy <= r * r + 0.5:
                    self.set(x + xx, y + yy, c)

    def poly(self, pts, c):
        """볼록/오목 다각형 채우기 (even-odd 스캔라인)."""
        if len(pts) < 3:
            return
        ys = [p[1] for p in pts]
        y0, y1 = int(min(ys)), int(max(ys))
        for y in range(y0, y1 + 1):
            xs = []
            n = len(pts)
            for i in range(n):
                x_a, y_a = pts[i]
                x_b, y_b = pts[(i + 1) % n]
                if (y_a <= y < y_b) or (y_b <= y < y_a):
                    t = (y - y_a) / (y_b - y_a)
                    xs.append(x_a + t * (x_b - x_a))
            xs.sort()
            for i in range(0, len(xs) - 1, 2):
                for x in range(int(round(xs[i])), int(round(xs[i + 1])) + 1):
                    self.set(x, y, c)

    def tri(self, p0, p1, p2, c):
        self.poly([p0, p1, p2], c)

    # -- 효과
    def outline(self, c, diag=False):
        """바깥 실루엣에 1px 테두리."""
        add = []
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x] is not None:
                    continue
                nb = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
                if diag:
                    nb += [(x + 1, y + 1), (x - 1, y - 1), (x + 1, y - 1), (x - 1, y + 1)]
                if any(self.get(nx, ny) is not None for nx, ny in nb):
                    add.append((x, y))
        for x, y in add:
            self.set(x, y, c)

    def rim(self, dark, light, deep=None):
        """오른쪽 아래 가장자리는 어둡게, 왼쪽 위는 밝게."""
        src = [[self.px[y][x] for x in range(self.w)] for y in range(self.h)]
        for y in range(self.h):
            for x in range(self.w):
                c = src[y][x]
                if c is None:
                    continue
                down = self._any_src(src, x + 1, y + 1) or self._any_src(src, x + 1, y) or self._any_src(src, x, y + 1)
                up = self._any_src(src, x - 1, y - 1) or self._any_src(src, x - 1, y) or self._any_src(src, x, y - 1)
                if (not down) and deep and c not in (None,):
                    self.px[y][x] = mix(c, 0.86) if c == dark else mix(c, 0.9)
                elif not up:
                    self.px[y][x] = mix(c, 1.12)
        # 가장 아래 1~2줄은 한 단계 더 어둡게
        for y in range(self.h):
            for x in range(self.w):
                c = self.px[y][x]
                if c is None:
                    continue
                if self.get(x, y + 1) is None and self.get(x, y + 2) is None:
                    self.px[y][x] = mix(c, 0.78)

    @staticmethod
    def _any_src(src, x, y):
        if 0 <= y < len(src) and 0 <= x < len(src[0]):
            return src[y][x] is not None
        return False

    # -- 반전/이동
    def flip_h(self):
        for row in self.px:
            row.reverse()
        return self

    def shift(self, dx, dy):
        out = Grid(self.w, self.h)
        for y in range(self.h):
            for x in range(self.w):
                out.set(x + dx, y + dy, self.px[y][x])
        return out

    # -- 내보내기
    def to_image(self, scale=2):
        img = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        p = img.load()
        for y in range(self.h):
            for x in range(self.w):
                c = self.px[y][x]
                if c is None:
                    continue
                r, g, b = _rgb(c)
                p[x, y] = (r, g, b, 255)
        if scale != 1:
            img = img.resize((self.w * scale, self.h * scale), Image.NEAREST)
        return img

    def empty(self):
        return all(c is None for row in self.px for c in row)

    def bounds(self):
        xs, ys = [], []
        for y in range(self.h):
            for x in range(self.w):
                if self.px[y][x] is not None:
                    xs.append(x)
                    ys.append(y)
        if not xs:
            return None
        return min(xs), min(ys), max(xs), max(ys)
