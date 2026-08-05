"""Currency and gems.

Coins deliberately vary their *edge treatment* (smooth, notched, holed,
hexagonal, scalloped) so the seven of them stay tellable apart at 32px instead
of being one disc in seven colours.
"""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

CUR = "currency"
GEM = "gems"

STAR7 = [
    "   X   ",
    "   X   ",
    " XXXXX ",
    "  XXX  ",
    " XX XX ",
]


# ---------------------------------------------------------------- currency
@icon(CUR, "Gold Coin")
def gold_coin(c):
    c.disc(16, 16, 12, "gold_deep", BASE, lock=True)
    c.sphere(16, 16, 10.4, "gold")
    c.stamp(STAR7, {"X": ("gold_deep", SHADOW)}, 12, 12)
    c.px(11, 11, "gold", HILITE, lock=True)


@icon(CUR, "Silver Coin")
def silver_coin(c):
    # notched "milled" edge -- eight nubs break the circular silhouette
    c.disc(16, 16, 11, "steel", BASE, lock=True)
    for dx, dy in ((0, -12), (0, 11), (-12, 0), (11, 0),
                   (-9, -9), (8, -9), (-9, 8), (8, 8)):
        c.rect(16 + dx - 1, 16 + dy - 1, 16 + dx + 1, 16 + dy + 1,
               "steel", BASE, lock=True)
    c.sphere(16, 16, 9.4, "silver")
    # crescent emblem
    c.disc(17, 16, 5, "steel", SHADOW, lock=True)
    c.disc(19, 15, 4.4, "silver", LIGHT, lock=True)
    c.px(12, 12, "silver", HILITE, lock=True)


@icon(CUR, "Copper Coin")
def copper_coin(c):
    # holed coin, smaller and chunkier than the others
    c.disc(16, 17, 10.5, "wood_dark", BASE, lock=True)
    c.sphere(16, 17, 9.2, "copper")
    c.rect(13, 14, 18, 19, "wood_dark", SHADOW, lock=True)
    c.clear_rect(14, 15, 17, 18)
    c.px(11, 13, "copper", HILITE, lock=True)


@icon(CUR, "Platinum Coin")
def platinum_coin(c):
    hexa = [(16, 3), (27, 10), (27, 22), (16, 29), (5, 22), (5, 10)]
    c.poly(hexa, "steel", BASE, lock=True)
    inner = [(16, 6), (24, 11), (24, 21), (16, 26), (8, 21), (8, 11)]
    c.poly(inner, "platinum", BASE)          # left unlocked: takes the key light
    # bold double chevron so it never reads as a gem
    for off in (0, 4):
        c.line(11, 19 - off, 16, 13 - off, "steel", SHADOW, lock=True)
        c.line(16, 13 - off, 21, 19 - off, "steel", SHADOW, lock=True)
    c.px(10, 12, "platinum", HILITE, lock=True)


@icon(CUR, "Emerald Coin")
def emerald_coin(c):
    # rounded-square token with a gem set into the face
    c.rect(5, 7, 26, 24, "brass", BASE, lock=True)
    c.rect(7, 5, 24, 26, "brass", BASE, lock=True)
    c.rect(6, 6, 25, 25, "brass", BASE, lock=True)
    c.rect(8, 8, 23, 23, "gold", LIGHT, lock=True)
    c.rect(9, 9, 22, 22, "gold", BASE, lock=True)
    c.poly([(16, 9), (22, 16), (16, 23), (10, 16)], "emerald", BASE, lock=True)
    c.facet([(16, 9), (22, 16), (16, 16), (10, 16)], "emerald", LIGHT)
    c.facet([(16, 9), (16, 16), (10, 16)], "emerald", HILITE)
    c.facet([(22, 16), (16, 23), (16, 16)], "emerald", SHADOW)


