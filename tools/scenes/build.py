#!/usr/bin/env python3
"""Composes BuffUp's backdrops from CC0 pixel-art packs by Ansimuz (opengameart.org).

    python3 tools/scenes/build.py path/to/packs

where the folder holds the four unzipped packs:
    town/      https://opengameart.org/content/gothicvania-town
    caves/     https://opengameart.org/content/warped-caves-pixel-art-pack
    mountain/  https://opengameart.org/content/mountain-at-dusk-background
    forest/    https://opengameart.org/content/forest-background

Every scene is W x H with the walkable ground starting at GROUND, so characters line up the
same way on all of them.
"""
import glob
import json
import os
import random
import sys

from PIL import Image

PACKS = sys.argv[1] if len(sys.argv) > 1 else "packs"
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main", "res", "drawable-nodpi")
W, H, GROUND = 384, 216, 172


def find(pattern):
    hits = [p for p in glob.glob(os.path.join(PACKS, pattern), recursive=True) if "__MACOSX" not in p]
    assert hits, f"missing {pattern}"
    return Image.open(sorted(hits)[0]).convert("RGBA")


def tile_x(layer, y, width=W):
    """Repeats [layer] across [width] with its top at [y]."""
    out = Image.new("RGBA", (width, H), (0, 0, 0, 0))
    for x in range(0, width, layer.width):
        out.alpha_composite(layer, (x, y))
    return out


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def ground(img, seed, top, body, deep, path, path_edge, speck):
    """A walkable strip: a lit top edge, a worn path where characters stand, darker soil below."""
    rng = random.Random(seed)
    px = img.load()
    for y in range(GROUND, H):
        for x in range(W):
            px[x, y] = rgb(deep if y > GROUND + 34 else body)
    for x in range(W):
        for y in range(GROUND, GROUND + 2 + (rng.random() < .3)):
            px[x, y] = rgb(top)
        if rng.random() < .25:
            px[x, GROUND - 1] = rgb(top)
    for y in range(GROUND + 9, GROUND + 28):
        for x in range(W):
            px[x, y] = rgb(path_edge if y in (GROUND + 9, GROUND + 27) else path)
    for _ in range(260):
        x, y = rng.randrange(W), rng.randrange(GROUND + 10, GROUND + 27)
        px[x, y] = rgb(path_edge)
    for _ in range(140):
        x = rng.randrange(W)
        y = rng.choice([rng.randrange(GROUND + 2, GROUND + 9), rng.randrange(GROUND + 29, H)])
        px[x, y] = rgb(rng.choice(speck))
    return img


def place(img, sprite, x, bottom=GROUND + 4):
    img.alpha_composite(sprite, (x, bottom - sprite.height))


def meadow():
    img = Image.new("RGBA", (W, H))
    lift = GROUND - 160 + 8      # the pack is 160 tall; sit its treeline on our ground
    sky = find("mountain/**/layers/parallax-mountain-bg.png").resize((W, 160 + lift), Image.NEAREST)
    img.alpha_composite(sky, (0, 0))
    for name in ("montain-far", "mountains", "trees", "foreground-trees"):
        img.alpha_composite(tile_x(find(f"mountain/**/layers/parallax-mountain-{name}.png"), lift))
    return ground(img, 1, "#6FA86A", "#35704A", "#25543A", "#A88A66", "#84694C", ["#E8D27A", "#D99AB5", "#6FA86A", "#25543A"])


def cavern():
    img = Image.new("RGBA", (W, H))
    back = find("caves/**/layers/background.png")
    back = back.resize((back.width * H // back.height, H), Image.NEAREST)
    img.alpha_composite(tile_x(back, 0))
    mid = find("caves/**/layers/middleground.png")
    img.alpha_composite(tile_x(mid, GROUND - mid.height + 14))
    ground(img, 2, "#8A6FE8", "#3B2A7A", "#281B5C", "#5A45A8", "#3F2F86", ["#5CE1FF", "#C77DFF", "#8A6FE8"])
    props = lambda n: find(f"caves/**/environment/props/{n}.png")
    place(img, props("stone-head"), 18)
    place(img, props("plant-big"), 150)
    place(img, props("plant-small"), 250)
    place(img, props("stone"), 322)
    place(img, props("plant-small"), 92)
    img.alpha_composite(props("stalactite"), (60, 0))
    img.alpha_composite(props("stalactite"), (290, 0))
    return img


def forest():
    img = Image.new("RGBA", (W, H))
    for name in ("back-trees", "lights", "middle-trees", "front-trees"):
        layer = find(f"forest/**/layers/parallax-forest-{name}.png")
        layer = layer.resize((W, layer.height * W // layer.width), Image.NEAREST)
        img.alpha_composite(layer, (0, GROUND + 12 - layer.height))
    return ground(img, 3, "#C9862E", "#5A3A1C", "#3A2412", "#8A5A2A", "#6B4420", ["#F2B84B", "#C9862E", "#2A1A0C"])


def town():
    img = Image.new("RGBA", (W, H))
    img.alpha_composite(find("town/**/assets/environment/background.png"), (0, GROUND - 288 + 40))
    img.alpha_composite(find("town/**/assets/environment/middleground.png"), (0, GROUND - 288 + 70))
    atlas = find("town/**/atlas/atlas-props.png")
    frames = json.load(open(glob.glob(os.path.join(PACKS, "town/**/atlas/atlas-props.json"), recursive=True)[0]))["frames"]
    if not isinstance(frames, dict):
        frames = {f["filename"]: f for f in frames}

    def prop(name):
        r = frames[name]["frame"]
        return atlas.crop((r["x"], r["y"], r["x"] + r["w"], r["y"] + r["h"]))

    place(img, prop("house-c"), -70)
    place(img, prop("house-a"), 232)
    ground(img, 4, "#8E7A9A", "#4A3A5C", "#32263F", "#6E5E80", "#54466A", ["#8E7A9A", "#32263F", "#B7A6C2"])
    place(img, prop("street-lamp"), 168)
    place(img, prop("wagon"), 132, GROUND + 6)
    place(img, prop("barrel"), 246, GROUND + 6)
    place(img, prop("crate"), 344, GROUND + 6)
    return img


if __name__ == "__main__":
    for name, build in (("zone_meadow", meadow), ("zone_cavern", cavern), ("zone_mountain", forest), ("scene_town", town)):
        build().convert("RGB").save(os.path.join(OUT, name + ".png"), optimize=True)
        print("wrote", name)
