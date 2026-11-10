"""Layered hero parts, drawn as rectangles on a 24x24 tile and packed into one atlas.

The app composites one tile per layer (body, outfit, hair, accessory, weapon) and adds the
outline itself, so parts here are flat colour with no border. Row and column order is the
contract with HeroLook.kt: change one and you must change the other.
"""
from PIL import Image

T = 24
SKINS = [("#F6C9A0", "#DFA273"), ("#E0A070", "#BF7B4C"), ("#B5754A", "#8F5632"), ("#7A4A2C", "#5C331C")]
HAIR_COLORS = [("#5A3418", "#3E220E"), ("#26222E", "#14111A"), ("#F2CB52", "#C99A2A"),
               ("#D9502E", "#A8341A"), ("#FF6FB5", "#C9438A")]
INK = "#181028"

# Where the torso and arms sit for each body type (inclusive x ranges).
GEO = [
    {"torso": (8, 15), "arm_l": (5, 7), "arm_r": (16, 18)},   # A: broad
    {"torso": (9, 14), "arm_l": (7, 8), "arm_r": (15, 16)},   # B: slim
]


class Tile:
    def __init__(self):
        self.img = Image.new("RGBA", (T, T), (0, 0, 0, 0))

    def rect(self, x0, y0, x1, y1, color):
        c = tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                if 0 <= x < T and 0 <= y < T:
                    self.img.putpixel((x, y), c)
        return self

    def px(self, color, *points):
        for x, y in points:
            self.rect(x, y, x, y, color)
        return self


def body(kind, skin):
    base, shade = SKINS[skin]
    g = GEO[kind]
    t = Tile()
    t.rect(8, 4, 15, 10, base).rect(15, 5, 15, 10, shade)                   # head
    t.rect(g["torso"][0], 11, g["torso"][1], 16, base)                      # torso
    t.rect(g["arm_l"][0], 11, g["arm_l"][1], 16, base)
    t.rect(g["arm_r"][0], 11, g["arm_r"][1], 16, base).rect(g["arm_r"][1], 11, g["arm_r"][1], 16, shade)
    t.rect(9, 17, 11, 21, base).rect(12, 17, 14, 21, base).rect(14, 17, 14, 21, shade)  # legs
    t.rect(9, 17, 14, 18, "#3A3F6B")                                        # base shorts
    t.px(INK, (10, 7), (10, 8), (13, 7), (13, 8))                           # eyes
    t.px("#FFFFFF", (10, 7), (13, 7))
    t.px(INK, (10, 8), (13, 8))
    if kind == 1:
        t.px(INK, (9, 6), (14, 6))                                          # lashes
        t.px("#E8607A", (11, 10), (12, 10))                                 # lips
        t.px("#F09A9A", (9, 9), (14, 9))                                    # blush
    else:
        t.px(shade, (11, 10), (12, 10))
        t.px(shade, (9, 5), (10, 5), (13, 5), (14, 5))                      # brow
    return t


def hair(style, color):
    c, d = HAIR_COLORS[color]
    t = Tile()
    if style == 0:    # short
        t.rect(8, 3, 15, 5, c).rect(8, 3, 15, 3, d).px(c, (8, 6), (15, 6))
    elif style == 1:  # long
        t.rect(8, 3, 15, 5, c).rect(7, 4, 7, 13, c).rect(16, 4, 16, 13, d).px(c, (8, 6), (15, 6))
        t.rect(8, 3, 15, 3, d)
    elif style == 2:  # mohawk
        t.rect(11, 0, 12, 5, c).rect(12, 0, 12, 5, d).rect(10, 2, 13, 4, c).rect(13, 2, 13, 4, d)
    elif style == 3:  # top knot
        t.rect(8, 3, 15, 5, c).rect(11, 0, 12, 2, c).rect(10, 1, 13, 1, c).px(d, (13, 1), (12, 2))
        t.px(c, (8, 6), (15, 6))
    elif style == 4:  # curly
        t.rect(7, 2, 16, 5, c).rect(8, 1, 15, 1, c).px(c, (7, 6), (16, 6), (7, 7), (16, 7))
        t.px(d, (9, 2), (12, 3), (14, 2), (16, 4), (7, 5), (10, 4))
    return t


