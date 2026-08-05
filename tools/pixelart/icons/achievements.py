"""Achievement badges.

Five badge silhouettes (rosette, shield, hexagon, star, banner) rotate through
the set and the frame metal tracks prestige, so a trophy case shows rank at a
glance without reading a single label.
"""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

A = "achievements"


def _rosette(c, metal, ribbon="cloth_red"):
    for x0, x1 in ((8, 13), (19, 24)):           # ribbon tails
        c.poly([(x0, 20), (x1, 20), (x1 + 1, 30), (int((x0 + x1) / 2), 26),
                (x0 - 1, 30)], ribbon)
    c.disc(16, 14, 12, metal, BASE, lock=True)
    for i in range(12):                          # scalloped edge
        import math
        a = i * math.pi / 6
        c.disc(16 + math.cos(a) * 12, 14 + math.sin(a) * 12, 2.2, metal,
               BASE, lock=True)
    c.sphere(16, 14, 10, metal)
    c.ring(16, 14, 10, 1, metal, SHADOW, lock=True)


def _shield(c, metal, field):
    c.poly([(3, 3), (29, 3), (29, 17), (16, 30), (3, 17)], metal)
    c.poly([(6, 6), (26, 6), (26, 17), (16, 26), (6, 17)], field)
    c.poly([(6, 6), (16, 6), (16, 26), (6, 17)], field, LIGHT)
    c.px(5, 5, metal, HILITE, lock=True)


def _hexagon(c, metal, field):
    c.poly([(16, 1), (29, 9), (29, 23), (16, 31), (3, 23), (3, 9)], metal)
    c.poly([(16, 5), (26, 11), (26, 21), (16, 27), (6, 21), (6, 11)], field)
    c.poly([(16, 5), (16, 27), (6, 21), (6, 11)], field, LIGHT)
    c.px(7, 10, metal, HILITE, lock=True)


def _starbadge(c, metal, field):
    pts = [(16, 0), (20, 10), (31, 11), (22, 18), (25, 29),
           (16, 22), (7, 29), (10, 18), (1, 11), (12, 10)]
    c.poly(pts, metal)
    c.disc(16, 15, 7.5, field)
    c.disc(15, 14, 5, field, LIGHT, lock=True)


def _banner(c, metal, field):
    c.rect(3, 2, 29, 6, metal)
    c.poly([(5, 6), (27, 6), (27, 24), (16, 31), (5, 24)], field)
    c.poly([(5, 6), (16, 6), (16, 31), (5, 24)], field, LIGHT)
    c.rect(3, 2, 29, 3, metal, LIGHT)


@icon(A, "First Login")
def ach_first_login(c):
    _rosette(c, "bronze", "cloth_blue")
    # a first sunrise: bright sun on open sky
    c.disc(16, 14, 9.4, "ui_blue", LIGHT, lock=True)
    c.disc(16, 14, 5.4, "yellow", BASE, lock=True)
    c.disc(15, 13, 3, "yellow", HILITE, lock=True)
    for dx, dy in ((-8, 14), (-6, 8), (0, 6), (6, 8), (8, 14),
                   (-6, 20), (6, 20), (0, 22)):
        c.px(16 + dx, dy, "yellow", LIGHT, lock=True)         # rays
        c.px(16 + int(dx * 0.8), int(dy * 0.9) + 1, "yellow", BASE, lock=True)


@icon(A, "Master Builder")
def ach_master_builder(c):
    _shield(c, "gold", "cloth_blue")
    for x, y in ((8, 13), (16, 13), (8, 19), (16, 19)):      # brick courses
        c.rect(x, y, x + 7, y + 4, "brick", BASE, lock=True)
        c.rect(x, y, x + 7, y, "brick", LIGHT, lock=True)
    c.line(9, 22, 21, 9, "wood", BASE, width=2, lock=True)   # trowel
    c.poly([(18, 6), (24, 8), (22, 13), (17, 11)], "silver", LIGHT)


@icon(A, "Millionaire")
def ach_millionaire(c):
    _rosette(c, "gold", "cloth_green")
    for x, y in ((16, 21), (14, 16), (18, 11)):  # each coin keeps a dark rim
        c.ellipse(x, y, 6.5, 3, "gold_deep", BASE, lock=True)
        c.ellipse(x, y - 1, 5.4, 2, "gold", BASE, lock=True)
        c.ellipse(x - 2, y - 1, 2, 0.9, "gold", HILITE, lock=True)
    c.px(11, 9, "white", HILITE, lock=True)


@icon(A, "Legendary Miner")
def ach_legendary_miner(c):
    _shield(c, "platinum", "night")
    c.poly([(7, 15), (12, 9), (16, 7), (20, 9), (25, 15),
            (22, 16), (19, 12), (16, 11), (13, 12), (10, 16)], "diamond")
    c.rect(14, 11, 18, 22, "wood", BASE, lock=True)
    c.poly([(16, 17), (20, 21), (16, 25), (12, 21)], "aqua", BASE, lock=True)
    c.px(15, 20, "white", HILITE, lock=True)


