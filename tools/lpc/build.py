#!/usr/bin/env python3
"""Builds BuffUp's character art from the Universal LPC Spritesheet Character Generator.

    git clone --filter=blob:none --no-checkout \\
        https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator lpc
    python3 tools/lpc/build.py path/to/lpc

Only the files named in the tables below are fetched. Output:
  - assets/hero/*.png   one strip per wearable layer, facing right, composited by the app
  - drawable-nodpi/mob_*_strip.png   one finished strip per monster, facing left
  - drawable-nodpi/mob_*.png   that monster standing still, for lists and map tiles
  - assets/lpc_credits.txt   the authors and licences of every sheet used

Every strip holds the same FRAMES 128px frames: stand, walk, slash, spellcast, hurt.
"""
import csv
import io
import json
import os
import subprocess
import sys

from PIL import Image

REPO = sys.argv[1] if len(sys.argv) > 1 else "lpc"
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "app", "src", "main")
HERO_OUT = os.path.join(ROOT, "assets", "hero")
MOB_OUT = os.path.join(ROOT, "res", "drawable-nodpi")

F = 160                                    # output frame size; fits oversize weapon swings
CELL = 64                                  # the character itself sits in the middle CELL pixels
ANIMS = [("walk", 9), ("slash", 6), ("spellcast", 7), ("hurt", 6)]
FRAMES = sum(n for _, n in ANIMS)          # 28
ROW_LEFT, ROW_RIGHT = 1, 3                 # LPC rows are up, left, down, right

MATERIAL_BASE = {"body": "light", "hair": "orange", "cloth": "white", "metal": "steel"}


def git(*args):
    return subprocess.run(["git", "-C", REPO, *args], capture_output=True, check=True).stdout


FILES = set(git("ls-tree", "-r", "--name-only", "HEAD").decode().split("\n"))
PALETTES = {m: json.loads(git("show", f"HEAD:palette_definitions/{m}/{m}_ulpc.json")) for m in MATERIAL_BASE}
USED = set()                               # sheet directories that ended up in the build


class Layer:
    """One LPC sheet directory, optionally recoloured from its material's base palette."""

    def __init__(self, path, material=None, to=None, base=None, variant=None, oversize=None, only=None):
        self.path = path.rstrip("/")
        self.material, self.to, self.variant = material, to, variant
        self.base = base or (MATERIAL_BASE[material] if material else None)
        self.oversize = oversize and oversize.rstrip("/")
        self.only = only                   # restrict to some animations

    def candidates(self, anim, directory=None):
        d = directory or self.path
        names = [f"spritesheets/{d}/{anim}.png"]
        for v in (self.variant, self.to, os.path.basename(d)):
            if v:
                names.append(f"spritesheets/{d}/{anim}/{v}.png")
        return [n for n in names if n in FILES]

    def wanted(self):
        out = []
        for anim, _ in ANIMS:
            out += self.candidates(anim)[:1]
        if self.oversize:
            out += [f for f in FILES if f.startswith(f"spritesheets/{self.oversize}/") and f.endswith(".png")
                    and f.count("/") == self.oversize.count("/") + 2]
        return out

    def sheet(self, anim):
        found = self.candidates(anim)
        if not found:
            return None
        img = Image.open(os.path.join(REPO, found[0])).convert("RGBA")
        # A sheet with one file per colour is already tinted; a single base sheet is recoloured.
        if self.material and self.to and found[0].endswith(f"/{anim}.png"):
            img = recolor(img, self.material, self.base, self.to)
        return img

    def oversize_sheet(self):
        if not self.oversize:
            return None
        found = sorted(f for f in FILES if f.startswith(f"spritesheets/{self.oversize}/") and f.endswith(".png")
                       and f.count("/") == self.oversize.count("/") + 2)
        return Image.open(os.path.join(REPO, found[0])).convert("RGBA") if found else None


