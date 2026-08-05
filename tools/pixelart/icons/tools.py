"""Tools.

The seven pickaxes are a progression, not a palette swap: each tier changes the
head *shape* (blunt -> blocky -> crescent -> ornate -> faceted -> jagged ->
winged) so a player can read their upgrade at a glance in a hotbar.
"""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

T = "tools"


def _handle(c, ramp="wood", x0=7, y0=27, x1=18, y1=14, width=3):
    c.line(x0, y0, x1, y1, ramp, BASE, width=width)
    c.px(x0 + 1, y0 - 1, ramp, SHADOW, lock=True)


def _grip(c, ramp="leather", x=9, y=24):
    """Wrapped grip near the butt of the haft."""
    for i in range(3):
        c.line(x + i, y + i + 1, x + i + 2, y + i - 1, ramp, BASE)


@icon(T, "Wooden Pickaxe")
def wooden_pickaxe(c):
    _handle(c, "wood")
    # short, blunt, slightly lopsided head -- clearly the starter tool
    c.poly([(6, 14), (11, 9), (16, 7), (22, 9), (26, 14),
            (23, 15), (20, 12), (16, 11), (12, 12), (9, 15)], "wood_light")
    c.rect(14, 11, 18, 15, "wood_dark")


@icon(T, "Stone Pickaxe")
def stone_pickaxe(c):
    _handle(c, "wood")
    # blocky, chipped, stepped silhouette
    c.rect(5, 11, 27, 14, "stone")
    c.rect(8, 8, 24, 11, "stone")
    c.rect(12, 6, 20, 8, "stone")
    c.rect(3, 13, 6, 16, "stone")
    c.rect(26, 13, 29, 16, "stone")
    c.clear_rect(13, 12, 19, 14)
    c.rect(13, 11, 19, 15, "stone_dark")
    c.px(9, 9, "stone", HILITE, lock=True)


@icon(T, "Iron Pickaxe")
def iron_pickaxe(c):
    _handle(c, "wood")
    c.poly([(3, 14), (9, 7), (16, 5), (23, 7), (29, 14),
            (26, 15), (21, 10), (16, 9), (11, 10), (6, 15)], "iron")
    c.rect(13, 9, 19, 15, "steel")
    c.line(5, 13, 10, 9, "iron", HILITE, lock=True)


@icon(T, "Golden Pickaxe")
def golden_pickaxe(c):
    _handle(c, "wood_dark")
    _grip(c, "brass")
    # flared, ornate tips
    c.poly([(2, 15), (8, 7), (16, 4), (24, 7), (30, 15),
            (26, 16), (21, 10), (16, 9), (11, 10), (6, 16)], "gold")
    c.rect(2, 12, 5, 16, "gold")
    c.rect(27, 12, 30, 16, "gold")
    c.rect(13, 8, 19, 15, "gold_deep")
    c.rect(15, 10, 17, 13, "ruby")
    c.line(6, 13, 11, 9, "gold", HILITE, lock=True)


@icon(T, "Diamond Pickaxe")
def diamond_pickaxe(c):
    _handle(c, "steel")
    _grip(c, "cloth_blue")
    # crystalline head built from flat facets
    c.poly([(3, 13), (10, 6), (16, 4), (22, 6), (29, 13),
            (25, 16), (21, 10), (16, 8), (11, 10), (7, 16)], "diamond")
    c.facet([(10, 6), (16, 4), (16, 8), (11, 10)], "diamond", HILITE)
    c.facet([(16, 4), (22, 6), (21, 10), (16, 8)], "diamond", LIGHT)
    c.facet([(22, 6), (29, 13), (25, 16), (21, 10)], "diamond", SHADOW)
    c.rect(14, 8, 18, 15, "steel")
    c.px(16, 11, "diamond", HILITE, lock=True)


@icon(T, "Ruby Pickaxe")
def ruby_pickaxe(c):
    _handle(c, "ink")
    _grip(c, "gold_deep")
    # jagged, shard-like head
    c.poly([(2, 16), (6, 8), (10, 12), (13, 4), (16, 9),
            (19, 4), (22, 12), (26, 8), (30, 16),
            (24, 16), (20, 12), (16, 13), (12, 12), (8, 16)], "ruby")
    c.facet([(13, 4), (16, 9), (13, 11)], "ruby", HILITE)
    c.facet([(19, 4), (22, 12), (19, 11), (17, 9)], "ruby", SHADOW)
    c.rect(14, 11, 18, 16, "gold_deep")
    c.px(15, 13, "gold", HILITE, lock=True)


@icon(T, "Mythic Pickaxe")
def mythic_pickaxe(c):
    _handle(c, "magic_deep")
    _grip(c, "gold")
    # winged head with an energy core
    c.poly([(2, 12), (8, 5), (16, 3), (24, 5), (30, 12),
            (25, 17), (21, 9), (16, 8), (11, 9), (7, 17)], "magic")
    c.poly([(2, 12), (7, 8), (7, 17)], "magic_deep")
    c.poly([(30, 12), (25, 8), (25, 17)], "magic_deep")
    c.rect(13, 8, 19, 16, "gold")
    c.disc(16, 12, 2.6, "aqua", HILITE, lock=True)
    c.disc(16, 12, 1.4, "white", HILITE, lock=True)
    for x, y in ((4, 20), (28, 20), (16, 1), (24, 22)):
        c.px(x, y, "aqua", LIGHT, lock=True)


