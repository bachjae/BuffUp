"""Procedural pixel-art sprites.

A Python port of ZzSprite by Frank Force (MIT, https://github.com/KilledByAPixel/ZzSprite),
adapted for BuffUp: colours stay near a chosen hue, creatures get eyes, and animation frames
come from nudging the size and vertical bias instead of a fully random mutation.
"""
import colorsys

OUTLINE = (24, 16, 44, 255)


class Rng:
    """ZzSprite's xorshift, with JavaScript's 32-bit integer wrapping."""

    def __init__(self, seed):
        self.s = self._i32(seed)

    @staticmethod
    def _i32(v):
        v = int(v) & 0xFFFFFFFF
        return v - 0x100000000 if v & 0x80000000 else v

    def add(self, v):
        self.s = self._i32(self.s + int(v))

    def next(self, hi=1.0, lo=0.0):
        s = self.s
        s = self._i32(s ^ (s << 13))
        s = self._i32(s ^ ((s & 0xFFFFFFFF) >> 17))
        s = self._i32(s ^ (s << 5))
        self.s = s
        return (abs(s) % 10**9 / 1e9) * (hi - lo) + lo


def sprite(seed, size=16, hue=120, hue_spread=45, color_seed=0, scale=1.0, bias=0.0,
           eyes=True, blink=False):
    """Returns a size x size grid of RGBA tuples (None = transparent)."""
    rng = Rng(seed)
    flip = rng.next() < .5
    w = size - 3 if flip else size // 2 - 1
    h = size - 3 if not flip else size // 2 - 1
    rng.add(1e8)
    sprite_size = size * rng.next(.9, .6) * scale
    density = rng.next(1, .9)
    double = 1 if rng.next() < .5 else 0
    y_bias = rng.next(.1, -.1) + bias
    cx, oy = size // 2, 2
    grid = [[None] * size for _ in range(size)]
    body = set()

    def put(x, y, c, o):
        for yy in range(y - o, y + o + 1):
            for xx in range(x - o, x + o + 1):
                if 0 <= xx < size and 0 <= yy < size:
                    grid[yy][xx] = c
                    if not o:
                        body.add((xx, yy))

    def draw(outline):
        rng.s = Rng._i32(seed)
        color = OUTLINE
        for k in range(w * h):
            i = k // w if flip else k % w
            j = k // w if not flip else k % w
            save = rng.s
            rng.add(color_seed + 1e9)
            r, sat, light = rng.next(360), rng.next(1), rng.next(1)
            if k == 0 or rng.next() < .04:
                hh = ((hue + (r / 360 - .5) * 2 * hue_spread) % 360) / 360
                rgb = colorsys.hls_to_rgb(hh, .34 + .36 * light, .55 + .4 * sat)
                color = tuple(int(c * 255) for c in rgb) + (255,)
            rng.s = save
            hole = rng.next() > density
            if rng.next(sprite_size / 2) ** 2 > i * i + (j - (1 - 2 * y_bias) * h / 2) ** 2 and not hole:
                c = OUTLINE if outline else color
                put(cx + i - double, oy + j, c, outline)
                put(cx - i, oy + j, c, outline)

    draw(1)
    draw(0)
    if eyes and body:
        add_eyes(grid, body, size, cx, double, blink)
    return grid


def add_eyes(grid, body, size, cx, double, blink):
    """Two-pixel-tall eyes on the first row, about a fifth of the way down, that can hold them."""
    e = max(2, size // 8)
    lx, rx = cx - e, cx + e - double
    ys = sorted(y for _, y in body)
    top, bottom = ys[0], ys[-1]
    fits = lambda y: all((x, y + dy) in body for x in (lx, rx) for dy in (0, 1))
    start = top + max(1, (bottom - top) // 5)
    y = next((y for y in list(range(start, bottom)) + list(range(top, start)) if fits(y)), None)
    if y is None:
        return
    for x in (lx, rx):
        if not blink:
            grid[y][x] = (255, 255, 255, 255)
        grid[y + 1][x] = OUTLINE
