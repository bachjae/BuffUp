#!/usr/bin/env python3
"""Generates every image BuffUp ships. Run from the repo root: python3 tools/sprites/generate.py

Monsters and relics are procedural (see zzsprite.py); the hero and icons are drawn here as
character grids; exercise pictograms and zone banners are drawn with simple geometry.
Animated sprites are saved as a horizontal strip of square frames.
"""
import math
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(__file__))
from hero_parts import atlas  # noqa: E402
from zzsprite import OUTLINE, Rng, sprite  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "res")
OUT = os.path.join(ROOT, "drawable-nodpi")


def to_image(grid):
    img = Image.new("RGBA", (len(grid[0]), len(grid)), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, c in enumerate(row):
            if c:
                img.putpixel((x, y), c)
    return img


def strip(frames):
    w, h = frames[0].size
    img = Image.new("RGBA", (w * len(frames), h), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        img.paste(f, (i * w, 0))
    return img


def save(name, img):
    img.save(os.path.join(OUT, name + ".png"), optimize=True)


# ---- Monsters and relics: procedural ---------------------------------------------------------

# name: (seed, size, hue, hue spread)
MONSTERS = {
    "m_slime": (26, 16, 110, 30),
    "m_bat": (17, 16, 275, 40),
    "m_shroom": (48, 16, 350, 30),
    "m_crab": (59, 16, 15, 35),
    "m_golem": (216, 22, 28, 28),
    "m_spider": (42, 16, 290, 40),
    "m_jelly": (102, 16, 205, 35),
    "m_ghost": (72, 16, 175, 30),
    "m_goblin": (4, 16, 90, 40),
    "m_dragon": (218, 22, 2, 30),
    "m_snowman": (108, 16, 195, 25),
    "m_ogre": (122, 16, 25, 35),
    "m_sloth": (93, 16, 225, 30),
    "m_wraith": (16, 16, 262, 35),
    "m_titan": (207, 22, 45, 28),
    "m_dummy": (33, 16, 38, 20),
}

RELICS = {
    "r_gauntlets": (301, 0), "r_boots": (305, 25), "r_belt": (311, 350), "r_band": (318, 190),
    "r_charm": (322, 340), "r_hourglass": (327, 50), "r_coin": (333, 45), "r_lens": (340, 280),
    "r_plate": (346, 215),
}


def monsters():
    for name, (seed, size, hue, spread) in MONSTERS.items():
        # Breathe in, breathe out, with a blink on the way back down.
        frames = [(1.0, False), (1.05, False), (1.1, False), (1.05, True)]
        save(name, strip([
            to_image(sprite(seed, size, hue=hue, hue_spread=spread, scale=s, blink=b))
            for s, b in frames
        ]))
    for name, (seed, hue) in RELICS.items():
        save(name, to_image(sprite(seed, 14, hue=hue, hue_spread=25, scale=1.15, eyes=False)))


# ---- Hand-drawn grids ------------------------------------------------------------------------

def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


BASE = {".": None, "o": OUTLINE, "w": rgb("#FFFFFF")}


def grid(rows, palette):
    pal = dict(BASE, **{k: rgb(v) for k, v in palette.items()})
    width = len(rows[0])
    for r in rows:
        assert len(r) == width, f"row {r!r} is {len(r)} wide, expected {width}"
    return to_image([[pal[ch] for ch in row] for row in rows])


GOLD = {"Y": "#FFE066", "y": "#F5A623", "d": "#B8731A"}
ICONS = {
    "ic_coin": (GOLD, [
        "...oooooo...", "..oYYYYYYo..", ".oYYyyyyYYo.", "oYYyyYYyyYyo", "oYyyYyyyyyyo", "oYyyYyyyyyyo",
        "oYyyYyyyyydo", "oYyyYyyyyydo", "oYyyyYYyyddo", ".oyyyyyyddo.", "..oyddddoo..", "...oooooo...",
    ]),
    "ic_heart": ({"R": "#FF8FA3", "r": "#FF3B5C", "d": "#B81E3F"}, [
        "............", ".ooo....ooo.", "oRRRo..orrro", "oRwRRoorrrro", "oRRRrrrrrrro", "oRRrrrrrrrdo",
        ".orrrrrrrdo.", "..orrrrrdo..", "...orrrdo...", "....ordo....", ".....oo.....", "............",
    ]),
    "ic_star": (GOLD, [
        ".....oo.....", "....oYYo....", "....oYYo....", "ooooYYYyoooo", "oYYYYYYyyyyo", ".oYYYYYyyyo.",
        "..oYYYYyyo..", "..oYYYyyyo..", ".oYYYooyyyo.", ".oYYo..oyyo.", "oYoo....ooyo", "ooo......ooo",
    ]),
    "ic_flame": ({"r": "#FF4D2E", "O": "#FF9A1F", "y": "#FFE14A"}, [
        ".....o......", "....oro.....", "....orro....", "...orrro.o..", "..orrOrrooo.", "..orOOrrorro",
        ".orrOOOrrrro", ".orOOyOOrrro", ".orOyyyOOrro", ".orOyyyyOro.", "..orOyyOro..", "...oooooo...",
    ]),
    "ic_bolt": ({"C": "#5CE1FF", "c": "#2FA8D8"}, [
        "......oooo..", ".....oCCCo..", "....oCCCo...", "...oCCCo....", "..oCCCooooo.", ".oCCCCCCCco.",
        ".ooooCCCco..", "....oCCco...", "...oCCco....", "...oCco.....", "..oCo.......", "..oo........",
    ]),
    "ic_sword": ({"S": "#F2F6FF", "s": "#AEB9CC", "b": "#C98A3A"}, [
        ".........ooo", "........oSSo", ".......oSsSo", "......oSsSo.", ".....oSsSo..", ".oo.oSsSo...",
        ".oboSsSo....", "..obSSo.....", "..oobbo.....", ".obbobbo....", "obbo.ooo....", "ooo.........",
    ]),
    "ic_trophy": (GOLD, [
        ".oooooooooo.", "ooYYYYYYyyoo", "oyoYYYYYyoyo", "oyoYYYYYyoyo", ".ooYYYYYyoo.", "..oYYYYyyo..",
        "...oYYYyo...", "....oYyo....", "....oYyo....", "...oYYYyo...", "..oYYYYyyo..", "..oooooooo..",
    ]),
    "ic_skull": ({"g": "#C9C6DD"}, [
        "..oooooooo..", ".owwwwwwwwo.", "owwwwwwwwwgo", "owwoowwoowgo", "owwoowwoowgo", "owwwwwwwwggo",
        ".owwwoowwgo.", "..owwwwwgo..", "..owowowgo..", "..owowowgo..", "...oooooo...", "............",
    ]),
    "ic_target": ({"r": "#FF3B5C"}, [
        "...oooooo...", "..orrrrrro..", ".orrwwwwrro.", "orrwwwwwwrro", "orwwwrrwwwro", "orwwrrrrwwro",
        "orwwrrrrwwro", "orwwwrrwwwro", "orrwwwwwwrro", ".orrwwwwrro.", "..orrrrrro..", "...oooooo...",
    ]),
    "ty_flying": ({"C": "#8FE9FF", "c": "#3FB4E0"}, [
        "............", "......ooooo.", "....ooCCCCCo", "..ooCCCCCCco", ".oCCCCCCccco", "oCCCCCcccoo.",
        "oCCCccoooo..", ".oCcco......", "..ooo.......", "............", "............", "............",
    ]),
    "ty_heavy": ({"G": "#B9B2A6", "g": "#7F786E"}, [
        "............", "....oooo....", "...oGGGGo...", "...oGooGo...", "..ooGooGoo..", ".oGGGGGGGGo.",
        ".oGGGGGGGgo.", "oGGGGGGGGggo", "oGGGGGGGgggo", "oGGGGGGggggo", "oooooooooooo", "............",
    ]),
    "ty_armored": ({"S": "#C9D4E6", "s": "#8794AB"}, [
        ".oooooooooo.", "oSSSSSssssso", "oSSSSSssssso", "oSSwSSssssso", "oSSSSSssssso", "oSSSSSssssso",
        ".oSSSSsssso.", ".oSSSSsssso.", "..oSSSssso..", "...oSSsso...", "....oSso....", ".....oo.....",
    ]),
    "ty_slippery": ({"G": "#8EF06A", "g": "#4FB83A"}, [
        ".....oo.....", "....oGGo....", "....oGGo....", "...oGGGGo...", "...oGGGgo...", "..oGGGGGgo..",
        "..oGwGGGgo..", ".oGGwGGGGgo.", ".oGGGGGGGgo.", ".oGGGGGGggo.", "..oGGGGggo..", "...oooooo...",
    ]),
    "ic_chest": ({"B": "#C98A3A", "b": "#8F5A22", "Y": "#FFE066", "y": "#F5A623"}, [
        "............", ".oooooooooo.", "oBBBBBBBBBBo", "oBbbbbbbbbBo", "oBbbbYYbbbBo", "ooooYYYYoooo",
        "oBBByYYyBBBo", "oBbbbyybbbBo", "oBbbbbbbbbBo", "oBBBBBBBBBBo", ".oooooooooo.", "............",
    ]),
    "ic_up": ({"G": "#7BE07F", "g": "#2E8B43"}, [
        "............", ".....oo.....", "....oGGo....", "...oGGGGo...", "..oGGGGGGo..", ".oGGGGGGGGo.",
        ".ooooGGoooo.", "....oGgo....", "....oGgo....", "....oGgo....", "....oooo....", "............",
    ]),
    "ic_down": ({"R": "#FF6F84", "r": "#B81E3F"}, [
        "............", "....oooo....", "....oRro....", "....oRro....", "....oRro....", ".ooooRRoooo.",
        ".oRRRRRRRRo.", "..oRRRRRRo..", "...oRRRRo...", "....oRRo....", ".....oo.....", "............",
    ]),
    # Single-colour glyphs: drawn white and tinted in the app.
    "ic_lock": ({}, [
        "............", "....wwww....", "...ww..ww...", "...w....w...", "...w....w...", "..wwwwwwww..",
        "..wwwwwwww..", "..www..www..", "..www..www..", "..wwwwwwww..", "..wwwwwwww..", "............",
    ]),
    "ic_check": ({}, [
        "............", "............", "..........ww", ".........www", "........www.", "ww.....www..",
        "www...www...", ".www.www....", "..wwwww.....", "...www......", "....w.......", "............",
    ]),
    "ic_pause": ({}, [
        "............", "..www..www..", "..www..www..", "..www..www..", "..www..www..", "..www..www..",
        "..www..www..", "..www..www..", "..www..www..", "..www..www..", "..www..www..", "............",
    ]),
    "ic_play": ({}, [
        "............", "...ww.......", "...wwww.....", "...wwwwww...", "...wwwwwww..", "...wwwwwwww.",
        "...wwwwwwww.", "...wwwwwww..", "...wwwwww...", "...wwww.....", "...ww.......", "............",
    ]),
    "ic_camera": ({}, [
        "............", "...wwww.....", ".wwwwwwwwww.", ".wwwwwwwwww.", ".www....www.", ".ww..ww..ww.",
        ".ww.wwww.ww.", ".ww..ww..ww.", ".www....www.", ".wwwwwwwwww.", "............", "............",
    ]),
    "ic_sound": ({}, [
        "............", ".....ww.....", "....www..w..", ".wwwwww...w.", ".wwwwww.w.w.", ".wwwwww.w.w.",
        ".wwwwww.w.w.", ".wwwwww...w.", "....www..w..", ".....ww.....", "............", "............",
    ]),
    "ic_sound_off": ({}, [
        "............", ".....ww.....", "....www.....", ".wwwwww.w.w.", ".wwwwww.w.w.", ".wwwwww..w..",
        ".wwwwww.w.w.", ".wwwwww.w.w.", "....www.....", ".....ww.....", "............", "............",
    ]),
    "ic_back": ({}, [
        "............", ".....w......", "....ww......", "...www......", "..wwwwwwwww.", ".wwwwwwwwww.",
        "..wwwwwwwww.", "...www......", "....ww......", ".....w......", "............", "............",
    ]),
    "ic_close": ({}, [
        "............", ".ww......ww.", ".www....www.", "..www..www..", "...wwwwww...", "....wwww....",
        "....wwww....", "...wwwwww...", "..www..www..", ".www....www.", ".ww......ww.", "............",
    ]),
    "ic_home": ({}, [
        ".....ww.....", "....wwww....", "...wwwwww...", "..wwwwwwww..", ".wwwwwwwwww.", "wwwwwwwwwwww",
        "..wwwwwwww..", "..www..www..", "..www..www..", "..www..www..", "..www..www..", "............",
    ]),
    "ic_map": ({}, [
        "..ww........", "..wwwww.....", "..wwwwwwww..", "..wwwwwwwww.", "..wwwwwwww..", "..wwwww.....",
        "..ww........", "..ww........", "..ww........", "..ww........", ".wwww.......", "wwwwww......",
    ]),
    "ic_hero": ({}, [
        "....wwww....", "...wwwwww...", "...wwwwww...", "...wwwwww...", "....wwww....", "............",
        "..wwwwwwww..", ".wwwwwwwwww.", "wwwwwwwwwwww", "wwwwwwwwwwww", "wwwwwwwwwwww", "............",
    ]),
    "ic_shop": ({}, [
        "....wwww....", "...w....w...", "...w....w...", ".wwwwwwwwww.", ".wwwwwwwwww.", ".ww.wwww.ww.",
        ".wwwwwwwwww.", ".wwwwwwwwww.", ".wwwwwwwwww.", ".wwwwwwwwww.", ".wwwwwwwwww.", "............",
    ]),
}


def icons():
    for name, (pal, rows) in ICONS.items():
        save(name, grid(rows, pal))
    # An empty star is the gold one with its fill swapped for slate.
    save("ic_star_off", grid(ICONS["ic_star"][1], {"Y": "#3A3560", "y": "#2E2A4F", "d": "#2E2A4F"}))


# ---- Exercise pictograms: two-frame stick figures ---------------------------------------------

def figure(head, bones, ground=True):
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    if ground:
        d.line([(1, 21), (22, 21)], fill=(255, 255, 255, 90), width=1)
    for a, b in bones:
        d.line([a, b], fill=(255, 255, 255, 255), width=2)
    hx, hy = head
    d.ellipse([hx - 2, hy - 2, hx + 2, hy + 2], fill=(255, 255, 255, 255))
    return img


def pictograms():
    push_up = figure((4, 9), [((7, 12), (14, 15)), ((14, 15), (21, 19)), ((7, 12), (7, 20))])
    push_down = figure((4, 14), [((7, 16), (14, 17)), ((14, 17), (21, 19)), ((7, 16), (10, 13)), ((10, 13), (8, 20))])
    save("ex_pushup", strip([push_up, push_down]))

    stand = figure((12, 3), [((12, 6), (12, 13)), ((12, 13), (12, 17)), ((12, 17), (12, 20)), ((12, 7), (10, 13))])
    squat = figure((10, 7), [((10, 10), (8, 16)), ((8, 16), (14, 16)), ((14, 16), (13, 20)), ((10, 11), (17, 11))])
    save("ex_squat", strip([stand, squat]))

    lying = figure((3, 18), [((6, 19), (13, 19)), ((13, 19), (17, 14)), ((17, 14), (21, 20))])
    sat = figure((11, 8), [((11, 11), (13, 19)), ((13, 19), (17, 14)), ((17, 14), (21, 20)), ((11, 12), (16, 13))])
    save("ex_situp", strip([lying, sat]))

    closed = figure((12, 3), [((12, 6), (12, 14)), ((12, 14), (11, 20)), ((12, 14), (13, 20)),
                              ((12, 7), (9, 13)), ((12, 7), (15, 13))])
    star = figure((12, 4), [((12, 7), (12, 14)), ((12, 14), (7, 20)), ((12, 14), (17, 20)),
                            ((12, 8), (6, 2)), ((12, 8), (18, 2))])
    save("ex_jack", strip([closed, star]))


# ---- Zone scenes -----------------------------------------------------------------------------
# Backdrops the hero and monster stand in. The ground starts at GROUND and characters are
# placed on the path, so every scene shares the same horizon.

SCENE_W, SCENE_H, GROUND = 144, 96, 62


class Canvas:
    def __init__(self, seed):
        self.img = Image.new("RGBA", (SCENE_W, SCENE_H), (0, 0, 0, 255))
        self.px = self.img.load()
        self.rng = Rng(seed)

    def put(self, x, y, color):
        if 0 <= x < SCENE_W and 0 <= y < SCENE_H:
            self.px[int(x), int(y)] = rgb(color)

    def rect(self, x0, y0, x1, y1, color):
        for y in range(int(y0), int(y1) + 1):
            for x in range(int(x0), int(x1) + 1):
                self.put(x, y, color)

    def sky(self, bands, bottom=GROUND):
        for y in range(bottom + 1):
            i = min(len(bands) - 1, y * len(bands) // (bottom + 1))
            # Dither the row just above each band change so the steps read as a gradient.
            nxt = min(len(bands) - 1, (y + 2) * len(bands) // (bottom + 1))
            for x in range(SCENE_W):
                self.put(x, y, bands[nxt] if nxt != i and (x + y) % 2 == 0 else bands[i])

    def ridge(self, base, amp, freq, color, cap=None, jag=0.0, bottom=GROUND):
        phase = self.rng.next(6.28)
        for x in range(SCENE_W):
            top = base - amp * (0.6 * math.sin(x * freq + phase) + 0.4 * math.sin(x * freq * 2.3 + phase * 2))
            top -= jag * abs(((x * freq * 3 + phase) % 2) - 1) * amp
            top = int(top)
            for y in range(top, bottom + 1):
                self.put(x, y, cap if cap and y < top + 3 and top < base - amp * 0.35 else color)

    def cloud(self, cx, cy, w, color, shade):
        for dx in range(-w, w + 1):
            h = int(3 * math.cos(dx / w * 1.4) + 1.5 + (dx % 3 == 0))
            for dy in range(-h, 2):
                self.put(cx + dx, cy + dy, shade if dy >= 0 else color)

    def pine(self, x, base, h, color, shade):
        for i in range(h):
            half = 1 + (i % 4) + i // 5
            for dx in range(-half, half + 1):
                self.put(x + dx, base - h + i, shade if dx > 0 else color)
        self.rect(x, base, x, base + 1, "#4A2E18")

    def ground(self, top, edge, body, deep, path, path_edge):
        self.rect(0, GROUND, SCENE_W, SCENE_H, body)
        self.rect(0, GROUND, SCENE_W, GROUND + 1, top)
        for x in range(SCENE_W):
            if self.rng.next() < .35:
                self.put(x, GROUND - 1, top)
            if self.rng.next() < .2:
                self.put(x, GROUND + 2, edge)
        self.rect(0, GROUND + 12, SCENE_W, GROUND + 21, path)
        self.rect(0, GROUND + 12, SCENE_W, GROUND + 12, path_edge)
        self.rect(0, GROUND + 22, SCENE_W, GROUND + 22, path_edge)
        self.rect(0, GROUND + 27, SCENE_W, SCENE_H, deep)
        for _ in range(60):
            self.put(self.rng.next(SCENE_W), GROUND + 13 + self.rng.next(8), path_edge)

    def scatter(self, n, colors, y0, y1):
        for _ in range(n):
            self.put(self.rng.next(SCENE_W), y0 + self.rng.next(y1 - y0), colors[int(self.rng.next(len(colors)))])


def scenes():
    c = Canvas(7)  # Sluggard Meadow: bright day
    c.sky(["#4FA8F0", "#63B6F5", "#7CC6F8", "#9AD6FA", "#BDE6FB"])
    c.cloud(24, 14, 11, "#FFFFFF", "#D6ECFB"); c.cloud(92, 24, 8, "#FFFFFF", "#D6ECFB"); c.cloud(128, 10, 7, "#FFFFFF", "#D6ECFB")
    c.ridge(40, 16, .055, "#7C8CC8", cap="#EEF4FF", jag=.5)
    c.ridge(50, 9, .09, "#5E78B0")
    for x in range(-2, SCENE_W + 6, 7):
        c.pine(x + int(c.rng.next(3)), GROUND - 1, 12 + int(c.rng.next(8)), "#2F7D54", "#215E3F")
    c.ground("#8EE07A", "#4FA85A", "#5DBB63", "#3F8F4E", "#D9AE7A", "#B48A58")
    c.scatter(26, ["#FFE14A", "#FF8FB0", "#FFFFFF"], GROUND + 3, GROUND + 11)
    c.scatter(30, ["#4FA85A", "#8EE07A"], GROUND + 23, SCENE_H)
    save("zone_meadow", c.img)

    c = Canvas(19)  # Cramp Caverns: glowing dark
    c.sky(["#120C24", "#181030", "#1E143C", "#261A4A", "#2E2058"])
    c.ridge(44, 12, .07, "#241A44", jag=.8)
    for x in range(0, SCENE_W, 9):   # stalactites
        h = 6 + int(c.rng.next(16))
        for i in range(h):
            half = max(0, (h - i) // 4)
            c.rect(x - half, i, x + half, i, "#0E091C")
    for _ in range(9):               # crystals
        x, h = int(c.rng.next(SCENE_W)), 4 + int(c.rng.next(7))
        col, lit = (("#5CE1FF", "#C8F6FF") if c.rng.next() < .5 else ("#B07CFF", "#E4D2FF"))
        for i in range(h):
            c.rect(x - (i > h // 3), GROUND - i, x + (i > h // 3), GROUND - i, col)
        c.rect(x, GROUND - h, x, GROUND - 2, lit)
    c.ground("#6A58A0", "#3A2E66", "#473A78", "#2C2250", "#5A4C8C", "#3E3268")
    c.scatter(18, ["#5CE1FF", "#B07CFF"], GROUND + 3, GROUND + 11)
    c.scatter(24, ["#3A2E66", "#6A58A0"], GROUND + 23, SCENE_H)
    c.scatter(22, ["#8B5CFF", "#5CE1FF"], 6, 44)
    save("zone_cavern", c.img)

    c = Canvas(31)  # Mount Burnout: volcanic dusk
    c.sky(["#2A0C2E", "#5A1436", "#96243A", "#D4502E", "#F2913D", "#FFC864"])
    c.cloud(30, 16, 10, "#6A2A48", "#4A1A38"); c.cloud(110, 22, 9, "#6A2A48", "#4A1A38")
    for x in range(SCENE_W):         # volcano cone with a glowing crater
        d = abs(x - 78)
        top = 18 + int(d * 0.85) if d > 7 else 24 - d // 3
        for y in range(top, GROUND + 1):
            c.put(x, y, "#3A1830" if (x + y) % 9 else "#4A2038")
        if d <= 7:
            c.rect(x, top - 1, x, top, "#FFB03D" if d < 5 else "#FF5A2E")
    for y in range(24, GROUND):      # lava stream
        c.rect(77 + int(2 * math.sin(y * .35)), y, 79 + int(2 * math.sin(y * .35)), y, "#FF7A2E" if y % 3 else "#FFD23D")
    c.ridge(54, 8, .11, "#2A1226", jag=.9)
    c.ground("#8A4050", "#4A2030", "#5E2A3C", "#3A1626", "#7A4A46", "#4E2A2E")
    c.scatter(26, ["#FF7A2E", "#FFD23D"], GROUND + 3, GROUND + 11)
    c.scatter(24, ["#4A2030", "#8A4050"], GROUND + 23, SCENE_H)
    c.scatter(26, ["#FFD23D", "#FF7A2E"], 4, 50)
    save("zone_mountain", c.img)


# ---- App icon --------------------------------------------------------------------------------

def default_hero():
    """The starting hero with its outline, as the app draws it."""
    from hero_parts import accessory, body, hair, outfit
    img = Image.new("RGBA", (24, 24), (0, 0, 0, 0))
    for tile in (body(0, 0), outfit(0, 0), hair(0, 0), accessory(1)):
        img.alpha_composite(tile.img)
    src = img.copy().load()
    for y in range(24):
        for x in range(24):
            near = ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1))
            if src[x, y][3] == 0 and any(0 <= i < 24 and 0 <= j < 24 and src[i, j][3] for i, j in near):
                img.putpixel((x, y), OUTLINE)
    return img


def app_icon():
    hero = default_hero()
    size = 432  # 108dp at xxxhdpi
    scale = 11
    fg = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    big = hero.resize((hero.width * scale, hero.height * scale), Image.NEAREST)
    fg.alpha_composite(big, ((size - big.width) // 2, (size - big.height) // 2))
    save("ic_launcher_foreground", fg)

    bg = Image.new("RGBA", (size, size), rgb("#1B1538"))
    d = ImageDraw.Draw(bg)
    block = size // 12
    for i in range(12):  # chunky sunburst rings, stepped like pixels
        r = (12 - i) * block // 2
        shade = rgb("#2A1F5C") if i % 2 else rgb("#231A4A")
        d.rectangle([size // 2 - r, size // 2 - r, size // 2 + r, size // 2 + r], fill=shade)
    save("ic_launcher_background", bg)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    monsters()
    icons()
    pictograms()
    scenes()
    save("hero_parts", atlas())
    app_icon()
    print(f"wrote {len(os.listdir(OUT))} images to {os.path.relpath(OUT)}")