def recolor(img, material, base, to):
    src, dst = PALETTES[material][base], PALETTES[material][to]
    table = {}
    for a, b in zip(src, dst):
        r, g, bl = (int(a[i:i + 2], 16) for i in (1, 3, 5))
        tr, tg, tb = (int(b[i:i + 2], 16) for i in (1, 3, 5))
        for dr in (-1, 0, 1):
            for dg in (-1, 0, 1):
                for db in (-1, 0, 1):
                    table.setdefault((r + dr, g + dg, bl + db), (tr, tg, tb))
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            if a and (r, g, b) in table:
                px[x, y] = table[(r, g, b)] + (a,)
    return img


def strip(layers, row):
    """Flattens [layers], in order, into one FRAMES-long strip facing [row]."""
    out = Image.new("RGBA", (FRAMES * F, F), (0, 0, 0, 0))
    for layer in layers:
        USED.add(layer.path)
        index = 0
        for anim, count in ANIMS:
            big = layer.oversize_sheet() if anim == "slash" else None
            img = None if big else layer.sheet(anim)
            if layer.only and anim not in layer.only:
                img = big = None
            for i in range(count):
                if big is not None:        # 192px frames with the character in the middle
                    size = big.height // 4
                    pad = (size - F) // 2
                    frame = big.crop((i * size + pad, row * size + pad, i * size + pad + F, row * size + pad + F))
                    out.alpha_composite(frame, ((index + i) * F, 0))
                elif img is not None and i * 64 < img.width:
                    r = row if img.height >= 256 else 0     # hurt has a single row
                    frame = img.crop((i * 64, r * 64, i * 64 + 64, r * 64 + 64))
                    out.alpha_composite(frame, ((index + i) * F + (F - CELL) // 2, (F - CELL) // 2))
            index += count
    return out


def cloth(path, to):
    return Layer(path, "cloth", to)


def metal(path, to):
    return Layer(path, "metal", to)


# ---- Hero wardrobe ---------------------------------------------------------------------------
# Index order here is the contract with HeroLook and GameData.cosmetics in the app.

BODIES = ["male", "female"]
LEGS = {"male": "male", "female": "thin"}
SKINS = ["light", "olive", "bronze", "brown"]
HAIR_STYLES = ["plain", "long", "shorthawk", "bob", "afro", "spiked", "pixie", "curly_short"]   # then bald
HAIR_COLORS = ["dark_brown", "black", "blonde", "redhead", "white", "pink"]


def outfits(b):
    t, l = b, LEGS[b]
    plate = lambda m: [metal(f"legs/armour/plate/{l}", m), metal(f"feet/armour/plate/{l}", m),
                       metal(f"torso/armour/plate/{t}", m), metal(f"arms/armour/plate/{l}", m)]
    return [
        [cloth(f"legs/shorts/shorts/{l}", "navy"), cloth(f"feet/shoes/basic/{l}", "white"),
         cloth(f"torso/clothes/sleeveless/sleeveless/{t}", "green")],
        [cloth(f"legs/pants/{l}", "white"), cloth(f"torso/clothes/longsleeve/longsleeve/{t}", "white")],
        [cloth(f"legs/pants/{l}", "slate"), cloth(f"feet/shoes/basic/{l}", "white"),
         cloth(f"torso/clothes/longsleeve/longsleeve2/{t}", "purple")],
        plate("steel"),
        [cloth(f"legs/pants/{l}", "brown"), cloth(f"feet/boots/basic/{l}", "leather"),
         Layer(f"torso/armour/leather/{t}", "cloth", "leather")],
        [cloth(f"legs/pants/{l}", "black"), cloth(f"feet/boots/basic/{l}", "black"),
         cloth(f"torso/clothes/longsleeve/longsleeve/{t}", "black")],
        plate("gold"),
    ]


HATS = [
    [],
    [cloth("hat/headband/tied/adult", "red")],
    [cloth("hat/cloth/bandana/adult", "blue")],
    [cloth("hat/cloth/leather_cap/adult", "leather")],
    [metal("hat/formal/crown/adult", "gold")],
    [metal("hat/helmet/horned/adult", "steel")],
    [cloth("hat/cloth/hood/adult", "charcoal")],
    [cloth("hat/magic/wizard/base/adult", "purple")],
]

# (front layers, behind layers)
WEAPONS = [
    ([], []),
    ([Layer("weapon/sword/dagger", variant="dagger")], [Layer("weapon/sword/dagger/behind", variant="dagger")]),
    ([Layer("weapon/sword/longsword", oversize="weapon/sword/longsword/attack_slash")],
     [Layer("weapon/sword/longsword/universal_behind", oversize="weapon/sword/longsword/attack_slash/behind")]),
    ([Layer("weapon/blunt/waraxe", oversize="weapon/blunt/waraxe/attack_slash")],
     [Layer("weapon/blunt/waraxe/behind", oversize="weapon/blunt/waraxe/attack_slash/behind")]),
    ([Layer("weapon/blunt/mace", oversize="weapon/blunt/mace/attack_slash")],
     [Layer("weapon/blunt/mace/universal_behind", oversize="weapon/blunt/mace/attack_slash/behind")]),
    ([Layer("weapon/magic/simple/foreground", variant="simple")], [Layer("weapon/magic/simple/background", variant="simple")]),
]


def hero_layers():
    """name -> layer list, for every strip the app needs."""
    out = {}
    for bi, b in enumerate(BODIES):
        for si, skin in enumerate(SKINS):
            out[f"body_{bi}_{si}"] = [Layer(f"body/bodies/{b}", "body", skin), Layer(f"head/heads/human/{b}", "body", skin)]
        for oi, layers in enumerate(outfits(b)):
            out[f"outfit_{bi}_{oi}"] = layers
    for hi, style in enumerate(HAIR_STYLES):
        for ci, color in enumerate(HAIR_COLORS):
            out[f"hair_{hi}_{ci}"] = [Layer(f"hair/{style}/adult", "hair", color)]
    for i, layers in enumerate(HATS):
        if layers:
            out[f"hat_{i}"] = layers
    for i, (front, behind) in enumerate(WEAPONS):
        if front:
            out[f"weapon_{i}_front"] = front
            out[f"weapon_{i}_behind"] = behind
    return out


# ---- Monsters --------------------------------------------------------------------------------

def creature(head, skin, body="male", head_base=None, wings=None, extra=()):
    legs = LEGS.get(body, "male")
    layers = []
    if wings:
        layers.append(Layer(f"body/wings/{wings[0]}/bg", variant=wings[1]))
    if body == "skeleton":
        layers += [Layer("body/bodies/skeleton"), Layer(f"head/heads/{head}")]
    else:
        layers += [Layer(f"body/bodies/{body}", "body", skin), Layer(f"head/heads/{head}", "body", skin, base=head_base)]
    layers += [x(body, legs) if callable(x) else x for x in extra]
    if wings:
        layers.append(Layer(f"body/wings/{wings[0]}/fg", variant=wings[1]))
    return layers


def weapon(i):
    front, behind = WEAPONS[i]
    return behind, front


def armed(layers, i):
    behind, front = weapon(i)
    return behind + layers + front


pants = lambda color: (lambda b, l: cloth(f"legs/pants/{l}", color))
shorts = lambda color: (lambda b, l: cloth(f"legs/shorts/shorts/{l}", color))
vest = lambda color: (lambda b, l: cloth(f"torso/clothes/sleeveless/sleeveless/{b}", color))
shirt = lambda color: (lambda b, l: cloth(f"torso/clothes/longsleeve/longsleeve/{b}", color))
plate = lambda m: (lambda b, l: metal(f"torso/armour/plate/{b}", m))
leather = lambda b, l: Layer(f"torso/armour/leather/{b}", "cloth", "leather")

MOBS = {
    "mob_goblin": armed(creature("goblin/adult", "green", head_base="green", extra=[shorts("brown")]), 1),
    "mob_imp": creature("goblin/adult", "lavender", head_base="green", wings=("bat/adult", "purple"), extra=[shorts("black")]),
    "mob_boar": armed(creature("boarman/adult", "fur_brown", head_base="fur_brown", extra=[pants("walnut"), leather]), 4),
    "mob_rat": armed(creature("rat/adult", "fur_grey", head_base="fur_grey", extra=[shorts("maroon"), vest("tan")]), 1),
    "mob_troll": armed(creature("troll/adult", "pale_green", head_base="green", extra=[shorts("brown")]), 4),
    "mob_vampire": creature("vampire/adult", "light", wings=("bat/adult", "black"), extra=[pants("black"), shirt("maroon")]),
    "mob_zombie": creature("zombie/adult", "zombie_green", head_base="zombie_green", extra=[pants("slate"), vest("gray")]),
    "mob_skeleton": armed(creature("skeleton/adult", None, body="skeleton"), 2),
    "mob_pig": armed(creature("pig/adult", "light", extra=[pants("blue"), vest("white")]), 4),
    "mob_minotaur": armed(creature("minotaur/male", "fur_copper", head_base="fur_brown", extra=[shorts("maroon"), plate("bronze")]), 3),
    "mob_drake": armed(creature("lizard/male", "blue", head_base="green", wings=("lizard/adult", "blue"), extra=[shorts("navy")]), 2),
    "mob_orc": armed(creature("orc/male", "dark_green", head_base="green", extra=[pants("brown"), plate("iron")]), 3),
    "mob_franken": creature("frankenstein/adult", "zombie", head_base="zombie_green", extra=[pants("charcoal"), shirt("gray")]),
    "mob_reaper": armed(creature("skeleton/adult", None, body="skeleton", extra=[cloth("hat/cloth/hood/adult", "black")]), 2),
    "mob_titan": armed(creature("wolf/male", "fur_white", head_base="fur_brown", wings=("feathered/adult", "white"),
                                extra=[pants("navy"), plate("gold")]), 3),
    "mob_dummy": creature("jack/adult", "light", extra=[pants("brown"), shirt("orange")]),
}


def credits():
    rows = csv.DictReader(io.StringIO(git("show", "HEAD:CREDITS.csv").decode()))
    used = {}
    for row in rows:
        name = row.get("filename", "")
        if any(name.startswith(p + "/") or name.startswith(p + ".") for p in USED):
            key = (row.get("authors", ""), row.get("licenses", ""))
            used.setdefault(key, set()).update(u for u in row.get("urls", "").split(",") if u.strip())
    lines = [
        "BuffUp's characters and monsters are built from the Universal LPC Spritesheet",
        "Character Generator (https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator).",
        "Sprites by the artists below, used under the licences listed with each group",
        "(CC-BY-SA 3.0, GPL 3.0 and/or OGA-BY 3.0). Colours were changed with the project's palettes.",
        "",
    ]
    for (authors, licenses), urls in sorted(used.items()):
        lines += [f"Authors: {authors}", f"Licences: {licenses}"] + [f"  {u.strip()}" for u in sorted(urls)] + [""]
    return "\n".join(lines)


def main():
    hero = hero_layers()
    wanted = set()
    for layers in list(hero.values()) + list(MOBS.values()):
        for layer in layers:
            wanted.update(layer.wanted())
    for i in range(0, len(wanted), 400):       # fetch every needed sheet in a few round trips
        git("checkout", "HEAD", "--", *sorted(wanted)[i:i + 400])

    os.makedirs(HERO_OUT, exist_ok=True)
    for name, layers in hero.items():
        strip(layers, ROW_RIGHT).save(os.path.join(HERO_OUT, name + ".png"), optimize=True)
    for name, layers in MOBS.items():
        frames = strip(layers, ROW_LEFT)
        frames.save(os.path.join(MOB_OUT, name + "_strip.png"), optimize=True)
        pad = (F - CELL) // 2
        frames.crop((pad, pad, pad + CELL, pad + CELL)).save(os.path.join(MOB_OUT, name + ".png"), optimize=True)
    with open(os.path.join(ROOT, "assets", "lpc_credits.txt"), "w") as f:
        f.write(credits())
    missing = [l.path for layers in list(hero.values()) + list(MOBS.values()) for l in layers if not l.wanted()]
    print(f"{len(hero)} hero layers, {len(MOBS)} monsters, {len(wanted)} sheets")
    if missing:
        print("no sheets found for:", *sorted(set(missing)), sep="\n  ")


if __name__ == "__main__":
    main()
