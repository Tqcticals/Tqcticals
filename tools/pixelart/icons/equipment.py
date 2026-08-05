"""Wearable equipment -- helmets, wings and packs."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

E = "equipment"


@icon(E, "Bronze Helmet")
def bronze_helmet(c):
    c.ellipse(16, 17, 11.5, 12, "bronze")        # simple dome
    c.clear_rect(0, 27, 31, 31)
    c.rect(5, 25, 27, 28, "bronze")              # rolled rim
    c.rect(5, 25, 27, 26, "brass", LIGHT)
    c.rect(5, 9, 27, 11, "brass")                # brow band
    c.rect(7, 14, 25, 18, "night")               # T-slit: eyes...
    c.rect(14, 18, 18, 25, "night")              # ...and nose
    c.rect(7, 14, 25, 14, "bronze", SHADOW, lock=True)
    c.px(9, 7, "bronze", HILITE, lock=True)
    c.px(10, 21, "bronze", LIGHT, lock=True)


@icon(E, "Knight Helmet")
def knight_helmet(c):
    c.poly([(7, 26), (7, 10), (16, 4), (25, 10), (25, 26)], "steel")
    c.poly([(7, 10), (16, 4), (16, 26), (7, 26)], "silver", LIGHT)
    c.rect(6, 12, 26, 16, "ink")                 # visor slit
    c.rect(7, 13, 25, 15, "night", SHADOW)
    for x in (11, 16, 21):                       # breathing holes
        c.rect(x, 19, x + 1, 22, "ink")
    c.rect(6, 24, 26, 27, "steel")
    c.poly([(16, 3), (18, 0), (14, 0)], "cloth_red")   # plume socket
    c.px(9, 9, "silver", HILITE, lock=True)


@icon(E, "Wizard Hat")
def wizard_hat(c):
    c.poly([(19, 2), (26, 22), (6, 22)], "magic_deep")     # slouched cone
    c.poly([(19, 2), (22, 14), (12, 20)], "magic")
    c.ellipse(16, 24, 14, 4, "magic_deep")                 # brim
    c.ellipse(16, 23, 14, 3, "magic")
    c.rect(8, 19, 24, 22, "gold")                          # band
    c.disc(16, 20, 2, "sapphire", BASE, lock=True)
    for x, y in ((13, 9), (22, 12), (9, 15), (24, 6)):     # stars
        c.px(x, y, "yellow", LIGHT, lock=True)
        c.px(x, y - 1, "yellow", BASE, lock=True)
        c.px(x - 1, y, "yellow", BASE, lock=True)


@icon(E, "Crown")
def crown(c):
    c.poly([(4, 22), (4, 8), (10, 15), (16, 5), (22, 15), (28, 8), (28, 22)],
           "gold")
    c.rect(4, 20, 28, 25, "gold_deep")           # base band
    c.rect(4, 20, 28, 21, "gold", LIGHT)
    for x, y, ramp in ((4, 7, "ruby"), (16, 4, "sapphire"), (28, 7, "emerald")):
        c.disc(x, y, 2.2, ramp, BASE, lock=True)
        c.px(x - 1, y - 1, ramp, HILITE, lock=True)
    for x, ramp in ((9, "ruby"), (16, "emerald"), (23, "sapphire")):
        c.disc(x, 22, 1.8, ramp, BASE, lock=True)
    c.px(7, 12, "gold", HILITE, lock=True)


@icon(E, "Angel Wings")
def angel_wings(c):
    # narrow at the shoulder, swept up-and-out, tip above the shoulder line
    for sgn, x0 in ((-1, 15), (1, 16)):
        c.poly([(x0, 21), (x0 + sgn * 3, 12), (x0 + sgn * 8, 5),
                (x0 + sgn * 14, 2), (x0 + sgn * 13, 9), (x0 + sgn * 10, 15),
                (x0 + sgn * 7, 22), (x0 + sgn * 2, 27)], "white")
        for px, py in ((10, 17), (7, 24), (13, 10)):         # feather notches
            c.disc(x0 + sgn * (px + 3), py, 2.4, "__cut__")
        for i, (ax, ay, bx, by) in enumerate(
                ((2, 20, 9, 6), (3, 24, 11, 12), (1, 26, 8, 20))):
            c.line(x0 + sgn * ax, ay, x0 + sgn * bx, by, "cloth", SHADOW,
                   lock=True)                                 # covert rows
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__cut__":
                c.g[y][x] = None
    c.px(8, 6, "white", HILITE, lock=True)
    c.px(9, 7, "white", HILITE, lock=True)
    c.rect(15, 20, 16, 26, "gold", BASE)                      # harness strap


@icon(E, "Devil Wings")
def devil_wings(c):
    for sgn, x0 in ((-1, 15), (1, 16)):
        # leading edge sweeps out to a claw; trailing edge scallops in points
        c.poly([(x0, 22), (x0 + sgn * 3, 12), (x0 + sgn * 9, 4),
                (x0 + sgn * 15, 2), (x0 + sgn * 11, 8), (x0 + sgn * 14, 11),
                (x0 + sgn * 9, 15), (x0 + sgn * 12, 19), (x0 + sgn * 6, 20),
                (x0 + sgn * 8, 27), (x0 + sgn * 2, 24)], "cloth_red")
        for dx, dy in ((11, 8), (14, 11), (12, 19), (8, 27)):
            c.line(x0 + sgn * 2, 20, x0 + sgn * dx, dy, "red_dark", SHADOW,
                   lock=True)                                 # finger bones
        c.px(x0 + sgn * 15, 2, "night", BASE, lock=True)      # claw
        c.px(x0 + sgn * 15, 1, "night", BASE, lock=True)
    c.px(9, 6, "cloth_red", HILITE, lock=True)
    c.px(10, 7, "cloth_red", LIGHT, lock=True)
    c.rect(15, 21, 16, 26, "ink", BASE)


@icon(E, "Backpack")
def backpack(c):
    c.rect(6, 8, 26, 28, "leather")              # main body
    c.rect(6, 8, 26, 10, "leather", LIGHT)
    c.poly([(6, 12), (16, 5), (26, 12), (26, 16), (6, 16)], "wood_dark")  # flap
    c.rect(6, 15, 26, 17, "wood_dark", SHADOW)
    c.rect(14, 14, 18, 20, "brass")              # buckle strap
    c.rect(13, 16, 19, 19, "gold")
    c.px(16, 17, "leather", OUTLINE, lock=True)
    c.rect(8, 21, 14, 26, "leather", SHADOW)     # side pocket
    c.rect(19, 21, 24, 26, "leather", SHADOW)
    c.rect(3, 10, 6, 24, "wood_dark")            # shoulder strap
    c.px(8, 10, "leather", HILITE, lock=True)


@icon(E, "Jetpack")
def jetpack(c):
    for x in (7, 18):                            # twin fuel cylinders
        c.rect(x, 4, x + 7, 22, "steel")
        c.ellipse(x + 3.5, 4, 4, 2.2, "silver", LIGHT)
        c.rect(x, 8, x + 7, 10, "cloth_red")
        c.px(x + 1, 6, "silver", HILITE, lock=True)
    c.rect(14, 8, 18, 18, "iron")                # spine coupling
    for x in (8, 19):                            # nozzles
        c.poly([(x, 22), (x + 5, 22), (x + 6, 26), (x - 1, 26)], "ink")
        c.poly([(x, 26), (x + 5, 26), (x + 3, 31), (x + 2, 31)], "flame")
        c.poly([(x + 1, 27), (x + 4, 27), (x + 3, 30)], "flame_hot")
