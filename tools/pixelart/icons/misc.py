"""Miscellaneous items -- quest props, elements and collectibles."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

M = "misc"


@icon(M, "Key")
def key(c):
    c.ring(9, 10, 7, 2.6, "gold")                # bow
    c.disc(9, 10, 2.6, "__hole__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__hole__":
                c.g[y][x] = None
    c.line(13, 14, 25, 26, "gold", BASE, width=3)            # shank
    c.rect(20, 24, 24, 26, "gold")               # bit
    c.rect(23, 20, 25, 24, "gold")
    c.px(5, 7, "gold", HILITE, lock=True)
    c.px(16, 18, "gold", HILITE, lock=True)


@icon(M, "Treasure Chest")
def treasure_chest(c):
    c.rect(3, 16, 28, 28, "wood_dark")           # body
    c.poly([(3, 16), (5, 8), (26, 8), (28, 16)], "wood")     # open lid
    c.rect(5, 10, 26, 15, "gold", SHADOW)        # spilling loot
    for x, y in ((8, 12), (14, 11), (20, 12), (23, 13), (11, 14), (17, 14)):
        c.disc(x, y, 1.8, "gold", BASE, lock=True)
        c.px(x - 1, y - 1, "gold", HILITE, lock=True)
    c.disc(16, 12, 2.2, "sapphire", BASE, lock=True)
    c.px(15, 11, "sapphire", HILITE, lock=True)
    for x in (7, 24):
        c.rect(x, 16, x + 2, 28, "brass")
    c.rect(14, 18, 18, 24, "brass")              # lock
    c.px(16, 21, "ink", OUTLINE, lock=True)
    c.rect(3, 15, 28, 17, "wood_dark", SHADOW)


@icon(M, "Scroll")
def scroll(c):
    c.rect(6, 7, 26, 25, "cream")                # sheet
    c.rect(6, 7, 26, 8, "cream", LIGHT)
    for y in (12, 15, 18, 21):                   # writing
        c.line(9, y, 23 if y != 21 else 18, y, "linen", SHADOW, lock=True)
    c.ellipse(6, 6, 4, 3.2, "wood")              # rolled ends
    c.rect(4, 4, 28, 8, "wood")
    c.rect(4, 24, 28, 28, "wood")
    c.rect(4, 4, 28, 5, "wood_light", LIGHT)
    c.rect(4, 24, 28, 25, "wood_light", LIGHT)
    c.disc(24, 22, 3, "cloth_red", BASE, lock=True)          # wax seal
    c.px(23, 21, "cloth_red", HILITE, lock=True)


@icon(M, "Map")
def map_icon(c):
    # folded map: three panels with alternating fold heights
    c.poly([(2, 7), (11, 4), (21, 8), (30, 5), (30, 25), (21, 28), (11, 24),
            (2, 27)], "linen")
    c.poly([(2, 7), (11, 4), (11, 24), (2, 27)], "cream", LIGHT)
    c.poly([(21, 8), (30, 5), (30, 25), (21, 28)], "cream", LIGHT)
    c.line(11, 4, 11, 24, "linen", OUTLINE, lock=True)       # folds
    c.line(21, 8, 21, 28, "linen", OUTLINE, lock=True)
    c.poly([(4, 13), (10, 10), (16, 13), (22, 11), (28, 14), (28, 18),
            (18, 17), (10, 16), (4, 17)], "leaf", SHADOW)    # landmass
    c.line(5, 21, 13, 20, "water", BASE, lock=True)          # river
    c.line(13, 20, 20, 23, "water", BASE, lock=True)
    for x, y in ((7, 9), (12, 8), (17, 10), (22, 8)):        # dotted route
        c.px(x, y, "wood_dark", BASE, lock=True)
    cross = ["X   X", " X X ", "  X  ", " X X ", "X   X"]
    c.stamp(cross, {"X": ("cloth_red", BASE)}, 14, 18)       # X marks the spot
    c.stamp(["X", " X"], {"X": ("cloth_red", HILITE)}, 14, 18)


@icon(M, "Mail")
def mail(c):
    c.rect(3, 8, 28, 25, "cream")                # envelope
    c.rect(3, 8, 28, 9, "cream", LIGHT)
    c.poly([(3, 8), (16, 19), (28, 8), (28, 11), (16, 22), (3, 11)], "linen")
    c.line(3, 8, 16, 19, "linen", OUTLINE, lock=True)        # flap creases
    c.line(28, 8, 16, 19, "linen", OUTLINE, lock=True)
    c.line(3, 25, 12, 17, "linen", SHADOW, lock=True)
    c.line(28, 25, 20, 17, "linen", SHADOW, lock=True)
    c.disc(24, 21, 3.4, "cloth_red", BASE, lock=True)        # wax seal
    c.px(23, 20, "cloth_red", HILITE, lock=True)


@icon(M, "Gift Box")
def gift_box(c):
    c.rect(4, 13, 28, 28, "cloth_blue")          # box
    c.rect(4, 13, 28, 15, "cloth_blue", LIGHT)
    c.rect(2, 9, 30, 14, "ui_blue")              # lid
    c.rect(2, 9, 30, 10, "ui_blue", LIGHT)
    c.rect(13, 9, 19, 28, "cloth_red")           # ribbon
    c.rect(13, 9, 19, 10, "cloth_red", LIGHT)
    c.rect(2, 11, 30, 12, "cloth_red")
    c.poly([(15, 8), (8, 2), (6, 7), (14, 9)], "cloth_red")  # bow loops
    c.poly([(17, 8), (24, 2), (26, 7), (18, 9)], "cloth_red")
    c.disc(16, 7, 2.2, "cloth_red", LIGHT, lock=True)
    c.px(15, 6, "cloth_red", HILITE, lock=True)


@icon(M, "Star")
def star(c):
    pts = [(16, 1), (20, 11), (31, 12), (22, 19), (25, 30),
           (16, 23), (7, 30), (10, 19), (1, 12), (12, 11)]
    c.poly(pts, "yellow")
    c.poly([(16, 1), (20, 11), (16, 14), (12, 11)], "yellow", HILITE)
    c.poly([(22, 19), (25, 30), (16, 23)], "yellow", SHADOW)
    c.poly([(16, 23), (7, 30), (10, 19)], "yellow", SHADOW)
    c.px(15, 6, "white", HILITE, lock=True)


def _heart(c, cx, cy, s, ramp, level=BASE, lock=False):
    """Implicit heart curve -- gives a fuller, rounder shape than a stamp."""
    for y in range(32):
        for x in range(32):
            nx = (x + 0.5 - cx) / s
            ny = -(y + 0.5 - cy) / s
            if (nx * nx + ny * ny - 1) ** 3 - nx * nx * ny ** 3 <= 0:
                c.px(x, y, ramp, level, lock)


@icon(M, "Heart")
def heart(c):
    _heart(c, 16, 18, 12.5, "cloth_red")
    _heart(c, 14.5, 16.5, 8.5, "cloth_red", LIGHT, lock=True)
    c.disc(11, 12, 2.2, "cloth_red", HILITE, lock=True)
    c.px(12, 10, "white", HILITE, lock=True)
    c.px(13, 10, "white", HILITE, lock=True)


@icon(M, "Fire")
def fire(c):
    c.poly([(16, 2), (22, 11), (21, 16), (25, 14), (26, 22), (20, 29),
            (11, 29), (6, 22), (8, 13), (12, 16), (11, 10)], "flame")
    c.poly([(16, 9), (21, 18), (19, 26), (13, 26), (11, 18)], "flame_hot")
    c.poly([(16, 16), (19, 22), (16, 27), (13, 22)], "yellow", HILITE)
    c.px(16, 5, "flame_hot", HILITE, lock=True)
    for x, y in ((5, 12), (27, 11), (24, 6)):    # embers
        c.px(x, y, "flame", LIGHT, lock=True)


@icon(M, "Ice")
def ice(c):
    # six-armed snowflake -- deliberately spindly against Fire's solid mass
    for dx, dy in ((0, -1), (0, 1), (-1, 0), (1, 0)):
        c.line(16, 16, 16 + dx * 13, 16 + dy * 13, "ice", BASE, width=2)
    for dx, dy in ((-1, -1), (1, 1), (-1, 1), (1, -1)):
        c.line(16, 16, 16 + dx * 9, 16 + dy * 9, "ice", BASE, width=2)
    for ax, ay, bx, by in ((16, 7, 12, 4), (16, 7, 20, 4),
                           (16, 25, 12, 28), (16, 25, 20, 28),
                           (7, 16, 4, 12), (7, 16, 4, 20),
                           (25, 16, 28, 12), (25, 16, 28, 20)):
        c.line(ax, ay, bx, by, "ice", BASE)      # barbs
    c.disc(16, 16, 3.4, "ice", LIGHT, lock=True)
    c.disc(16, 16, 1.6, "white", HILITE, lock=True)
    c.px(12, 11, "white", HILITE, lock=True)


@icon(M, "Skull")
def skull(c):
    c.ellipse(16, 14, 11, 10, "bone")            # cranium
    c.rect(9, 19, 23, 24, "bone")                # cheekbones
    c.rect(11, 24, 21, 28, "bone")               # jaw
    c.disc(11, 15, 3.6, "ink", BASE, lock=True)  # eye sockets
    c.disc(21, 15, 3.6, "ink", BASE, lock=True)
    c.poly([(16, 19), (18, 23), (14, 23)], "ink")            # nasal cavity
    for x in (13, 16, 19):                       # teeth gaps
        c.line(x, 24, x, 28, "bone", OUTLINE, lock=True)
    c.line(11, 24, 21, 24, "bone", OUTLINE, lock=True)
    c.px(9, 9, "bone", HILITE, lock=True)
    c.px(10, 10, "bone", HILITE, lock=True)
    c.px(12, 14, "aqua", LIGHT, lock=True)       # spark in the socket
    c.px(22, 14, "aqua", LIGHT, lock=True)


@icon(M, "Lightning Bolt")
def lightning_bolt(c):
    c.poly([(19, 1), (26, 1), (18, 13), (25, 13), (10, 31), (14, 17),
            (7, 17), (13, 1)], "yellow")
    c.poly([(19, 2), (23, 2), (16, 13), (20, 13), (12, 26), (15, 16),
            (9, 16), (14, 2)], "yellow", HILITE)
    c.line(13, 2, 8, 16, "flame", SHADOW, lock=True)
    c.px(24, 3, "white", HILITE, lock=True)