@icon(A, "Farmer")
def ach_farmer(c):
    _hexagon(c, "brass", "leaf_dark")
    # solid ear with chevron seams cut in -- survives the badge's small field
    c.line(16, 16, 16, 27, "moss", BASE, lock=True)          # stalk
    c.ellipse(16, 13, 5, 8.5, "wheat", BASE, lock=True)
    c.ellipse(14.5, 11, 3, 5, "wheat", LIGHT, lock=True)
    for y in (7, 10, 13, 16, 19):                            # chevron seams
        c.line(11, y + 2, 16, y, "moss", SHADOW, lock=True)
        c.line(16, y, 21, y + 2, "moss", SHADOW, lock=True)
    c.poly([(16, 22), (9, 20), (13, 25)], "moss", BASE)      # blades
    c.poly([(16, 24), (23, 22), (19, 27)], "moss", BASE)


@icon(A, "Fisherman")
def ach_fisherman(c):
    _hexagon(c, "silver", "water")
    c.ellipse(15, 16, 8, 5, "aqua", BASE, lock=True)
    c.poly([(22, 16), (27, 11), (27, 21)], "aqua", BASE, lock=True)
    c.poly([(12, 11), (17, 8), (18, 12)], "aqua", BASE, lock=True)
    c.ellipse(14, 15, 6, 2.6, "white", HILITE, lock=True)
    c.px(10, 16, "ink", OUTLINE, lock=True)
    for x, y in ((8, 22), (18, 24), (24, 21)):   # water ripples
        c.px(x, y, "white", LIGHT, lock=True)


@icon(A, "Explorer")
def ach_explorer(c):
    _rosette(c, "brass", "leaf")
    c.disc(16, 14, 8, "cream", BASE, lock=True)
    c.ring(16, 14, 8, 1.2, "wood_dark", BASE, lock=True)
    c.poly([(16, 7), (19, 15), (16, 13)], "cloth_red", BASE, lock=True)   # needle
    c.poly([(16, 21), (13, 13), (16, 15)], "ui_light", BASE, lock=True)
    c.px(16, 14, "ink", OUTLINE, lock=True)
    for dx, dy in ((0, -6), (0, 6), (-6, 0), (6, 0)):
        c.px(16 + dx, 14 + dy, "wood_dark", BASE, lock=True)


@icon(A, "Collector")
def ach_collector(c):
    _starbadge(c, "amethyst", "night")
    for x, y, ramp in ((12, 13, "ruby"), (20, 13, "emerald"), (16, 19, "topaz")):
        c.poly([(x, y - 4), (x + 4, y), (x, y + 4), (x - 4, y)], ramp,
               BASE, lock=True)
        c.poly([(x, y - 4), (x + 4, y), (x, y)], ramp, SHADOW, lock=True)
        c.px(x - 1, y - 1, ramp, HILITE, lock=True)


@icon(A, "Boss Slayer")
def ach_boss_slayer(c):
    _shield(c, "iron", "obsidian")
    c.ellipse(16, 14, 7, 6, "bone", BASE, lock=True)         # skull
    c.rect(12, 17, 20, 21, "bone", BASE, lock=True)
    c.disc(13, 14, 2.2, "cloth_red", BASE, lock=True)
    c.disc(19, 14, 2.2, "cloth_red", BASE, lock=True)
    for x in (14, 16, 18):
        c.px(x, 20, "obsidian", OUTLINE, lock=True)
    c.line(11, 23, 24, 8, "silver", BASE, width=2, lock=True)  # sword
    c.line(11, 17, 16, 22, "gold", BASE, width=2, lock=True)   # crossguard
    c.rect(9, 21, 12, 24, "gold", BASE, lock=True)             # grip
    c.px(23, 9, "white", HILITE, lock=True)


@icon(A, "Richest Player")
def ach_richest_player(c):
    _banner(c, "gold", "cloth_purple")
    crown = [
        "X   X   X",
        "X X X X X",
        "XXXXXXXXX",
        "XXXXXXXXX",
    ]
    c.stamp(crown, {"X": ("gold", BASE)}, 12, 10)
    c.stamp(["         ", "         ", " XXXXXXX "],
            {"X": ("gold", LIGHT)}, 12, 10)
    c.disc(16, 20, 3.4, "diamond", BASE, lock=True)
    c.px(15, 19, "white", HILITE, lock=True)
    for x in (13, 16, 19):
        c.px(x, 13, "ruby", BASE, lock=True)


@icon(A, "Top Trader")
def ach_top_trader(c):
    _banner(c, "silver", "cloth_green")
    c.rect(9, 12, 21, 14, "gold", BASE, lock=True)           # swap arrows
    c.poly([(21, 10), (26, 13), (21, 16)], "gold", BASE, lock=True)
    c.rect(11, 20, 23, 22, "white", BASE, lock=True)
    c.poly([(11, 18), (6, 21), (11, 24)], "white", BASE, lock=True)
    c.rect(9, 12, 21, 12, "gold", HILITE, lock=True)
    c.rect(11, 20, 23, 20, "white", HILITE, lock=True)
