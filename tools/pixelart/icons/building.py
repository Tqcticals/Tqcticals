"""Building blocks -- placeable tiles.

All eight share one square footprint with clipped corners so they read as a
set in the build menu; only the surface pattern changes.
"""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

B = "building"

X0, Y0, X1, Y1 = 3, 3, 28, 28


def _tile(c, ramp, level=BASE):
    c.rect(X0, Y0, X1, Y1, ramp, level)
    for x, y in ((X0, Y0), (X1, Y0), (X0, Y1), (X1, Y1)):
        c.erase(x, y)


@icon(B, "Brick")
def brick(c):
    _tile(c, "clay", SHADOW)                    # mortar shows through
    row = 0
    for y in range(Y0 + 1, Y1 - 1, 6):
        off = 0 if row % 2 == 0 else 6
        for x in range(X0 + 1 - off, X1, 12):
            c.rect(max(X0 + 1, x), y, min(X1 - 1, x + 10), y + 4, "brick")
            if x >= X0 + 1:
                c.line(max(X0 + 1, x), y, min(X1 - 1, x + 10), y, "brick", LIGHT)
        row += 1
    c.px(5, 6, "brick", HILITE, lock=True)


@icon(B, "Marble")
def marble(c):
    _tile(c, "marble")
    c.line(5, 23, 12, 15, "stone", BASE, lock=True)      # soft veining
    c.line(12, 15, 10, 9, "ui_light", SHADOW, lock=True)
    c.line(12, 15, 20, 11, "stone", BASE, lock=True)
    c.line(20, 11, 25, 13, "ui_light", SHADOW, lock=True)
    c.line(17, 20, 24, 24, "ui_light", SHADOW, lock=True)
    c.px(15, 13, "ui_light", SHADOW, lock=True)
    c.px(22, 19, "ui_light", SHADOW, lock=True)
    c.rect(5, 5, 9, 7, "marble", HILITE, lock=True)


@icon(B, "Wood Plank")
def wood_plank(c):
    _tile(c, "wood")
    for y in (10, 18, 26):                      # plank seams
        c.line(X0 + 1, y, X1 - 1, y, "wood", OUTLINE, lock=True)
    for x, y in ((7, 6), (18, 14), (10, 22), (22, 6)):   # grain
        c.line(x, y, x + 4, y, "wood_dark", SHADOW, lock=True)
    c.line(X0 + 1, 4, X1 - 1, 4, "wood_light", LIGHT, lock=True)
    c.disc(20, 22, 2, "wood_dark", SHADOW, lock=True)    # knot
    c.px(20, 22, "wood", BASE, lock=True)


@icon(B, "Sandstone")
def sandstone(c):
    _tile(c, "sandstone")
    for y in (11, 19):                          # strata
        c.line(X0 + 1, y, X1 - 1, y, "sandstone", OUTLINE, lock=True)
    c.line(14, 4, 14, 10, "sandstone", OUTLINE, lock=True)
    c.line(20, 12, 20, 18, "sandstone", OUTLINE, lock=True)
    c.line(9, 20, 9, 27, "sandstone", OUTLINE, lock=True)
    for x, y in ((7, 8), (22, 15), (17, 24), (11, 15)):
        c.px(x, y, "sand", LIGHT, lock=True)
    c.rect(5, 5, 8, 6, "sand", HILITE, lock=True)


@icon(B, "Ice Block")
def ice_block(c):
    _tile(c, "ice")
    c.poly([(4, 20), (12, 4), (16, 4), (6, 27)], "ice", HILITE, lock=True)
    c.poly([(16, 27), (24, 8), (27, 8), (21, 27)], "ice", LIGHT, lock=True)
    c.line(20, 4, 14, 16, "ice", SHADOW, lock=True)      # internal fracture
    c.line(14, 16, 22, 22, "ice", SHADOW, lock=True)
    c.line(14, 16, 8, 18, "ice", SHADOW, lock=True)
    c.rect(X0 + 1, Y1 - 2, X1 - 1, Y1 - 1, "water", SHADOW, lock=True)


@icon(B, "Lava Block")
def lava_block(c):
    _tile(c, "obsidian")
    # glowing fissures, hottest at the core
    for pts in (((6, 10), (13, 13), (11, 20), (16, 25)),
                ((25, 8), (19, 12), (22, 18), (17, 22)),
                ((4, 22), (10, 24))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "lava", BASE, width=2, lock=True)
    c.line(13, 13, 19, 12, "lava", BASE, width=2, lock=True)
    for x, y in ((13, 13), (17, 22), (11, 20), (22, 18)):
        c.px(x, y, "flame_hot", HILITE, lock=True)
    for x, y in ((8, 6), (26, 20), (20, 5)):
        c.px(x, y, "obsidian", LIGHT, lock=True)


@icon(B, "Glass")
def glass(c):
    c.frame(X0, Y0, X1, Y1, "steel")
    c.frame(X0 + 1, Y0 + 1, X1 - 1, Y1 - 1, "steel", SHADOW)
    c.rect(X0 + 2, Y0 + 2, X1 - 2, Y1 - 2, "glass", LIGHT)
    for x, y in ((X0, Y0), (X1, Y0), (X0, Y1), (X1, Y1)):
        c.erase(x, y)
    # two clean diagonal shines, the classic "this is glass" cue
    c.poly([(8, 25), (17, 6), (21, 6), (12, 25)], "white", HILITE, lock=True)
    c.poly([(19, 25), (25, 12), (27, 12), (22, 25)], "white", LIGHT, lock=True)


@icon(B, "Metal Block")
def metal_block(c):
    _tile(c, "steel")
    c.rect(6, 6, 25, 25, "iron")
    c.line(6, 6, 25, 6, "iron", LIGHT, lock=True)
    c.line(6, 25, 25, 25, "iron", SHADOW, lock=True)
    c.line(16, 6, 16, 25, "steel", OUTLINE, lock=True)   # panel seam
    for x, y in ((8, 8), (23, 8), (8, 23), (23, 23)):    # rivets
        c.disc(x, y, 1.6, "silver", BASE, lock=True)
        c.px(x - 1, y - 1, "silver", HILITE, lock=True)