@icon(CUR, "Diamond Coin")
def diamond_coin(c):
    c.disc(16, 16, 12, "steel", BASE, lock=True)
    c.sphere(16, 16, 10.4, "platinum")
    c.poly([(16, 8), (23, 16), (16, 24), (9, 16)], "diamond", BASE, lock=True)
    c.facet([(16, 8), (23, 16), (16, 16), (9, 16)], "diamond", LIGHT)
    c.facet([(16, 8), (16, 16), (9, 16)], "diamond", HILITE)
    c.facet([(23, 16), (16, 24), (16, 16)], "diamond", SHADOW)
    for x, y in ((6, 9), (26, 22)):
        c.px(x, y, "platinum", HILITE, lock=True)


@icon(CUR, "Ruby Coin")
def ruby_coin(c):
    # scalloped rim
    c.disc(16, 16, 10.5, "gold_deep", BASE, lock=True)
    for dx, dy in ((0, -11), (10, -5), (10, 5), (0, 11), (-10, 5), (-10, -5)):
        c.disc(16 + dx, 16 + dy, 2.2, "gold_deep", BASE, lock=True)
    c.sphere(16, 16, 9.2, "gold")
    heart = [
        " XX XX ",
        "XXXXXXX",
        "XXXXXXX",
        " XXXXX ",
        "  XXX  ",
        "   X   ",
    ]
    c.stamp(heart, {"X": ("ruby", BASE)}, 13, 12)
    c.stamp([" XX  X ", "XXX    "], {"X": ("ruby", LIGHT)}, 13, 12)
    c.px(11, 12, "gold", HILITE, lock=True)


# -------------------------------------------------------------------- gems
@icon(GEM, "Blue Gem")
def blue_gem(c):
    body = [(16, 3), (26, 12), (16, 29), (6, 12)]
    c.poly(body, "sapphire", BASE, lock=True)
    c.facet([(16, 3), (26, 12), (16, 14), (6, 12)], "sapphire", LIGHT)
    c.facet([(16, 3), (16, 14), (6, 12)], "sapphire", HILITE)
    c.facet([(26, 12), (16, 29), (16, 14)], "sapphire", SHADOW)
    c.line(6, 12, 26, 12, "sapphire", OUTLINE, lock=True)
    c.px(11, 9, "sapphire", HILITE, lock=True)


@icon(GEM, "Green Gem")
def green_gem(c):
    # emerald cut: stepped rectangle, corners clipped
    c.rect(7, 8, 24, 24, "emerald", BASE, lock=True)
    c.rect(9, 6, 22, 26, "emerald", BASE, lock=True)
    for x, y in ((7, 8), (24, 8), (7, 24), (24, 24)):
        c.erase(x, y)
    c.rect(9, 8, 22, 12, "emerald", LIGHT, lock=True)
    c.rect(11, 10, 20, 11, "emerald", HILITE, lock=True)
    c.rect(9, 21, 22, 24, "emerald", SHADOW, lock=True)
    c.line(9, 13, 22, 13, "emerald", OUTLINE, lock=True)
    c.line(9, 20, 22, 20, "emerald", OUTLINE, lock=True)


@icon(GEM, "Purple Gem")
def purple_gem(c):
    # round brilliant seen from above-front
    c.poly([(11, 6), (21, 6), (26, 13), (16, 28), (6, 13)], "amethyst",
           BASE, lock=True)
    c.poly([(11, 6), (21, 6), (24, 12), (8, 12)], "amethyst", LIGHT, lock=True)
    c.rect(12, 7, 16, 9, "amethyst", HILITE, lock=True)
    c.facet([(24, 12), (16, 28), (16, 14)], "amethyst", SHADOW)
    c.line(8, 12, 24, 12, "amethyst", OUTLINE, lock=True)
    c.line(11, 12, 16, 27, "amethyst", OUTLINE, lock=True)


