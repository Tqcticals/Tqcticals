"""World blocks -- the placeable tiles of the sandbox.

These are a different animal from the item icons. An item icon is a centred
object on transparency; a block fills its whole 32x32 cell so it can tile
edge-to-edge in the world, and it carries a chunky bevel plus a dark seam so a
wall of them still reads as individual blocks.

The rendering is deliberately richer than the item art -- deep crevice darks
(DEEP) and wet speculars (SPEC) on top of the shared ramps -- which is what
gives the glossy, moulded look rather than a flat pattern.
"""

from pixelcore import BASE, DEEP, HILITE, LIGHT, OUTLINE, SHADOW, SPEC
from registry import icon

BLK = "blocks"
N = 32                                   # tiles are always full-frame


# ------------------------------------------------------------------ helpers
def _rng(seed):
    """Tiny deterministic LCG -- texture must be identical on every build."""
    state = seed & 0x7FFFFFFF

    def nxt(n):
        nonlocal state
        state = (state * 1103515245 + 12345) & 0x7FFFFFFF
        return state % n

    return nxt


def _fill(c, ramp, level=BASE):
    c.rect(0, 0, N - 1, N - 1, ramp, level, lock=True)


def _grad(c, ramp, levels, y0=0, y1=N - 1):
    """Banded vertical gradient -- the base of the 'moulded' look."""
    span = y1 - y0 + 1
    for i, lv in enumerate(levels):
        a = y0 + span * i // len(levels)
        b = y0 + span * (i + 1) // len(levels) - 1
        c.rect(0, a, N - 1, b, ramp, lv, lock=True)


def _speckle(c, ramp, seed, count, levels=(LIGHT, SHADOW), margin=2, size=1):
    r = _rng(seed)
    for _ in range(count):
        x = margin + r(N - margin * 2)
        y = margin + r(N - margin * 2)
        lv = levels[r(len(levels))]
        c.rect(x, y, x + size - 1, y + size - 1, ramp, lv, lock=True)


def _bevel(c, ramp, seam=DEEP, top=HILITE, bottom=SHADOW, thickness=1):
    """Chunky tile edge: dark seam outside, lit top-left, shaded bottom-right."""
    for t in range(thickness):
        i, j = 1 + t, N - 2 - t
        c.line(i, i, j, i, ramp, top, lock=True)
        c.line(i, i, i, j, ramp, top, lock=True)
        c.line(j, i, j, j, ramp, bottom, lock=True)
        c.line(i, j, j, j, ramp, bottom, lock=True)
    c.frame(0, 0, N - 1, N - 1, ramp, seam, lock=True)
    for x, y in ((0, 0), (N - 1, 0), (0, N - 1), (N - 1, N - 1)):
        c.px(x, y, ramp, OUTLINE, lock=True)


def _bricks(c, ramp, mortar, rows=4, seed=7, course=8):
    """Offset brick courses with a recessed mortar bed."""
    _fill(c, mortar, DEEP)
    r = _rng(seed)
    for row in range(rows):
        y0 = row * course
        y1 = min(N - 1, y0 + course - 3)
        offset = 0 if row % 2 == 0 else -8
        x = offset
        while x < N:
            bx0, bx1 = max(0, x), min(N - 1, x + 14)
            if bx1 - bx0 > 1:
                c.rect(bx0, y0, bx1, y1, ramp, BASE, lock=True)
                c.line(bx0, y0, bx1, y0, ramp, LIGHT, lock=True)
                c.line(bx0, y1, bx1, y1, ramp, SHADOW, lock=True)
                if r(2):
                    c.px(bx0 + 2 + r(8), y0 + 2, ramp, HILITE, lock=True)
            x += 16


def _nuggets(c, ore, spots, shape="round"):
    """Ore inclusions with a crevice ring, so they sit *in* the rock."""
    for x, y in spots:
        if shape == "round":
            c.disc(x, y, 3.2, ore, DEEP, lock=True)
            c.disc(x, y, 2.4, ore, BASE, lock=True)
            c.disc(x - 0.6, y - 0.8, 1.2, ore, HILITE, lock=True)
            c.px(x - 1, y - 1, ore, SPEC, lock=True)
        else:
            c.poly([(x, y - 4), (x + 4, y), (x, y + 4), (x - 4, y)], ore,
                   DEEP, lock=True)
            c.poly([(x, y - 3), (x + 3, y), (x, y + 3), (x - 3, y)], ore,
                   BASE, lock=True)
            c.poly([(x, y - 3), (x + 3, y), (x, y)], ore, SHADOW, lock=True)
            c.px(x - 1, y - 1, ore, SPEC, lock=True)