@icon(T, "Wooden Axe")
def wooden_axe(c):
    _handle(c, "wood", 9, 29, 17, 11, 3)
    # broad single bit fanning out to the right
    c.poly([(16, 5), (23, 7), (28, 13), (24, 20), (16, 22)], "iron")
    c.poly([(23, 7), (28, 13), (24, 20), (23, 18), (26, 13), (22, 9)],
           "silver", LIGHT)                     # honed cutting edge
    c.poly([(16, 8), (21, 9), (22, 17), (16, 19)], "iron", SHADOW)
    c.rect(13, 9, 17, 19, "wood_dark")          # collar over the haft
    c.line(14, 10, 14, 18, "wood_dark", OUTLINE, lock=True)
    c.px(25, 9, "silver", HILITE, lock=True)


@icon(T, "Battle Axe")
def battle_axe(c):
    # one oval, then bite the middle out top and bottom -> double bit
    c.ellipse(16, 14, 14, 9, "steel")
    c.disc(16, 1, 8, "__cut__")
    c.disc(16, 27, 8, "__cut__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__cut__":
                c.g[y][x] = None
    c.poly([(3, 11), (5, 7), (8, 6), (6, 10), (5, 15)], "silver", LIGHT)
    c.poly([(29, 11), (27, 7), (24, 6), (26, 10), (27, 15)], "silver", LIGHT)
    c.poly([(11, 7), (14, 8), (14, 21), (10, 20)], "steel", SHADOW)
    c.poly([(21, 7), (18, 8), (18, 21), (22, 20)], "steel", SHADOW)
    c.line(16, 2, 16, 30, "ink", BASE, width=3)  # haft
    c.rect(13, 10, 19, 19, "cloth_red")          # bound grip
    c.rect(14, 13, 18, 16, "gold")
    c.poly([(16, 1), (18, 4), (14, 4)], "steel")
    c.rect(14, 27, 18, 30, "leather")


@icon(T, "Chainsaw")
def chainsaw(c):
    c.poly([(16, 6), (28, 6), (30, 10), (28, 14), (16, 14)], "steel")
    c.poly([(17, 8), (27, 8), (28, 10), (27, 12), (17, 12)], "iron", SHADOW)
    for i in range(6):                           # cutting teeth
        c.px(18 + i * 2, 5, "ink", BASE)
        c.px(19 + i * 2, 15, "ink", BASE)
    c.rect(4, 9, 17, 24, "orange")               # motor housing
    c.rect(6, 12, 14, 18, "ink")
    c.rect(7, 13, 13, 16, "steel", LIGHT)
    c.rect(3, 6, 6, 12, "ink")                   # top handle
    c.rect(3, 6, 15, 8, "ink")
    c.rect(5, 20, 12, 22, "orange", SHADOW)
    c.px(8, 26, "ink", BASE)
    c.px(12, 26, "ink", BASE)
    c.px(6, 11, "orange", HILITE, lock=True)


@icon(T, "Magic Wand")
def magic_wand(c):
    c.line(6, 27, 19, 11, "wood_dark", BASE, width=3)
    c.line(8, 24, 17, 13, "magic_deep", SHADOW, lock=True)
    star = [
        "   X   ",
        "  XXX  ",
        "XXXXXXX",
        " XXXXX ",
        " XX XX ",
        " X   X ",
    ]
    c.stamp(star, {"X": ("yellow", BASE)}, 17, 3)
    c.stamp(["   X  ", "  XXX ", " XXXX "], {"X": ("yellow", HILITE)}, 17, 3)
    for x, y in ((13, 5), (28, 9), (26, 2), (11, 12), (29, 16)):
        c.px(x, y, "magic", LIGHT)
    c.px(12, 6, "white", HILITE)
    c.px(27, 10, "white", HILITE)


@icon(T, "Fishing Rod")
def fishing_rod(c):
    # tapered rod, butt bottom-left, tip top-right
    c.line(4, 28, 12, 20, "wood_dark", BASE, width=3)
    c.line(12, 20, 20, 11, "wood", BASE, width=2)
    c.line(20, 11, 25, 5, "wood_light", BASE, width=1)
    c.disc(11, 23, 3.4, "steel")                 # reel
    c.disc(11, 23, 1.4, "ink", BASE, lock=True)
    c.line(13, 25, 15, 27, "steel", BASE)        # crank
    c.px(15, 28, "cloth_red", BASE)
    for x, y in ((26, 6), (27, 9), (28, 12), (28, 16), (27, 19)):
        c.px(x, y, "white", LIGHT)               # slack line
    c.stamp(["X  ",
             "X  ",
             "X  ",
             "X X",
             " X "], {"X": ("silver", BASE)}, 25, 20)  # hook
    c.px(24, 25, "silver", HILITE)


@icon(T, "Hammer")
def hammer(c):
    c.line(16, 29, 16, 13, "wood", BASE, width=4)
    c.rect(5, 6, 25, 13, "steel")
    c.rect(7, 6, 25, 8, "iron", LIGHT)
    c.rect(21, 4, 26, 15, "steel")               # striking face
    # claw: bite a V out of the back of the head
    c.poly([(3, 13), (9, 13), (5, 7)], "steel")
    c.poly([(4, 12), (7, 12), (5, 8)], "__cut__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__cut__":
                c.g[y][x] = None
    c.line(22, 5, 22, 14, "silver", HILITE, lock=True)
    c.rect(14, 25, 19, 29, "leather")


@icon(T, "Wrench")
def wrench(c):
    c.line(11, 24, 21, 10, "iron", BASE, width=4)
    c.disc(23, 7, 5.4, "iron")                   # open jaw head
    c.disc(23, 7, 2.4, "__cut__")
    c.poly([(23, 7), (30, 2), (30, 9)], "__cut__")
    c.disc(9, 26, 4.8, "iron")                   # closed box end
    c.disc(9, 26, 2.0, "__cut__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__cut__":
                c.g[y][x] = None
    c.line(13, 22, 20, 12, "silver", HILITE, lock=True)