def outfit(kind, body_kind):
    g = GEO[body_kind]
    (tx0, tx1), (lx0, lx1), (rx0, rx1) = g["torso"], g["arm_l"], g["arm_r"]
    t = Tile()

    def torso(c, d, y0=11, y1=16):
        t.rect(tx0, y0, tx1, y1, c).rect(tx1, y0, tx1, y1, d)

    def sleeves(c, d, y1):
        t.rect(lx0, 11, lx1, y1, c).rect(rx0, 11, rx1, y1, c).rect(rx1, 11, rx1, y1, d)

    def pants(c, d, y1=20):
        t.rect(9, 17, 11, y1, c).rect(12, 17, 14, y1, c).rect(14, 17, 14, y1, d)

    def shoes(c):
        t.rect(8, 21, 11, 22, c).rect(12, 21, 15, 22, c)

    if kind == 0:    # tank top
        torso("#C6FF3D", "#86C21A")
        pants("#3D4A9F", "#2C367A", 18); shoes("#F2F2F2")
    elif kind == 1:  # karate gi
        torso("#F4F1E8", "#CFC9B8"); sleeves("#F4F1E8", "#CFC9B8", 13)
        t.rect(tx0, 15, tx1, 15, "#222028"); pants("#F4F1E8", "#CFC9B8", 21)
        t.rect(11, 11, 12, 13, "#DFA273")
    elif kind == 2:  # hoodie
        torso("#8B5CFF", "#6A3FD6"); sleeves("#8B5CFF", "#6A3FD6", 15)
        t.rect(tx0 + 2, 14, tx1 - 2, 15, "#6A3FD6"); pants("#5B5F73", "#44475A"); shoes("#F2F2F2")
    elif kind == 3:  # knight armour
        torso("#B8C4D6", "#8794AB"); sleeves("#8794AB", "#66728A", 12)
        t.rect(tx0, 11, tx1, 11, "#FFC83D").rect(11, 12, 12, 15, "#FFC83D")
        pants("#4A5068", "#363B50", 19); t.rect(8, 20, 11, 22, "#7A4A2C").rect(12, 20, 15, 22, "#7A4A2C")
    elif kind == 4:  # tracksuit
        torso("#E0304A", "#B01E36"); sleeves("#E0304A", "#B01E36", 15)
        t.rect(lx0, 11, lx0, 15, "#FFFFFF").rect(rx1, 11, rx1, 15, "#FFFFFF")
        pants("#E0304A", "#B01E36"); t.rect(9, 17, 9, 20, "#FFFFFF").rect(14, 17, 14, 20, "#FFFFFF")
        shoes("#F2F2F2")
    elif kind == 5:  # ninja
        torso("#2A2836", "#1A1822"); sleeves("#2A2836", "#1A1822", 15)
        t.rect(tx0, 15, tx1, 15, "#E0304A"); pants("#2A2836", "#1A1822", 21)
        t.rect(8, 9, 15, 10, "#2A2836")
    elif kind == 6:  # champion gold
        torso("#FFC83D", "#D99A1A"); t.rect(tx0, 15, tx1, 16, "#7A2E8F").rect(11, 15, 12, 16, "#FFE98A")
        pants("#7A2E8F", "#5A1F6B", 18); t.rect(8, 20, 11, 22, "#FFC83D").rect(12, 20, 15, 22, "#FFC83D")
    return t


