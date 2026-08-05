"""Raw resources.

Resources are chunky *rocks*, building blocks (see building.py) are square
*tiles*. Keeping those two silhouette languages apart means a player never
confuses "ore I mined" with "block I can place".
"""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

R = "resources"

# three rock silhouettes, rotated through the set so the ores aren't clones
ROCK_A = [(8, 7), (17, 4), (25, 9), (27, 17), (22, 26), (12, 27), (5, 21), (4, 12)]
ROCK_B = [(6, 11), (12, 4), (21, 5), (28, 12), (27, 21), (19, 27), (9, 26), (3, 18)]
ROCK_C = [(11, 5), (21, 6), (28, 13), (26, 22), (18, 27), (9, 24), (4, 17), (6, 10)]


def _rock(c, shape, ramp="stone"):
    c.poly(shape, ramp)
    # a couple of chipped facets so the rock isn't a flat blob
    c.poly([shape[0], shape[1], shape[2], (17, 13)], ramp, LIGHT, lock=True)
    c.poly([shape[3], shape[4], (19, 20)], ramp, SHADOW, lock=True)


def _nugget(c, x, y, ramp, shape="round"):
    if shape == "round":
        c.disc(x, y, 2.4, ramp)
        c.px(x - 1, y - 1, ramp, HILITE, lock=True)
    elif shape == "gem":
        c.poly([(x, y - 3), (x + 3, y), (x, y + 3), (x - 3, y)], ramp)
        c.px(x - 1, y - 1, ramp, HILITE, lock=True)
    elif shape == "hex":
        c.rect(x - 2, y - 3, x + 2, y + 3, ramp)     # emerald cut, corners clipped
        for cx, cy in ((x - 2, y - 3), (x + 2, y - 3), (x - 2, y + 3), (x + 2, y + 3)):
            c.erase(cx, cy)
        c.rect(x - 1, y - 2, x + 1, y - 1, ramp, HILITE, lock=True)
        c.rect(x - 1, y + 1, x + 1, y + 2, ramp, SHADOW, lock=True)
    elif shape == "shard":
        c.poly([(x, y - 4), (x + 2, y + 1), (x, y + 3), (x - 2, y + 1)], ramp)
        c.px(x, y - 2, ramp, HILITE, lock=True)


@icon(R, "Dirt")
def dirt(c):
    _rock(c, ROCK_B, "dirt")
    for x, y in ((10, 12), (19, 10), (23, 18), (13, 22), (18, 20)):
        c.px(x, y, "dirt_dark", SHADOW, lock=True)
        c.px(x + 1, y + 1, "dirt_dark", SHADOW, lock=True)
    for x, y in ((14, 9), (22, 14), (9, 19)):
        c.px(x, y, "stone", BASE, lock=True)     # pebbles in the clod
    c.px(11, 8, "dirt", HILITE, lock=True)


@icon(R, "Stone")
def stone(c):
    _rock(c, ROCK_A, "stone")
    c.line(12, 10, 16, 16, "stone", OUTLINE, lock=True)   # cracks
    c.line(16, 16, 13, 23, "stone", OUTLINE, lock=True)
    c.line(16, 16, 23, 18, "stone", OUTLINE, lock=True)
    c.px(10, 9, "stone", HILITE, lock=True)


@icon(R, "Coal")
def coal(c):
    _rock(c, ROCK_C, "coal")
    for x, y, s in ((12, 12, 3), (20, 11, 2), (17, 18, 3), (11, 20, 2), (22, 19, 2)):
        c.rect(x, y, x + s, y + s, "night", BASE, lock=True)
        c.px(x, y, "night", LIGHT, lock=True)
    c.px(13, 9, "coal", LIGHT, lock=True)


@icon(R, "Iron Ore")
def iron_ore(c):
    _rock(c, ROCK_A, "stone_dark")               # dark matrix so the metal pops
    for x, y in ((12, 12), (20, 10), (17, 19), (23, 18)):
        _nugget(c, x, y, "silver", "round")
    c.px(11, 21, "silver", BASE, lock=True)
    c.px(15, 15, "silver", BASE, lock=True)


@icon(R, "Gold Ore")
def gold_ore(c):
    _rock(c, ROCK_B, "stone_dark")
    for x, y in ((11, 13), (19, 10), (16, 19), (23, 20)):
        _nugget(c, x, y, "gold", "round")
    c.px(13, 21, "gold", BASE, lock=True)
    c.px(22, 12, "gold", BASE, lock=True)


@icon(R, "Diamond Ore")
def diamond_ore(c):
    _rock(c, ROCK_C, "stone_dark")
    for x, y in ((12, 13), (21, 12), (16, 20)):
        _nugget(c, x, y, "diamond", "gem")
    c.px(22, 20, "diamond", LIGHT, lock=True)
    c.px(11, 20, "diamond", LIGHT, lock=True)


@icon(R, "Emerald Ore")
def emerald_ore(c):
    _rock(c, ROCK_A, "stone")
    for x, y in ((12, 12), (20, 18), (17, 10)):
        _nugget(c, x, y, "emerald", "hex")
    c.px(11, 20, "emerald", LIGHT, lock=True)


@icon(R, "Ruby Ore")
def ruby_ore(c):
    _rock(c, ROCK_B, "stone")
    for x, y in ((12, 11), (19, 12), (16, 21)):
        _nugget(c, x, y, "ruby", "gem")
    c.px(23, 18, "ruby", BASE, lock=True)
    c.px(10, 18, "ruby", BASE, lock=True)


@icon(R, "Obsidian")
def obsidian(c):
    # sharp, glassy, deliberately angular -- no rounded rock silhouette here
    c.poly([(16, 3), (26, 11), (24, 22), (16, 29), (7, 22), (6, 11)], "obsidian")
    c.facet([(16, 3), (26, 11), (16, 16), (6, 11)], "obsidian", LIGHT)
    c.facet([(16, 3), (16, 16), (6, 11)], "obsidian", BASE)
    c.facet([(26, 11), (24, 22), (16, 29), (16, 16)], "obsidian", SHADOW)
    c.line(6, 11, 26, 11, "obsidian", OUTLINE, lock=True)
    c.line(16, 3, 16, 29, "obsidian", OUTLINE, lock=True)
    c.px(11, 8, "magic", LIGHT, lock=True)       # cold sheen
    c.px(12, 9, "magic", BASE, lock=True)


@icon(R, "Crystal Ore")
def crystal_ore(c):
    _rock(c, ROCK_C, "stone_dark")
    # crystals break the silhouette instead of sitting flat in the face
    for x, y, h in ((11, 10, 7), (17, 6, 9), (23, 12, 6)):
        c.poly([(x, y - h), (x + 3, y - h + 4), (x + 3, y + 4),
                (x - 3, y + 4), (x - 3, y - h + 4)], "crystal")
        c.poly([(x, y - h), (x + 3, y - h + 4), (x, y - h + 5),
                (x - 3, y - h + 4)], "crystal", HILITE, lock=True)
        c.poly([(x + 3, y - h + 4), (x + 3, y + 4), (x, y + 4), (x, y - h + 5)],
               "crystal", SHADOW, lock=True)
