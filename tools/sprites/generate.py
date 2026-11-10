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


HERO_PAL = {"s": "#F2B98A", "d": "#D08A58", "h": "#4A2E18", "b": "#FF4D6D",
            "t": "#C6FF3D", "T": "#86C21A", "p": "#3D4A9F", "k": "#262338"}

HERO_IDLE = [
    "................",
    ".....oooooo.....",
    "....ohhhhhho....",
    "...obbbbbbbboo..",
    "...ossssssssobo.",
    "...oswossowso.o.",
    "...ossssssdso...",
    "..ooossddsoooo..",
    ".osssotttttosso.",
    ".osdsottttTosdo.",
    ".ossdottttTosso.",
    "..ooootttTTooo..",
    ".....oppppo.....",
    ".....opoopo.....",
    "....okko.okko...",
    "....ooo..ooo....",
]

HERO_FLEX = [
    "................",
    ".....oooooo.....",
    ".oo.ohhhhhho.oo.",
    "osso bbbbbbbossо".replace(" ", "o").replace("о", "o"),
    "ossoossssssoosso",
    "osdooswoswsoodso",
    ".ossossssdsosso.",
    "..ossossdsosso..",
    "...oootttttoo...",
    ".....ottttTo....",
    ".....ottttTo....",
    ".....otttTTo....",
    ".....oppppo.....",
    ".....opoopo.....",
    "....okko.okko...",
    "....ooo..ooo....",
]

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
    save("hero", strip([grid(HERO_IDLE, HERO_PAL), grid(HERO_FLEX, HERO_PAL)]))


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


# ---- Zone banners ----------------------------------------------------------------------------

def banner(name, seed, sky, far, near, dots):
    w, h = 72, 24
    rng = Rng(seed)
    img = Image.new("RGBA", (w, h), rgb(sky[0]))
    px = img.load()
    for y in range(h):
        c = rgb(sky[min(len(sky) - 1, y * len(sky) // h)])
        for x in range(w):
            px[x, y] = c
    for _ in range(18):
        px[int(rng.next(w)), int(rng.next(h * .55))] = rgb(dots)
    for color, base, amp, freq, phase in ((far, 13, 5, .23, rng.next(6)), (near, 18, 3, .41, rng.next(6))):
        for x in range(w):
            top = int(base - amp * math.sin(x * freq + phase) - 2 * math.sin(x * freq * 2.7 + phase))
            for y in range(max(0, top), h):
                px[x, y] = rgb(color)
    save(name, img)


def banners():
    banner("zone_meadow", 11, ["#2B6CB0", "#3B82C4", "#63A4D8"], "#2F8F4E", "#1F6B3A", "#FFFFFF")
    banner("zone_cavern", 22, ["#120C24", "#1B1236", "#27194A"], "#3A2A66", "#22183F", "#8B5CFF")
    banner("zone_mountain", 33, ["#3B0F2B", "#7A1E2E", "#D9542B"], "#4A2233", "#2A1322", "#FFE14A")


# ---- App icon --------------------------------------------------------------------------------

def app_icon():
    hero = grid(HERO_FLEX, HERO_PAL)
    size = 432  # 108dp at xxxhdpi
    scale = 14
    fg = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    big = hero.resize((16 * scale, 16 * scale), Image.NEAREST)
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
    banners()
    app_icon()
    print(f"wrote {len(os.listdir(OUT))} images to {os.path.relpath(OUT)}")