def accessory(kind):
    t = Tile()
    if kind == 1:    # headband
        t.rect(8, 5, 15, 5, "#FF4D6D").px("#FF4D6D", (16, 5), (17, 6), (17, 7))
    elif kind == 2:  # cap
        t.rect(8, 2, 15, 4, "#3D7BFF").rect(8, 2, 15, 2, "#6FA0FF").rect(12, 5, 18, 5, "#2C5BC4")
    elif kind == 3:  # shades
        t.rect(9, 7, 11, 8, "#14111A").rect(12, 7, 14, 8, "#14111A").rect(8, 7, 15, 7, "#14111A")
        t.px("#6FA0FF", (9, 7), (12, 7))
    elif kind == 4:  # crown
        t.rect(9, 2, 14, 3, "#FFC83D").px("#FFC83D", (9, 1), (11, 1), (12, 1), (14, 1))
        t.px("#FF4D6D", (11, 3), (12, 3)).px("#FFE98A", (9, 2), (14, 2))
    elif kind == 5:  # horned helm
        t.rect(8, 2, 15, 5, "#8794AB").rect(8, 2, 15, 2, "#B8C4D6").rect(11, 5, 12, 7, "#8794AB")
        t.px("#F4F1E8", (7, 3), (6, 2), (6, 1), (16, 3), (17, 2), (17, 1))
    elif kind == 6:  # headphones
        t.rect(8, 2, 15, 2, "#2A2836").rect(6, 6, 7, 9, "#5CE1FF").rect(16, 6, 17, 9, "#5CE1FF")
        t.px("#2A2836", (7, 3), (7, 4), (7, 5), (16, 3), (16, 4), (16, 5))
    elif kind == 7:  # halo
        t.rect(9, 0, 14, 0, "#FFE98A").px("#FFC83D", (8, 1), (15, 1))
    return t


def weapon(kind, body_kind):
    g = GEO[body_kind]
    (lx0, lx1), (rx0, rx1) = g["arm_l"], g["arm_r"]
    hx = rx1 + 1  # column just outside the right hand
    t = Tile()
    if kind == 1:    # boxing gloves
        t.rect(lx0 - 1, 14, lx1, 17, "#E0304A").rect(rx0, 14, rx1 + 1, 17, "#E0304A")
        t.rect(lx0 - 1, 14, lx1, 14, "#FF6F84").rect(rx0, 14, rx1 + 1, 14, "#FF6F84")
    elif kind == 2:  # sword
        t.rect(hx, 4, hx + 1, 14, "#E8EEF7").rect(hx + 1, 5, hx + 1, 14, "#AEB9CC").px("#E8EEF7", (hx, 3))
        t.rect(hx - 1, 15, hx + 2, 15, "#FFC83D").rect(hx, 16, hx + 1, 17, "#7A4A2C")
    elif kind == 3:  # hammer
        t.rect(hx, 8, hx, 18, "#7A4A2C").rect(hx - 2, 4, hx + 3, 8, "#8794AB")
        t.rect(hx - 2, 4, hx + 3, 4, "#B8C4D6").rect(hx + 3, 5, hx + 3, 8, "#66728A")
    elif kind == 4:  # dumbbell
        t.rect(hx - 1, 15, hx + 3, 15, "#B8C4D6").rect(hx - 1, 13, hx - 1, 17, "#44475A")
        t.rect(hx + 3, 13, hx + 3, 17, "#44475A").rect(hx + 4, 14, hx + 4, 16, "#2A2836")
    elif kind == 5:  # staff
        t.rect(hx, 6, hx, 21, "#7A4A2C").rect(hx - 1, 2, hx + 1, 5, "#5CE1FF")
        t.px("#FFFFFF", (hx - 1, 2)).px("#2FA8D8", (hx + 1, 5), (hx + 1, 4))
    return t


HAIR_STYLES, OUTFITS, ACCESSORIES, WEAPONS = 5, 7, 8, 6
COLS = 8


def atlas():
    rows = []
    rows.append([body(k, s) for k in range(2) for s in range(4)])
    for style in range(HAIR_STYLES):
        rows.append([hair(style, c) for c in range(len(HAIR_COLORS))])
    for k in range(2):
        rows.append([outfit(o, k) for o in range(OUTFITS)])
    rows.append([accessory(a) for a in range(ACCESSORIES)])
    for k in range(2):
        rows.append([weapon(w, k) for w in range(WEAPONS)])
    img = Image.new("RGBA", (COLS * T, len(rows) * T), (0, 0, 0, 0))
    for r, tiles in enumerate(rows):
        for c, tile in enumerate(tiles):
            img.paste(tile.img, (c * T, r * T))
    return img