# ------------------------------------------------------------------- ground
@icon(BLK, "Dirt", bleed=True)
def blk_dirt(c):
    _grad(c, "dirt", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "dirt", 11, 26, (LIGHT, SHADOW, DEEP))
    _speckle(c, "dirt_dark", 23, 10, (BASE, SHADOW), size=2)
    for x, y in ((6, 9), (19, 7), (11, 20), (24, 22)):
        c.disc(x, y, 1.6, "stone", SHADOW, lock=True)        # buried pebbles
        c.px(x - 1, y - 1, "stone", LIGHT, lock=True)
    _bevel(c, "dirt")


@icon(BLK, "Grass Block", bleed=True)
def blk_grass(c):
    _grad(c, "dirt", (BASE, BASE, SHADOW), y0=9)
    _speckle(c, "dirt", 31, 18, (LIGHT, SHADOW, DEEP), margin=3)
    c.rect(0, 0, N - 1, 9, "grass", BASE, lock=True)         # turf cap
    c.rect(0, 0, N - 1, 3, "grass", LIGHT, lock=True)
    c.rect(0, 0, N - 1, 1, "grass", HILITE, lock=True)
    for x in range(0, N, 3):                                 # blades hanging in
        h = 10 + ((x * 7) % 5)
        c.rect(x, 9, x + 1, h, "grass", BASE, lock=True)
        c.px(x, h, "grass", SHADOW, lock=True)
    c.rect(0, 8, N - 1, 9, "grass", SHADOW, lock=True)
    _speckle(c, "leaf_light", 5, 8, (LIGHT, HILITE), margin=2)
    _bevel(c, "grass")
    c.line(1, N - 2, N - 2, N - 2, "dirt", SHADOW, lock=True)
    c.frame(0, 0, N - 1, N - 1, "dirt", DEEP, lock=True)
    c.line(0, 0, N - 1, 0, "grass", DEEP, lock=True)


@icon(BLK, "Cave Rock", bleed=True)
def blk_cave_rock(c):
    _grad(c, "stone", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "stone", 3, 30, (LIGHT, SHADOW, DEEP))
    for pts in (((5, 7), (11, 12), (8, 19)),                 # short fissures
                ((23, 6), (19, 13), (24, 20))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "stone", DEEP, lock=True)
            c.line(pts[i][0] + 1, pts[i][1], pts[i + 1][0] + 1, pts[i + 1][1],
                   "stone", LIGHT, lock=True)                # lit crack lip
    for x, y in ((14, 24), (27, 26), (3, 25)):
        c.disc(x, y, 2, "stone", SHADOW, lock=True)          # worn nodules
        c.px(x - 1, y - 1, "stone", HILITE, lock=True)
    _bevel(c, "stone")


@icon(BLK, "Bedrock", bleed=True)
def blk_bedrock(c):
    _grad(c, "stone_dark", (BASE, BASE, SHADOW, DEEP))
    r = _rng(41)
    for _ in range(22):                                      # jagged shards
        x, y = r(28) + 2, r(28) + 2
        s = 2 + r(3)
        c.poly([(x, y), (x + s, y + 1), (x + s - 1, y + s), (x - 1, y + s - 1)],
               "stone_dark", (DEEP, SHADOW, BASE, LIGHT)[r(4)], lock=True)
    _speckle(c, "obsidian", 17, 12, (BASE, DEEP), size=2)
    _bevel(c, "stone_dark", top=LIGHT, bottom=DEEP)


