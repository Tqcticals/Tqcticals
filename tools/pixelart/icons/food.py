"""Food and potions -- consumables."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

FD = "food"
PO = "potions"


# -------------------------------------------------------------------- food
@icon(FD, "Hamburger")
def hamburger(c):
    c.ellipse(16, 10, 12, 6, "bread")            # crown bun
    c.clear_rect(0, 11, 31, 31)
    c.ellipse(16, 10, 12, 6, "bread")
    for x, y in ((10, 6), (16, 5), (21, 7), (13, 8)):        # sesame
        c.px(x, y, "cream", HILITE, lock=True)
    c.rect(4, 11, 28, 13, "leaf")                # lettuce
    c.px(6, 13, "leaf_light", LIGHT, lock=True)
    c.px(20, 13, "leaf_light", LIGHT, lock=True)
    c.rect(5, 13, 27, 17, "meat")                # patty
    c.rect(5, 13, 27, 14, "meat", LIGHT)
    c.rect(6, 17, 26, 19, "cheese")              # cheese
    c.poly([(8, 19), (11, 22), (14, 19)], "cheese")
    c.poly([(19, 19), (22, 22), (25, 19)], "cheese")
    c.ellipse(16, 22, 11, 4, "bread")            # heel bun
    c.rect(5, 24, 27, 25, "bread", SHADOW)


@icon(FD, "Pizza")
def pizza(c):
    slice_ = [(16, 3), (29, 27), (3, 27)]
    c.poly(slice_, "cheese")
    c.poly([(16, 3), (22, 14), (10, 14)], "cheese", LIGHT)
    c.rect(3, 25, 29, 28, "bread")               # crust
    c.rect(3, 25, 29, 26, "bread", LIGHT)
    for x, y in ((16, 10), (11, 18), (21, 18), (16, 22), (8, 24), (24, 24)):
        c.disc(x, y, 2.2, "meat", BASE, lock=True)           # pepperoni
        c.px(x - 1, y - 1, "meat", LIGHT, lock=True)
    for x, y in ((13, 14), (19, 15), (16, 19)):
        c.px(x, y, "leaf", BASE, lock=True)      # basil
    c.px(15, 6, "cheese", HILITE, lock=True)


@icon(FD, "Cake")
def cake(c):
    c.rect(4, 14, 28, 27, "cream")               # sponge
    c.rect(4, 18, 28, 20, "choco", SHADOW)       # filling
    c.rect(4, 11, 28, 15, "pink")                # frosting
    for x in range(5, 28, 4):                    # drips
        c.rect(x, 15, x + 1, 17, "pink")
    c.rect(4, 11, 28, 12, "pink", LIGHT)
    c.rect(4, 26, 28, 28, "linen", SHADOW)       # plate
    c.rect(15, 4, 17, 11, "cloth_blue")          # candle
    c.rect(15, 6, 17, 8, "white")
    c.poly([(16, 1), (18, 4), (16, 6), (14, 4)], "flame")
    c.px(16, 3, "flame_hot", HILITE, lock=True)
    for x, y in ((8, 13), (20, 13), (25, 14)):
        c.px(x, y, "ruby", BASE, lock=True)      # sprinkles


@icon(FD, "Donut")
def donut(c):
    c.disc(16, 17, 12, "bread")
    c.disc(16, 15, 12, "pink")                   # glaze slumping over the top
    c.disc(16, 17, 4.5, "__hole__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__hole__":
                c.g[y][x] = None
    c.disc(16, 15, 11.4, "pink", BASE, lock=True)
    c.ring(16, 15, 11.4, 2, "pink", LIGHT, lock=True)
    c.disc(16, 17, 6.4, "pink", SHADOW, lock=True)
    c.disc(16, 17, 5.2, "__hole__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__hole__":
                c.g[y][x] = None
    for x, y, ramp in ((10, 9, "cloth_blue"), (20, 8, "leaf"), (24, 15, "yellow"),
                       (8, 18, "cloth_red"), (18, 23, "magic"), (12, 22, "aqua"),
                       (23, 21, "cloth_red"), (15, 6, "leaf_light")):
        c.rect(x, y, x + 1, y, ramp, LIGHT, lock=True)       # sprinkles


@icon(FD, "Apple")
def food_apple(c):
    # snack apple: shinier, with a bite taken out
    c.sphere(16, 18, 11, "red")
    c.disc(26, 13, 5, "__bite__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__bite__":
                c.g[y][x] = None
    c.rect(15, 5, 17, 9, "wood_dark")
    c.poly([(17, 6), (24, 3), (23, 9)], "leaf")
    c.px(20, 5, "leaf_light", LIGHT, lock=True)
    c.rect(10, 13, 13, 16, "red", HILITE, lock=True)         # glossy spot


@icon(FD, "Banana")
def banana(c):
    # crescent, drawn as a thick arc between two tips
    c.poly([(5, 8), (9, 20), (20, 27), (28, 22), (26, 19), (18, 22),
            (12, 17), (9, 8)], "yellow")
    c.poly([(6, 9), (10, 19), (19, 25), (24, 22), (18, 21), (12, 16),
            (8, 9)], "yellow", LIGHT)
    c.line(9, 20, 20, 26, "wheat", SHADOW, lock=True)
    c.rect(5, 5, 9, 9, "leaf_dark")              # stem
    c.poly([(26, 19), (29, 21), (28, 24)], "choco", SHADOW)  # tip
    c.px(7, 11, "yellow", HILITE, lock=True)


@icon(FD, "Fish")
def fish(c):
    c.ellipse(15, 16, 11, 7, "water")            # body
    c.poly([(25, 16), (30, 9), (30, 23)], "aqua")            # tail
    c.poly([(12, 9), (18, 5), (20, 10)], "aqua")             # dorsal
    c.poly([(12, 22), (17, 26), (19, 22)], "aqua")           # pelvic
    c.ellipse(13, 14, 8, 3.5, "aqua", LIGHT, lock=True)      # belly-up sheen
    c.disc(8, 15, 2, "white", BASE, lock=True)               # eye
    c.px(7, 15, "ink", OUTLINE, lock=True)
    c.line(19, 11, 19, 21, "water", SHADOW, lock=True)       # gill line
    for x, y in ((17, 17), (21, 15), (19, 19)):
        c.px(x, y, "water", SHADOW, lock=True)   # scales


@icon(FD, "Steak")
def steak(c):
    c.poly([(6, 8), (18, 5), (27, 11), (26, 21), (14, 26), (5, 19)], "meat")
    c.poly([(8, 9), (18, 7), (24, 12), (22, 18), (13, 23), (7, 16)],
           "meat", LIGHT)                        # lit upper face
    for ax, ay, bx, by in ((10, 12, 20, 10), (10, 17, 21, 15), (11, 21, 21, 19)):
        c.line(ax, ay, bx, by, "meat_dark", SHADOW, lock=True)   # grill marks
    c.poly([(5, 19), (14, 26), (13, 23), (7, 16)], "cream")      # fat rim
    c.poly([(23, 8), (29, 10), (29, 15), (24, 13)], "bone")      # bone
    c.px(26, 11, "bone", HILITE, lock=True)
    c.px(10, 10, "meat", HILITE, lock=True)


# ----------------------------------------------------------------- potions
def _flask(c, liquid, shape="round"):
    """Shared glassware so the six potions read as one shelf of brews."""
    c.rect(13, 3, 18, 6, "wood_dark")            # cork
    c.rect(13, 3, 15, 6, "wood", LIGHT)
    c.rect(14, 6, 17, 11, "glass", LIGHT)        # neck
    if shape == "round":
        c.sphere(16, 20, 9.5, "glass")
        c.disc(16, 21, 8, liquid, BASE, lock=True)
        c.sphere(16, 21, 7.6, liquid)
    elif shape == "conical":
        c.poly([(14, 10), (18, 10), (27, 27), (5, 27)], "glass", LIGHT)
        c.poly([(11, 18), (21, 18), (26, 26), (6, 26)], liquid)
        c.poly([(11, 18), (21, 18), (22, 21), (10, 21)], liquid, LIGHT)
    elif shape == "square":
        c.rect(8, 11, 24, 27, "glass", LIGHT)
        c.rect(9, 16, 23, 26, liquid)
        c.rect(9, 16, 23, 17, liquid, LIGHT)
    c.px(11, 16, "white", HILITE, lock=True)     # glass catchlight
    c.px(11, 17, "white", HILITE, lock=True)


MARKS = {
    "cross": ["  XXX  ", "  XXX  ", "XXXXXXX", "XXXXXXX",
              "XXXXXXX", "  XXX  ", "  XXX  "],
    "bolt": ["   XX", "  XX ", " XX  ", "XXXXX",
             "XXXX ", "  XX ", " XX  ", "XX   "],
    "clover": [" XX XX ", "XXXXXXX", "XXXXXXX", " XXXXX ",
               "XXXXXXX", " XX XX ", "   X   "],
    "pick": ["XX     XX", " XX   XX ", "  XXXXX  ", "   XXX   ",
             "    X    ", "    X    ", "    X    "],
    "sprout": ["X     X", "XX   XX", " XX XX ", "  XXX  ",
               "   X   ", "   X   ", "   X   "],
}


def _mark(c, name, cy):
    """Stamp a bold white emblem centred in the flask body."""
    g = MARKS[name]
    c.stamp(g, {"X": ("white", HILITE)}, 16 - len(g[0]) // 2, cy - len(g) // 2)


@icon(PO, "Health Potion")
def health_potion(c):
    _flask(c, "red", "round")
    _mark(c, "cross", 21)


@icon(PO, "Mana Potion")
def mana_potion(c):
    _flask(c, "sapphire", "conical")
    for x, y, r in ((11, 24, 1.4), (21, 25, 1.1), (15, 22, 0.9), (19, 21, 1.2)):
        c.disc(x, y, r, "white", HILITE, lock=True)          # rising bubbles
    c.px(16, 15, "aqua", LIGHT, lock=True)
    c.px(19, 13, "aqua", LIGHT, lock=True)


@icon(PO, "Speed Potion")
def speed_potion(c):
    _flask(c, "yellow", "round")
    _mark(c, "bolt", 21)


@icon(PO, "Luck Potion")
def luck_potion(c):
    _flask(c, "leaf", "square")
    _mark(c, "clover", 21)


@icon(PO, "Mining Potion")
def mining_potion(c):
    _flask(c, "copper", "square")
    _mark(c, "pick", 21)


@icon(PO, "Farming Potion")
def farming_potion(c):
    _flask(c, "leaf_light", "conical")
    _mark(c, "sprout", 22)