@icon(GEM, "Red Gem")
def red_gem(c):
    # heart cut, filling the frame like its siblings
    heart = [
        "  XXXXX    XXXXX  ",
        " XXXXXXX  XXXXXXX ",
        "XXXXXXXXXXXXXXXXXX",
        "XXXXXXXXXXXXXXXXXX",
        "XXXXXXXXXXXXXXXXXX",
        "XXXXXXXXXXXXXXXXXX",
        " XXXXXXXXXXXXXXXX ",
        "  XXXXXXXXXXXXXX  ",
        "   XXXXXXXXXXXX   ",
        "    XXXXXXXXXX    ",
        "     XXXXXXXX     ",
        "      XXXXXX      ",
        "       XXXX       ",
        "        XX        ",
    ]
    c.stamp(heart, {"X": ("ruby", BASE)}, 7, 6)
    c.stamp(["  XXXX", " XXXXXX", "XXXXXX", "XXXX", "XX"],
            {"X": ("ruby", LIGHT)}, 7, 6)
    c.stamp(["XXX", "XX"], {"X": ("ruby", HILITE)}, 10, 8)
    c.stamp(["     XXXXXX", "      XXXX", "       XX"],
            {"X": ("ruby", SHADOW)}, 13, 14)


@icon(GEM, "Rainbow Gem")
def rainbow_gem(c):
    body = [(16, 3), (27, 14), (16, 29), (5, 14)]
    c.poly(body, "sapphire", BASE, lock=True)
    # each facet takes a different hue -- prism, not a solid colour
    c.facet([(16, 3), (16, 15), (5, 14)], "ruby", BASE)
    c.facet([(16, 3), (27, 14), (16, 15)], "topaz", BASE)
    c.facet([(5, 14), (16, 15), (16, 29)], "emerald", BASE)
    c.facet([(27, 14), (16, 29), (16, 15)], "amethyst", BASE)
    c.line(5, 14, 27, 14, "ink", OUTLINE, lock=True)
    c.line(16, 3, 16, 29, "ink", OUTLINE, lock=True)
    c.px(11, 10, "white", HILITE, lock=True)
    c.px(12, 11, "white", HILITE, lock=True)
    c.px(20, 19, "white", LIGHT, lock=True)


@icon(GEM, "Crystal Cluster")
def crystal_cluster(c):
    def shard(pts, top, tone="crystal"):
        c.poly(pts, tone, BASE, lock=True)
        for i in range(len(pts)):            # own contour, so shards separate
            a, b = pts[i], pts[(i + 1) % len(pts)]
            c.line(a[0], a[1], b[0], b[1], tone, OUTLINE, lock=True)
        c.poly(top, tone, HILITE, lock=True)

    c.rect(5, 23, 26, 27, "stone_dark", BASE)
    # tall shard at the back
    shard([(17, 2), (22, 9), (22, 25), (13, 25), (13, 9)],
          [(17, 3), (21, 9), (17, 11), (14, 9)])
    c.poly([(21, 10), (21, 24), (18, 24), (18, 11)], "crystal", SHADOW, lock=True)
    # front-left shard
    shard([(9, 11), (13, 16), (13, 26), (6, 26), (6, 16)],
          [(9, 12), (12, 16), (9, 17), (7, 16)])
    c.poly([(12, 17), (12, 25), (10, 25), (10, 18)], "crystal", SHADOW, lock=True)
    # front-right stub
    shard([(25, 15), (27, 19), (27, 26), (22, 26), (22, 19)],
          [(25, 16), (26, 19), (24, 20), (23, 19)])
    c.poly([(26, 20), (26, 25), (24, 25), (24, 21)], "crystal", SHADOW, lock=True)


@icon(GEM, "Energy Crystal")
def energy_crystal(c):
    c.poly([(16, 5), (23, 16), (16, 27), (9, 16)], "aqua", BASE, lock=True)
    c.facet([(16, 5), (23, 16), (16, 16), (9, 16)], "aqua", LIGHT)
    c.facet([(16, 5), (16, 16), (9, 16)], "aqua", HILITE)
    c.facet([(23, 16), (16, 27), (16, 16)], "aqua", SHADOW)
    c.poly([(16, 10), (19, 16), (16, 22), (13, 16)], "white", HILITE, lock=True)
    c.poly([(16, 12), (18, 16), (16, 20), (14, 16)], "white", LIGHT, lock=True)
    # orbiting energy motes
    for x, y in ((4, 11), (27, 20), (16, 2), (6, 22), (25, 8)):
        c.px(x, y, "aqua", LIGHT, lock=True)
    c.px(3, 16, "white", HILITE, lock=True)
    c.px(28, 15, "white", HILITE, lock=True)