@icon(BLK, "Sand", bleed=True)
def blk_sand(c):
    _grad(c, "sand", (HILITE, LIGHT, BASE, BASE, SHADOW))
    r = _rng(63)
    for y in range(3, N - 3, 4):                             # wind ripples
        off = r(4)
        for x in range(0, N, 2):
            c.px(x + off % 2, y + ((x // 4) % 2), "sand", SHADOW, lock=True)
            c.px(x + off % 2, y - 1 + ((x // 4) % 2), "sand", HILITE, lock=True)
    _speckle(c, "sand", 77, 22, (HILITE, SHADOW))
    _bevel(c, "sand")


@icon(BLK, "Gravel", bleed=True)
def blk_gravel(c):
    _fill(c, "stone_dark", SHADOW)
    r = _rng(29)
    for _ in range(30):                                      # loose pebbles
        x, y = r(30) + 1, r(30) + 1
        rad = 1.6 + r(3) * 0.6
        tone = ("stone", "stone_dark", "iron")[r(3)]
        c.disc(x, y, rad, tone, DEEP, lock=True)
        c.disc(x, y, rad - 0.8, tone, BASE, lock=True)
        c.px(x - 1, y - 1, tone, LIGHT, lock=True)
    _bevel(c, "stone_dark", top=LIGHT, bottom=DEEP)


@icon(BLK, "Snow Block", bleed=True)
def blk_snow(c):
    _fill(c, "ice", LIGHT)                                   # cool flat base
    for x, y, rad in ((7, 9, 6), (21, 6, 5), (14, 19, 6.5), (27, 21, 4.5),
                      (2, 22, 4)):
        c.disc(x, y, rad, "white", HILITE, lock=True)        # drifted mounds
        c.disc(x - 1, y - 2, rad - 2, "white", SPEC, lock=True)
        c.disc(x, y + 1, rad - 0.5, "__dip__")               # shadow pocket
    for y in range(N):                                       # dip only where
        for x in range(N):                                   # it isn't snow
            cell = c.g[y][x]
            if cell and cell[0] == "__dip__":
                c.px(x, y, "ice", BASE, lock=True)
    for x, y, rad in ((7, 9, 6), (21, 6, 5), (14, 19, 6.5), (27, 21, 4.5),
                      (2, 22, 4)):
        c.disc(x, y, rad, "white", HILITE, lock=True)
        c.disc(x - 1, y - 2, rad - 2, "white", SPEC, lock=True)
    _speckle(c, "white", 13, 14, (HILITE, SPEC), margin=3)
    _bevel(c, "white", seam=SHADOW, top=SPEC, bottom=SHADOW)


@icon(BLK, "Clay Block", bleed=True)
def blk_clay(c):
    _grad(c, "clay", (LIGHT, BASE, BASE, SHADOW))
    r = _rng(37)
    for _ in range(16):                                      # gentle mottling
        x, y = r(28) + 2, r(28) + 2
        c.disc(x, y, 1.4 + r(2) * 0.6, "clay",
               (LIGHT, SHADOW)[r(2)], lock=True)
    for y in (10, 22):                                       # two throw lines
        c.line(1, y, N - 2, y, "clay", SHADOW, lock=True)
        c.line(1, y - 1, N - 2, y - 1, "clay", LIGHT, lock=True)
    _speckle(c, "clay", 173, 10, (HILITE, SHADOW))
    _bevel(c, "clay")


# ---------------------------------------------------------------- ore veins
def _ore_block(c, ore, spots, matrix="stone", shape="round", seed=5):
    _grad(c, matrix, (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, matrix, seed, 24, (LIGHT, SHADOW, DEEP))
    _nuggets(c, ore, spots, shape)
    _bevel(c, matrix)


@icon(BLK, "Coal Vein", bleed=True)
def blk_coal_vein(c):
    _ore_block(c, "coal", [(8, 9), (21, 8), (13, 20), (24, 22)], seed=101)


@icon(BLK, "Iron Vein", bleed=True)
def blk_iron_vein(c):
    _ore_block(c, "iron", [(9, 8), (22, 11), (14, 21), (25, 23)],
               matrix="stone_dark", seed=103)


@icon(BLK, "Gold Vein", bleed=True)
def blk_gold_vein(c):
    _ore_block(c, "gold", [(8, 10), (20, 7), (15, 20), (25, 21)],
               matrix="stone_dark", seed=107)


@icon(BLK, "Diamond Vein", bleed=True)
def blk_diamond_vein(c):
    _ore_block(c, "diamond", [(9, 9), (22, 12), (14, 22)],
               matrix="stone_dark", shape="gem", seed=109)


@icon(BLK, "Ruby Vein", bleed=True)
def blk_ruby_vein(c):
    _ore_block(c, "ruby", [(10, 8), (22, 10), (13, 21), (25, 23)],
               shape="gem", seed=113)


@icon(BLK, "Emerald Vein", bleed=True)
def blk_emerald_vein(c):
    _ore_block(c, "emerald", [(9, 11), (21, 8), (16, 22)],
               shape="gem", seed=127)


# ---------------------------------------------------------------- built set
@icon(BLK, "Brick Wall", bleed=True)
def blk_brick_wall(c):
    _bricks(c, "brick", "clay", rows=4, seed=19)
    _bevel(c, "brick", top=LIGHT)


@icon(BLK, "Stone Brick", bleed=True)
def blk_stone_brick(c):
    _bricks(c, "stone", "stone_dark", rows=4, seed=23)
    _speckle(c, "stone", 47, 14, (LIGHT, SHADOW), margin=3)
    _bevel(c, "stone")


@icon(BLK, "Sandstone Brick", bleed=True)
def blk_sandstone_brick(c):
    _bricks(c, "sandstone", "wood_dark", rows=4, seed=29, course=8)
    _speckle(c, "sand", 53, 14, (HILITE, SHADOW), margin=3)
    _bevel(c, "sandstone")


@icon(BLK, "Wood Plank", bleed=True)
def blk_wood_plank(c):
    _fill(c, "wood_dark", DEEP)
    for i, y0 in enumerate((0, 11, 22)):                     # three boards
        y1 = min(N - 1, y0 + 9)
        c.rect(0, y0, N - 1, y1, "wood", BASE, lock=True)
        c.line(0, y0, N - 1, y0, "wood_light", LIGHT, lock=True)
        c.line(0, y1, N - 1, y1, "wood", SHADOW, lock=True)
        for gx in range(2 + i * 3, N, 9):                    # grain
            c.line(gx, y0 + 3, gx + 5, y0 + 3, "wood", SHADOW, lock=True)
            c.line(gx + 2, y0 + 6, gx + 6, y0 + 6, "wood_dark", SHADOW,
                   lock=True)
    c.disc(23, 6, 2.2, "wood_dark", SHADOW, lock=True)       # knot
    c.disc(23, 6, 1.2, "wood", BASE, lock=True)
    _bevel(c, "wood")


@icon(BLK, "Log Block", bleed=True)
def blk_log(c):
    _grad(c, "bark", (LIGHT, BASE, BASE, SHADOW))
    for x in range(1, N - 1, 5):                             # vertical bark
        c.line(x, 1, x, N - 2, "bark", DEEP, lock=True)
        c.line(x + 1, 1, x + 1, N - 2, "bark", LIGHT, lock=True)
    c.disc(16, 16, 9.5, "wood", BASE, lock=True)             # cut face
    c.disc(16, 16, 9.5, "wood_dark", DEEP, lock=True)
    c.disc(16, 16, 8.5, "wood_light", LIGHT, lock=True)
    for rad in (6.5, 4.5, 2.5):                              # growth rings
        c.ring(16, 16, rad, 1, "wood", SHADOW, lock=True)
    c.px(15, 16, "wood_dark", DEEP, lock=True)
    _bevel(c, "bark")


@icon(BLK, "Marble Tile", bleed=True)
def blk_marble(c):
    _grad(c, "marble", (SPEC, SPEC, HILITE, HILITE, LIGHT))
    # soft grey veining -- suggestion of depth, not cracks
    for pts in (((0, 23), (8, 16), (15, 19), (23, 9), (31, 12)),
                ((0, 6), (9, 3), (17, 7), (25, 4), (31, 8))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "ui_light", SHADOW, lock=True)
            c.line(pts[i][0], pts[i][1] + 1, pts[i + 1][0], pts[i + 1][1] + 1,
                   "ui_light", BASE, lock=True)
    for a, b in (((8, 16), (6, 10)), ((23, 9), (26, 15)), ((15, 19), (16, 26))):
        c.line(*a, *b, "ui_light", BASE, lock=True)          # hairline branches
    _speckle(c, "marble", 167, 8, (SPEC, LIGHT), margin=4)
    _bevel(c, "marble", seam=SHADOW, top=SPEC, bottom=LIGHT)


@icon(BLK, "Checker Tile", bleed=True)
def blk_checker(c):
    for gy in range(4):
        for gx in range(4):
            dark = (gx + gy) % 2 == 1
            ramp = "ui_dark" if dark else "white"
            x0, y0 = gx * 8, gy * 8
            c.rect(x0, y0, x0 + 7, y0 + 7, ramp, BASE, lock=True)
            c.line(x0, y0, x0 + 7, y0, ramp, LIGHT, lock=True)
            c.line(x0, y0 + 7, x0 + 7, y0 + 7, ramp, SHADOW, lock=True)
            if not dark:
                c.px(x0 + 1, y0 + 1, ramp, SPEC, lock=True)
    _bevel(c, "ui_dark", top=LIGHT)


@icon(BLK, "Metal Plate", bleed=True)
def blk_metal_plate(c):
    _grad(c, "iron", (HILITE, LIGHT, BASE, BASE, SHADOW))
    c.rect(0, 12, N - 1, 14, "steel", SHADOW, lock=True)     # panel seam
    c.rect(0, 12, N - 1, 12, "iron", HILITE, lock=True)
    for x, y in ((5, 6), (26, 6), (5, 25), (26, 25)):        # rivets
        c.disc(x, y, 3.2, "steel", DEEP, lock=True)
        c.disc(x, y, 2.4, "silver", BASE, lock=True)
        c.disc(x - 0.6, y - 0.8, 1.3, "silver", HILITE, lock=True)
        c.px(x - 1, y - 1, "silver", SPEC, lock=True)
    c.poly([(8, 31), (17, 16), (21, 16), (12, 31)], "silver", HILITE,
           lock=True)                                        # brushed sheen
    _bevel(c, "iron")


@icon(BLK, "Glass Block", bleed=True)
def blk_glass(c):
    _grad(c, "glass", (HILITE, LIGHT, LIGHT, BASE))
    c.frame(2, 2, N - 3, N - 3, "steel", BASE, lock=True)    # pane frame
    c.frame(3, 3, N - 4, N - 4, "steel", SHADOW, lock=True)
    c.poly([(7, 28), (18, 5), (23, 5), (12, 28)], "white", SPEC, lock=True)
    c.poly([(19, 28), (26, 12), (29, 12), (23, 28)], "white", HILITE,
           lock=True)
    _bevel(c, "glass", seam=SHADOW, top=SPEC, bottom=SHADOW)


@icon(BLK, "Neon Block", bleed=True)
def blk_neon(c):
    _fill(c, "night", DEEP)
    c.rect(2, 2, N - 3, N - 3, "night", SHADOW, lock=True)
    c.frame(5, 5, N - 6, N - 6, "aqua", BASE, lock=True)     # glow tube
    c.frame(6, 6, N - 7, N - 7, "aqua", HILITE, lock=True)
    c.frame(7, 7, N - 8, N - 8, "white", SPEC, lock=True)
    c.rect(13, 13, 18, 18, "aqua", HILITE, lock=True)
    c.rect(14, 14, 17, 17, "white", SPEC, lock=True)
    for x, y in ((3, 3), (28, 3), (3, 28), (28, 28)):
        c.px(x, y, "aqua", LIGHT, lock=True)
    _bevel(c, "night", top=SHADOW, bottom=OUTLINE)


# ------------------------------------------------------------------- nature
@icon(BLK, "Leaves", bleed=True)
def blk_leaves(c):
    _fill(c, "leaf_dark", DEEP)
    r = _rng(59)
    for _ in range(26):                                      # clustered foliage
        x, y = r(30) + 1, r(30) + 1
        rad = 3 + r(3)
        tone = ("leaf", "leaf_dark", "leaf_light")[r(3)]
        c.disc(x, y, rad, tone, BASE, lock=True)
        c.disc(x - 1, y - 1, rad - 2, tone, LIGHT, lock=True)
    for _ in range(9):
        x, y = r(28) + 2, r(28) + 2
        c.px(x, y, "leaf_light", HILITE, lock=True)
    for x, y in ((7, 21), (24, 9)):                          # berries
        c.disc(x, y, 1.6, "ruby", BASE, lock=True)
        c.px(x - 1, y - 1, "ruby", HILITE, lock=True)
    _bevel(c, "leaf", top=HILITE, bottom=DEEP)


@icon(BLK, "Bamboo Block", bleed=True)
def blk_bamboo(c):
    _fill(c, "moss", DEEP)
    for x0 in (0, 8, 16, 24):                                # four culms
        c.rect(x0, 0, x0 + 6, N - 1, "bamboo", BASE, lock=True)
        c.rect(x0, 0, x0 + 1, N - 1, "bamboo", LIGHT, lock=True)
        c.rect(x0 + 1, 0, x0 + 1, N - 1, "bamboo", HILITE, lock=True)
        c.rect(x0 + 6, 0, x0 + 6, N - 1, "bamboo", SHADOW, lock=True)
        for y in range(6 + (x0 % 3) * 3, N, 11):             # node rings
            c.line(x0, y, x0 + 6, y, "moss", SHADOW, lock=True)
            c.line(x0, y + 1, x0 + 6, y + 1, "bamboo", HILITE, lock=True)
    _bevel(c, "bamboo", top=HILITE, bottom=SHADOW)


@icon(BLK, "Cactus Block", bleed=True)
def blk_cactus(c):
    _grad(c, "cactus", (LIGHT, BASE, BASE, SHADOW))
    for x0 in (3, 11, 19, 27):                               # fleshy ribs
        c.line(x0, 0, x0, N - 1, "cactus", DEEP, lock=True)
        c.line(x0 + 1, 0, x0 + 1, N - 1, "cactus", HILITE, lock=True)
    for y in range(3, N - 2, 7):                             # areoles + spines
        for x0 in (7, 15, 23):
            c.px(x0, y, "wheat", LIGHT, lock=True)
            c.px(x0 - 1, y - 1, "wheat", HILITE, lock=True)
            c.px(x0 + 1, y + 1, "wheat", BASE, lock=True)
    _bevel(c, "cactus")


@icon(BLK, "Mushroom Block", bleed=True)
def blk_mushroom(c):
    _grad(c, "red", (LIGHT, BASE, BASE, SHADOW))
    for x, y, rad in ((8, 8, 5), (22, 11, 4.5), (14, 22, 5), (27, 24, 3.5),
                      (3, 21, 3)):
        c.disc(x, y, rad, "cream", DEEP, lock=True)          # spore patches
        c.disc(x, y, rad - 1, "cream", LIGHT, lock=True)
        c.disc(x - 1, y - 1, rad - 2.6, "white", SPEC, lock=True)
    _speckle(c, "red", 71, 10, (HILITE, SHADOW), margin=3)
    _bevel(c, "red")


@icon(BLK, "Vine Block", bleed=True)
def blk_vine(c):
    _grad(c, "bark", (SHADOW, SHADOW, DEEP, DEEP))           # dark wall behind
    _speckle(c, "bark", 83, 14, (BASE, DEEP))
    r = _rng(89)
    for x0, first in ((6, 3), (16, 9), (26, 6)):             # three runners
        x = x0
        drops = {first, first + 11 + r(4), first + 22 + r(3)}
        for y in range(0, N):
            c.px(x, y, "leaf_dark", BASE, lock=True)         # thin stem
            c.px(x - 1, y, "leaf", LIGHT, lock=True)
            if y in drops:                                   # staggered leaves
                side = 1 if r(2) else -1
                for dx, dy, lv in ((2, 0, BASE), (3, 0, BASE), (2, 1, BASE),
                                   (4, 1, SHADOW), (2, -1, LIGHT),
                                   (3, -1, BASE)):
                    c.px(x + side * dx, y + dy, "leaf", lv, lock=True)
                c.px(x + side * 2, y - 1, "leaf_light", HILITE, lock=True)
            if y % 7 == 0:
                x += 1 if r(2) else -1
            x = max(2, min(N - 6, x))
    _bevel(c, "bark", top=LIGHT, bottom=OUTLINE)


@icon(BLK, "Hay Bale", bleed=True)
def blk_hay(c):
    _grad(c, "wheat", (LIGHT, BASE, BASE, SHADOW))
    r = _rng(97)
    for y in range(1, N - 1, 2):                             # straw strands
        for x in range(0, N, 3):
            lv = (LIGHT, BASE, SHADOW, HILITE)[r(4)]
            c.rect(x, y, x + 2, y, "wheat", lv, lock=True)
    for x0 in (6, 24):                                       # baling twine
        c.rect(x0, 0, x0 + 2, N - 1, "leather", BASE, lock=True)
        c.rect(x0, 0, x0, N - 1, "leather", LIGHT, lock=True)
        c.rect(x0 + 2, 0, x0 + 2, N - 1, "leather", DEEP, lock=True)
    _bevel(c, "wheat")


# ------------------------------------------------------------ liquids & fx
@icon(BLK, "Lava", bleed=True)
def blk_lava(c):
    _grad(c, "lava", (HILITE, BASE, BASE, SHADOW))
    r = _rng(131)
    for _ in range(14):                                      # convection cells
        x, y = r(28) + 2, r(28) + 2
        rad = 2 + r(3)
        c.disc(x, y, rad, "lava", DEEP, lock=True)
        c.disc(x, y, rad - 1, "flame", BASE, lock=True)
        c.disc(x - 0.5, y - 0.5, rad - 2, "flame_hot", HILITE, lock=True)
    for x, y in ((7, 9), (21, 20), (14, 5)):                 # white-hot cores
        c.disc(x, y, 1.4, "flame_hot", SPEC, lock=True)
    c.rect(0, 0, N - 1, 2, "flame_hot", HILITE, lock=True)   # molten surface
    c.rect(0, 0, N - 1, 0, "flame_hot", SPEC, lock=True)
    _bevel(c, "lava", seam=OUTLINE, top=HILITE, bottom=DEEP)


@icon(BLK, "Water", bleed=True)
def blk_water(c):
    _grad(c, "water", (HILITE, LIGHT, BASE, BASE, SHADOW))
    for y in range(4, N - 2, 6):                             # caustic bands
        for x in range(0, N, 8):
            off = (y // 6) * 3
            c.line(x + off % 8, y, x + 3 + off % 8, y, "aqua", HILITE,
                   lock=True)
            c.line(x + 1 + off % 8, y + 1, x + 4 + off % 8, y + 1, "water",
                   SHADOW, lock=True)
    c.rect(0, 0, N - 1, 2, "aqua", HILITE, lock=True)        # surface film
    c.rect(0, 0, N - 1, 0, "white", SPEC, lock=True)
    for x, y in ((9, 12), (23, 21)):                         # bubbles
        c.ring(x, y, 2.2, 1, "aqua", SPEC, lock=True)
    _bevel(c, "water", seam=DEEP, top=HILITE, bottom=SHADOW)


@icon(BLK, "Ice", bleed=True)
def blk_ice(c):
    _grad(c, "ice", (SPEC, HILITE, LIGHT, BASE, SHADOW))
    for pts in (((2, 18), (11, 6), (16, 12), (24, 2)),
                ((6, 30), (13, 21), (22, 24), (30, 15)),
                ((16, 12), (13, 21))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "ice", SHADOW, lock=True)
    c.poly([(4, 27), (14, 4), (18, 4), (8, 27)], "white", SPEC, lock=True)
    c.poly([(20, 27), (27, 9), (30, 9), (24, 27)], "white", HILITE, lock=True)
    for x, y in ((10, 15), (24, 20)):                        # frozen bubbles
        c.disc(x, y, 1.6, "white", SPEC, lock=True)
    _bevel(c, "ice", seam=SHADOW, top=SPEC)


@icon(BLK, "Slime", bleed=True)
def blk_slime(c):
    _grad(c, "poison", (HILITE, BASE, BASE, SHADOW))
    c.frame(3, 3, N - 4, N - 4, "poison", DEEP, lock=True)   # gelatin skin
    c.rect(4, 4, N - 5, N - 5, "poison", LIGHT, lock=True)
    c.rect(6, 6, N - 7, N - 7, "poison", BASE, lock=True)
    for x, y, rad in ((10, 11, 3), (21, 18, 2.4), (15, 23, 2)):
        c.disc(x, y, rad, "poison", DEEP, lock=True)         # suspended bubbles
        c.disc(x, y, rad - 1, "leaf_light", HILITE, lock=True)
    c.poly([(7, 12), (10, 7), (14, 7), (10, 13)], "white", SPEC, lock=True)
    _bevel(c, "poison", top=HILITE, bottom=DEEP)


@icon(BLK, "Cloud Block", bleed=True)
def blk_cloud(c):
    _fill(c, "white", HILITE)
    r = _rng(137)
    for _ in range(12):                                      # billowed top
        x, y = r(30) + 1, r(16) + 1
        c.disc(x, y, 4 + r(4), "white", SPEC, lock=True)
    for x, y, rad in ((5, 24, 5), (16, 26, 5.5), (27, 24, 4.5)):
        c.disc(x, y, rad, "ui_light", LIGHT, lock=True)      # shaded belly
        c.disc(x, y + 1, rad - 2, "ui_light", BASE, lock=True)
    c.rect(0, N - 2, N - 1, N - 1, "ui_light", SHADOW, lock=True)
    _bevel(c, "ui_light", seam=SHADOW, top=SPEC, bottom=SHADOW)


# ------------------------------------------------------------------ special
@icon(BLK, "Obsidian", bleed=True)
def blk_obsidian(c):
    _grad(c, "obsidian", (BASE, BASE, SHADOW, DEEP))
    for pts in (((0, 12), (9, 4), (17, 10), (26, 3), (31, 8)),
                ((0, 22), (8, 17), (15, 24), (25, 18), (31, 24)),
                ((9, 4), (8, 17)), ((17, 10), (15, 24))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "obsidian", OUTLINE, lock=True)
    for x, y in ((5, 8), (20, 6), (11, 20), (27, 21)):       # glassy facets
        c.poly([(x, y - 3), (x + 4, y), (x, y + 3), (x - 4, y)], "obsidian",
               LIGHT, lock=True)
        c.px(x - 1, y - 1, "magic", HILITE, lock=True)
    _bevel(c, "obsidian", seam=OUTLINE, top=LIGHT, bottom=OUTLINE)


@icon(BLK, "Crystal Block", bleed=True)
def blk_crystal(c):
    _grad(c, "night", (SHADOW, DEEP, DEEP, OUTLINE))         # dark matrix
    _speckle(c, "night", 181, 12, (BASE, DEEP), margin=3)
    for x, y, w, h in ((8, 6, 5, 12), (21, 4, 5, 13), (15, 20, 5, 9)):
        body = [(x, y - 3), (x + w, y + 2), (x + w, y + h), (x, y + h + 2),
                (x - w, y + h), (x - w, y + 2)]
        c.poly(body, "crystal", DEEP, lock=True)             # shard + contour
        for i in range(len(body)):
            a, b = body[i], body[(i + 1) % len(body)]
            c.line(a[0], a[1], b[0], b[1], "crystal", OUTLINE, lock=True)
        c.poly([(x, y - 2), (x + w - 1, y + 2), (x, y + h),
                (x - w + 1, y + 2)], "crystal", BASE, lock=True)
        c.poly([(x, y - 2), (x, y + h), (x - w + 1, y + 2)], "aqua",
               LIGHT, lock=True)                             # lit face
        c.poly([(x, y - 2), (x, y + 4), (x - w + 2, y + 2)], "aqua",
               SPEC, lock=True)
        c.poly([(x + w - 1, y + 2), (x + w - 1, y + h - 1), (x, y + h)],
               "crystal", SHADOW, lock=True)
        c.px(x - 1, y + 1, "white", SPEC, lock=True)
    _bevel(c, "night", seam=OUTLINE, top=SHADOW, bottom=OUTLINE)


@icon(BLK, "Magic Block", bleed=True)
def blk_magic(c):
    _grad(c, "magic_deep", (BASE, BASE, SHADOW, DEEP))
    c.ring(16, 16, 12, 1.4, "magic", BASE, lock=True)        # bound sigil
    c.ring(16, 16, 8, 1.2, "magic", LIGHT, lock=True)
    for i in range(6):                                       # rune spokes
        import math
        a = i * math.pi / 3
        c.line(16 + math.cos(a) * 8, 16 + math.sin(a) * 8,
               16 + math.cos(a) * 12, 16 + math.sin(a) * 12,
               "amethyst", HILITE, lock=True)
    c.disc(16, 16, 4.5, "amethyst", HILITE, lock=True)
    c.disc(16, 16, 2.6, "white", SPEC, lock=True)
    _speckle(c, "magic", 139, 10, (LIGHT, HILITE), margin=3)
    _bevel(c, "magic_deep", top=LIGHT, bottom=OUTLINE)


@icon(BLK, "Portal Block", bleed=True)
def blk_portal(c):
    _fill(c, "night", DEEP)
    c.rect(1, 1, N - 2, N - 2, "night", SHADOW, lock=True)
    for i, (rx, ry, ramp, lv) in enumerate((
            (13, 14, "magic_deep", BASE), (10, 11, "magic", BASE),
            (7, 8, "amethyst", LIGHT), (4, 5, "aqua", HILITE),
            (2, 2.5, "white", SPEC))):
        c.ellipse(16, 16, rx, ry, ramp, lv, lock=True)       # swirling throat
    for x, y in ((6, 6), (25, 7), (5, 25), (26, 24), (16, 3), (16, 29)):
        c.px(x, y, "aqua", HILITE, lock=True)
    _bevel(c, "night", top=SHADOW, bottom=OUTLINE)


@icon(BLK, "Candy Block", bleed=True)
def blk_candy(c):
    _fill(c, "white", HILITE)
    for i in range(-N, N, 10):                               # diagonal stripes
        for t in range(5):
            c.line(i + t, 0, i + t + N, N - 1, "pink", BASE, lock=True)
        c.line(i, 0, i + N, N - 1, "pink", HILITE, lock=True)
        c.line(i + 4, 0, i + 4 + N, N - 1, "pink", SHADOW, lock=True)
    c.poly([(3, 26), (12, 4), (16, 4), (7, 26)], "white", SPEC, lock=True)
    _speckle(c, "aqua", 149, 8, (HILITE, SPEC), margin=4)
    _bevel(c, "pink", seam=SHADOW, top=SPEC)


@icon(BLK, "Spike Block", bleed=True)
def blk_spikes(c):
    _grad(c, "stone_dark", (BASE, SHADOW, SHADOW, DEEP))
    _speckle(c, "stone_dark", 151, 14, (LIGHT, DEEP))
    for x0 in (2, 10, 18, 26):                               # bristling spikes
        c.poly([(x0, 26), (x0 + 3, 3), (x0 + 6, 26)], "silver", BASE,
               lock=True)
        c.poly([(x0, 26), (x0 + 3, 3), (x0 + 3, 26)], "silver", LIGHT,
               lock=True)
        c.px(x0 + 3, 4, "white", SPEC, lock=True)
        c.line(x0, 26, x0 + 6, 26, "steel", DEEP, lock=True)
    c.rect(0, 27, N - 1, N - 1, "stone_dark", SHADOW, lock=True)
    _bevel(c, "stone_dark", top=LIGHT, bottom=DEEP)


# --------------------------------------------------------------- background
def _background(c, ramp):
    """Backgrounds sit behind the player: darker, flatter, recessed bevel."""
    _bevel(c, ramp, seam=OUTLINE, top=SHADOW, bottom=DEEP)


@icon(BLK, "Cave Background", bleed=True)
def blk_bg_cave(c):
    _grad(c, "stone_dark", (SHADOW, SHADOW, DEEP, DEEP))
    _speckle(c, "stone_dark", 157, 26, (BASE, DEEP, OUTLINE))
    for pts in (((3, 5), (11, 12), (7, 22)), ((21, 4), (26, 14), (19, 25))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "stone_dark", OUTLINE, lock=True)
    _background(c, "stone_dark")


@icon(BLK, "Wood Background", bleed=True)
def blk_bg_wood(c):
    _fill(c, "wood_dark", DEEP)
    for y0 in (0, 8, 16, 24):                                # recessed boards
        c.rect(0, y0 + 1, N - 1, y0 + 6, "wood_dark", SHADOW, lock=True)
        c.line(0, y0 + 1, N - 1, y0 + 1, "wood_dark", BASE, lock=True)
        for gx in range(1 + (y0 // 8) * 4, N, 11):
            c.line(gx, y0 + 4, gx + 5, y0 + 4, "wood_dark", DEEP, lock=True)
    _background(c, "wood_dark")


@icon(BLK, "Brick Background", bleed=True)
def blk_bg_brick(c):
    _bricks(c, "brick", "clay", rows=4, seed=163)
    for y in range(N):                                       # push it back
        for x in range(N):
            cell = c.g[y][x]
            if cell:
                ramp, lv, _ = cell
                c.px(x, y, ramp, max(OUTLINE, lv - 2), lock=True)
    _background(c, "brick")


@icon(BLK, "Sky Background", bleed=True)
def blk_bg_sky(c):
    _grad(c, "ui_blue", (HILITE, LIGHT, LIGHT, BASE, BASE))
    for x, y, rad in ((7, 9, 5), (13, 7, 4), (21, 11, 4.5), (26, 8, 3)):
        c.disc(x, y, rad, "white", HILITE, lock=True)        # soft clouds
        c.disc(x - 1, y - 1, rad - 2, "white", SPEC, lock=True)
    for x, y, rad in ((18, 24, 4), (24, 26, 3.5), (6, 27, 3)):
        c.disc(x, y, rad, "cloth", LIGHT, lock=True)
    _background(c, "ui_blue")
