#!/usr/bin/env python3
"""Generates every image BuffUp ships. Run from the repo root: python3 tools/sprites/generate.py

Characters and monsters come from tools/lpc/build.py. This script makes everything else:
relics are procedural (see zzsprite.py), icons are drawn here as character grids, and exercise
pictograms are drawn with simple geometry. Backdrops come from tools/scenes/build.py.
"""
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

RELICS = {
    "r_gauntlets": (301, 0), "r_boots": (305, 25), "r_belt": (311, 350), "r_band": (318, 190),
    "r_charm": (322, 340), "r_hourglass": (327, 50), "r_coin": (333, 45), "r_lens": (340, 280),
    "r_plate": (346, 215), "r_wind": (352, 150), "r_bracer": (359, 230), "r_drum": (365, 15),
}


def relics():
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
    "ic_tower": ({}, [
        ".w.ww.ww.w..", ".wwwwwwwww..", ".wwwwwwwww..", "..wwwwwww...", "..ww.wwww...", "..wwwwwww...",
        "..wwww.ww...", "..wwwwwww...", "..www.www...", ".www...www..", ".www...www..", "wwwwwwwwwww.",
    ]),
    "ic_clock": ({}, [
        "....wwww....", "..wwwwwwww..", ".www....www.", ".ww..w...ww.", "ww...w....ww", "ww...w....ww",
        "ww...www..ww", "ww........ww", ".ww......ww.", ".www....www.", "..wwwwwwww..", "....wwww....",
    ]),
    "ic_dumbbell": ({}, [
        "............", "............", ".ww......ww.", "www......www", "www......www", "wwwwwwwwwwww",
        "wwwwwwwwwwww", "www......www", "www......www", ".ww......ww.", "............", "............",
    ]),
    "ic_gear": ({}, [
        "....wwww....", ".ww.wwww.ww.", ".wwwwwwwwww.", "..wwwwwwww..", "wwww....wwww", "wwww....wwww",
        "wwww....wwww", "wwww....wwww", "..wwwwwwww..", ".wwwwwwwwww.", ".ww.wwww.ww.", "....wwww....",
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


# ---- App icon --------------------------------------------------------------------------------

def default_hero():
    """The starting hero, flattened from the LPC layer strips (run tools/lpc/build.py first)."""
    layers = os.path.join(ROOT, "..", "assets", "hero")
    frame, cell = 160, 64
    img = Image.new("RGBA", (frame, frame), (0, 0, 0, 0))
    for name in ("body_0_0", "outfit_0_0", "hair_0_0", "hat_1"):
        img.alpha_composite(Image.open(os.path.join(layers, name + ".png")).convert("RGBA").crop((0, 0, frame, frame)))
    pad = (frame - cell) // 2
    return img.crop((pad, pad, pad + cell, pad + cell))


def app_icon():
    hero = default_hero()
    size = 432  # 108dp at xxxhdpi
    scale = 5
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
    relics()
    icons()
    pictograms()
    app_icon()
    print(f"wrote {len(os.listdir(OUT))} images to {os.path.relpath(OUT)}")
