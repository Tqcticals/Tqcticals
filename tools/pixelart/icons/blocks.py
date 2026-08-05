"""World blocks -- the placeable tiles of the sandbox.

Every sprite here fills its whole 32x32 cell so it tiles edge-to-edge in the
world, and carries a chunky bevel plus a dark seam so a wall of forty still
reads as forty individual blocks rather than one noisy surface. That per-tile
bevel is the thing that makes a 2D sandbox world legible.

Rendering leans on the full seven tonal stops -- deep crevice darks (DEEP) and
wet speculars (SPEC) either side of the usual five -- which is what gives the
glossy, moulded look instead of a flat pattern.
"""

from pixelcore import BASE, DEEP, HILITE, LIGHT, OUTLINE, SHADOW, SPEC
from registry import icon

# Blocks are grouped by the job they do in the world, which is how a build
# menu wants them sorted.
GROUND = "ground"
ORE = "ore"
BUILT = "built"
NATURE = "nature"
LIQUID = "liquid"
SPECIAL = "special"
BG = "background"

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
@icon(GROUND, "Dirt")
def blk_dirt(c):
    _grad(c, "dirt", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "dirt", 11, 26, (LIGHT, SHADOW, DEEP))
    _speckle(c, "dirt_dark", 23, 10, (BASE, SHADOW), size=2)
    for x, y in ((6, 9), (19, 7), (11, 20), (24, 22)):
        c.disc(x, y, 1.6, "stone", SHADOW, lock=True)        # buried pebbles
        c.px(x - 1, y - 1, "stone", LIGHT, lock=True)
    _bevel(c, "dirt")


@icon(GROUND, "Grass Block")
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


@icon(GROUND, "Cave Rock")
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


@icon(GROUND, "Bedrock")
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


@icon(GROUND, "Sand")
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


@icon(GROUND, "Gravel")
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


@icon(GROUND, "Snow Block")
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


@icon(GROUND, "Clay Block")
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


@icon(ORE, "Coal Vein")
def blk_coal_vein(c):
    _ore_block(c, "coal", [(8, 9), (21, 8), (13, 20), (24, 22)], seed=101)


@icon(ORE, "Iron Vein")
def blk_iron_vein(c):
    _ore_block(c, "iron", [(9, 8), (22, 11), (14, 21), (25, 23)],
               matrix="stone_dark", seed=103)


@icon(ORE, "Gold Vein")
def blk_gold_vein(c):
    _ore_block(c, "gold", [(8, 10), (20, 7), (15, 20), (25, 21)],
               matrix="stone_dark", seed=107)


@icon(ORE, "Diamond Vein")
def blk_diamond_vein(c):
    _ore_block(c, "diamond", [(9, 9), (22, 12), (14, 22)],
               matrix="stone_dark", shape="gem", seed=109)


@icon(ORE, "Ruby Vein")
def blk_ruby_vein(c):
    _ore_block(c, "ruby", [(10, 8), (22, 10), (13, 21), (25, 23)],
               shape="gem", seed=113)


@icon(ORE, "Emerald Vein")
def blk_emerald_vein(c):
    _ore_block(c, "emerald", [(9, 11), (21, 8), (16, 22)],
               shape="gem", seed=127)


# ---------------------------------------------------------------- built set
@icon(BUILT, "Brick Wall")
def blk_brick_wall(c):
    _bricks(c, "brick", "clay", rows=4, seed=19)
    _bevel(c, "brick", top=LIGHT)


@icon(BUILT, "Stone Brick")
def blk_stone_brick(c):
    _bricks(c, "stone", "stone_dark", rows=4, seed=23)
    _speckle(c, "stone", 47, 14, (LIGHT, SHADOW), margin=3)
    _bevel(c, "stone")


@icon(BUILT, "Sandstone Brick")
def blk_sandstone_brick(c):
    _bricks(c, "sandstone", "wood_dark", rows=4, seed=29, course=8)
    _speckle(c, "sand", 53, 14, (HILITE, SHADOW), margin=3)
    _bevel(c, "sandstone")


@icon(BUILT, "Wood Plank")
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


@icon(BUILT, "Log Block")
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


@icon(BUILT, "Marble Tile")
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


@icon(BUILT, "Checker Tile")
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


@icon(BUILT, "Metal Plate")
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


@icon(BUILT, "Glass Block")
def blk_glass(c):
    _grad(c, "glass", (HILITE, LIGHT, LIGHT, BASE))
    c.frame(2, 2, N - 3, N - 3, "steel", BASE, lock=True)    # pane frame
    c.frame(3, 3, N - 4, N - 4, "steel", SHADOW, lock=True)
    c.poly([(7, 28), (18, 5), (23, 5), (12, 28)], "white", SPEC, lock=True)
    c.poly([(19, 28), (26, 12), (29, 12), (23, 28)], "white", HILITE,
           lock=True)
    _bevel(c, "glass", seam=SHADOW, top=SPEC, bottom=SHADOW)


@icon(BUILT, "Neon Block")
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
@icon(NATURE, "Leaves")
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


@icon(NATURE, "Bamboo Block")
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


@icon(NATURE, "Cactus Block")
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


@icon(NATURE, "Mushroom Block")
def blk_mushroom(c):
    _grad(c, "red", (LIGHT, BASE, BASE, SHADOW))
    for x, y, rad in ((8, 8, 5), (22, 11, 4.5), (14, 22, 5), (27, 24, 3.5),
                      (3, 21, 3)):
        c.disc(x, y, rad, "cream", DEEP, lock=True)          # spore patches
        c.disc(x, y, rad - 1, "cream", LIGHT, lock=True)
        c.disc(x - 1, y - 1, rad - 2.6, "white", SPEC, lock=True)
    _speckle(c, "red", 71, 10, (HILITE, SHADOW), margin=3)
    _bevel(c, "red")


@icon(NATURE, "Vine Block")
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


@icon(NATURE, "Hay Bale")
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
@icon(LIQUID, "Lava")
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


@icon(LIQUID, "Water")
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


@icon(LIQUID, "Ice")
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


@icon(LIQUID, "Slime")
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


@icon(LIQUID, "Cloud Block")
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
@icon(SPECIAL, "Obsidian")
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


@icon(SPECIAL, "Crystal Block")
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


@icon(SPECIAL, "Magic Block")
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


@icon(SPECIAL, "Portal Block")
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


@icon(SPECIAL, "Candy Block")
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


@icon(SPECIAL, "Spike Block")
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


@icon(BG, "Cave Background")
def blk_bg_cave(c):
    _grad(c, "stone_dark", (SHADOW, SHADOW, DEEP, DEEP))
    _speckle(c, "stone_dark", 157, 26, (BASE, DEEP, OUTLINE))
    for pts in (((3, 5), (11, 12), (7, 22)), ((21, 4), (26, 14), (19, 25))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "stone_dark", OUTLINE, lock=True)
    _background(c, "stone_dark")


@icon(BG, "Wood Background")
def blk_bg_wood(c):
    _fill(c, "wood_dark", DEEP)
    for y0 in (0, 8, 16, 24):                                # recessed boards
        c.rect(0, y0 + 1, N - 1, y0 + 6, "wood_dark", SHADOW, lock=True)
        c.line(0, y0 + 1, N - 1, y0 + 1, "wood_dark", BASE, lock=True)
        for gx in range(1 + (y0 // 8) * 4, N, 11):
            c.line(gx, y0 + 4, gx + 5, y0 + 4, "wood_dark", DEEP, lock=True)
    _background(c, "wood_dark")


@icon(BG, "Brick Background")
def blk_bg_brick(c):
    _bricks(c, "brick", "clay", rows=4, seed=163)
    for y in range(N):                                       # push it back
        for x in range(N):
            cell = c.g[y][x]
            if cell:
                ramp, lv, _ = cell
                c.px(x, y, ramp, max(OUTLINE, lv - 2), lock=True)
    _background(c, "brick")


@icon(BG, "Sky Background")
def blk_bg_sky(c):
    _grad(c, "ui_blue", (HILITE, LIGHT, LIGHT, BASE, BASE))
    for x, y, rad in ((7, 9, 5), (13, 7, 4), (21, 11, 4.5), (26, 8, 3)):
        c.disc(x, y, rad, "white", HILITE, lock=True)        # soft clouds
        c.disc(x - 1, y - 1, rad - 2, "white", SPEC, lock=True)
    for x, y, rad in ((18, 24, 4), (24, 26, 3.5), (6, 27, 3)):
        c.disc(x, y, rad, "cloth", LIGHT, lock=True)
    _background(c, "ui_blue")


# ===========================================================================
# Second wave -- rounding the set out to a full world's worth of tiles.
# ===========================================================================

# ------------------------------------------------------------- more ground
@icon(GROUND, "Mud")
def blk_mud(c):
    _grad(c, "dirt_dark", (BASE, BASE, SHADOW, DEEP))
    r = _rng(211)
    for _ in range(14):                                      # wet slumped mass
        x, y = r(28) + 2, r(28) + 2
        c.disc(x, y, 2 + r(3), "dirt_dark", (SHADOW, DEEP)[r(2)], lock=True)
    for x, y, rx in ((8, 11, 5), (21, 20, 4), (14, 26, 3.5)):
        c.ellipse(x, y, rx, rx * 0.5, "dirt_dark", DEEP, lock=True)   # puddles
        c.ellipse(x, y, rx - 1, rx * 0.34, "steel", SHADOW, lock=True)
        c.ellipse(x, y - 1, rx - 1.8, rx * 0.2, "ui_light", SHADOW,
                  lock=True)                                 # cold sky reflection
        c.px(x - 1, y - 1, "ui_light", LIGHT, lock=True)     # wet glint
    _bevel(c, "dirt_dark", top=LIGHT, bottom=OUTLINE)


@icon(GROUND, "Farmland")
def blk_farmland(c):
    _grad(c, "dirt", (LIGHT, BASE, BASE, SHADOW))
    for y0 in (2, 12, 22):                                   # tilled furrows
        c.rect(0, y0, N - 1, y0 + 5, "dirt_dark", SHADOW, lock=True)
        c.line(0, y0, N - 1, y0, "dirt", HILITE, lock=True)
        c.line(0, y0 + 5, N - 1, y0 + 5, "dirt_dark", DEEP, lock=True)
    _speckle(c, "dirt", 217, 16, (LIGHT, DEEP))
    for x in range(4, N, 9):                                 # sown seed
        c.px(x, 5, "wheat", LIGHT, lock=True)
        c.px(x + 3, 15, "wheat", LIGHT, lock=True)
        c.px(x + 1, 25, "wheat", LIGHT, lock=True)
    _bevel(c, "dirt")


@icon(GROUND, "Red Sand")
def blk_red_sand(c):
    _grad(c, "clay", (HILITE, LIGHT, BASE, BASE, SHADOW))
    r = _rng(223)
    for y in range(3, N - 3, 4):                             # wind ripples
        off = r(4)
        for x in range(0, N, 2):
            c.px(x + off % 2, y + ((x // 4) % 2), "clay", SHADOW, lock=True)
            c.px(x + off % 2, y - 1 + ((x // 4) % 2), "clay", HILITE, lock=True)
    _speckle(c, "brick", 227, 14, (BASE, SHADOW))
    _bevel(c, "clay")


@icon(GROUND, "Ash Block")
def blk_ash(c):
    _grad(c, "coal", (LIGHT, BASE, BASE, SHADOW))
    r = _rng(229)
    for _ in range(24):                                      # powdery drifts
        x, y = r(28) + 2, r(28) + 2
        c.disc(x, y, 1.5 + r(3) * 0.6, "coal",
               (LIGHT, SHADOW, DEEP)[r(3)], lock=True)
    for x, y in ((9, 12), (22, 8), (15, 23)):                # smouldering embers
        c.px(x, y, "lava", BASE, lock=True)
        c.px(x + 1, y, "flame", LIGHT, lock=True)
    _speckle(c, "stone", 233, 10, (LIGHT, HILITE), margin=3)
    _bevel(c, "coal", top=LIGHT, bottom=OUTLINE)


@icon(GROUND, "Limestone")
def blk_limestone(c):
    _grad(c, "limestone", (HILITE, LIGHT, BASE, BASE, SHADOW))
    for y in (6, 13, 21, 27):                                # sedimentary beds
        c.line(0, y, N - 1, y, "limestone", SHADOW, lock=True)
        c.line(0, y - 1, N - 1, y - 1, "limestone", HILITE, lock=True)
    r = _rng(239)
    for _ in range(12):                                      # shell flecks
        x, y = r(28) + 2, r(28) + 2
        c.rect(x, y, x + 1, y, "limestone", DEEP, lock=True)
    _speckle(c, "sand", 241, 10, (LIGHT, SHADOW), margin=3)
    _bevel(c, "limestone", bottom=SHADOW)


@icon(GROUND, "Granite")
def blk_granite(c):
    _grad(c, "granite", (LIGHT, BASE, BASE, SHADOW))
    r = _rng(251)
    for _ in range(60):                                      # coarse crystals
        x, y = r(30) + 1, r(30) + 1
        tone = ("granite", "stone", "clay", "marble")[r(4)]
        lv = (LIGHT, SHADOW, DEEP, HILITE)[r(4)]
        c.px(x, y, tone, lv, lock=True)
        if r(3) == 0:
            c.px(x + 1, y, tone, lv, lock=True)
    _bevel(c, "granite")


@icon(GROUND, "Basalt")
def blk_basalt(c):
    _grad(c, "basalt", (LIGHT, BASE, BASE, SHADOW))
    for x0 in (0, 8, 16, 24):                                # columnar jointing
        c.line(x0, 0, x0, N - 1, "basalt", OUTLINE, lock=True)
        c.line(x0 + 1, 0, x0 + 1, N - 1, "basalt", LIGHT, lock=True)
        c.line(x0 + 7, 0, x0 + 7, N - 1, "basalt", DEEP, lock=True)
    for x0, y in ((0, 11), (8, 19), (16, 7), (24, 15)):      # column breaks
        c.line(x0, y, x0 + 7, y, "basalt", OUTLINE, lock=True)
        c.line(x0, y + 1, x0 + 7, y + 1, "basalt", LIGHT, lock=True)
    _speckle(c, "basalt", 257, 12, (LIGHT, DEEP), margin=3)
    _bevel(c, "basalt", top=LIGHT, bottom=OUTLINE)


@icon(GROUND, "Permafrost")
def blk_permafrost(c):
    _grad(c, "dirt", (BASE, BASE, SHADOW, DEEP), y0=8)
    _speckle(c, "dirt", 263, 16, (LIGHT, DEEP), margin=3)
    c.rect(0, 0, N - 1, 12, "ice", LIGHT, lock=True)         # frozen crust
    c.rect(0, 0, N - 1, 5, "ice", HILITE, lock=True)
    c.rect(0, 0, N - 1, 2, "white", SPEC, lock=True)
    for x in range(1, N, 4):                                 # short ice fingers
        h = 13 + ((x * 5) % 4)
        c.rect(x, 11, x + 1, h, "ice", BASE, lock=True)
        c.px(x, h, "ice", SHADOW, lock=True)
    for x, y in ((6, 18), (19, 22), (27, 16)):               # trapped crystals
        c.disc(x, y, 1.8, "ice", LIGHT, lock=True)
        c.px(x - 1, y - 1, "white", SPEC, lock=True)
    _bevel(c, "ice", seam=DEEP, top=SPEC, bottom=SHADOW)


# ---------------------------------------------------------------- more ore
@icon(ORE, "Copper Vein")
def blk_copper_vein(c):
    _ore_block(c, "copper", [(9, 9), (21, 7), (14, 20), (25, 22)], seed=269)


@icon(ORE, "Silver Vein")
def blk_silver_vein(c):
    _ore_block(c, "silver", [(8, 11), (22, 9), (15, 22)],
               matrix="stone_dark", seed=271)


@icon(ORE, "Amethyst Vein")
def blk_amethyst_vein(c):
    _ore_block(c, "amethyst", [(10, 9), (22, 12), (14, 22)],
               matrix="stone_dark", shape="gem", seed=277)


@icon(ORE, "Topaz Vein")
def blk_topaz_vein(c):
    _ore_block(c, "topaz", [(9, 10), (21, 8), (16, 21), (26, 23)],
               matrix="sandstone", shape="gem", seed=281)


@icon(ORE, "Crystal Vein")
def blk_crystal_vein(c):
    _grad(c, "stone", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "stone", 283, 22, (LIGHT, SHADOW, DEEP))
    for x, y, h in ((9, 20, 9), (17, 22, 12), (24, 19, 7)):  # shards from rock
        c.poly([(x, y - h), (x + 3, y - h + 4), (x + 3, y), (x - 3, y),
                (x - 3, y - h + 4)], "crystal", DEEP, lock=True)
        c.poly([(x, y - h + 1), (x + 2, y - h + 4), (x, y - h + 6),
                (x - 2, y - h + 4)], "crystal", SPEC, lock=True)
        c.poly([(x + 2, y - h + 4), (x + 2, y - 1), (x, y - 1),
                (x, y - h + 6)], "crystal", SHADOW, lock=True)
        c.px(x - 2, y - h + 5, "white", SPEC, lock=True)
    _bevel(c, "stone")


# -------------------------------------------------------------- more built
@icon(BUILT, "Cobblestone")
def blk_cobblestone(c):
    _fill(c, "stone_dark", DEEP)                             # mortar bed
    r = _rng(293)
    # cobbles run right up to the edge, so the mortar bed never forms a
    # dead border that would merge with the neighbouring tile
    spots = [(6, 6), (18, 5), (27, 8), (9, 15), (21, 16), (29, 18),
             (5, 24), (16, 25), (26, 27), (12, 10), (24, 22),
             (1, 2), (13, 1), (30, 1), (1, 11), (2, 30), (20, 30), (30, 27)]
    for x, y in spots:                                       # rounded cobbles
        rx, ry = 4.6 + r(3) * 0.6, 4 + r(2) * 0.7
        c.ellipse(x, y, rx, ry, "stone", DEEP, lock=True)
        c.ellipse(x, y, rx - 0.9, ry - 0.9, "stone", BASE, lock=True)
        c.ellipse(x - 0.8, y - 0.9, rx - 2.2, ry - 2, "stone", LIGHT, lock=True)
        c.px(x - 1, y - 1, "stone", HILITE, lock=True)
    _bevel(c, "stone", seam=OUTLINE, top=LIGHT, bottom=DEEP)


@icon(BUILT, "Roof Shingle")
def blk_roof_shingle(c):
    _fill(c, "brick", DEEP)
    for row, y0 in enumerate((0, 8, 16, 24)):                # overlapping tiles
        off = 0 if row % 2 == 0 else -5
        for x in range(off, N, 10):
            c.ellipse(x + 5, y0 + 2, 5, 4.5, "brick", BASE, lock=True)
            c.rect(x, y0, x + 9, y0 + 3, "brick", BASE, lock=True)
            c.line(x, y0, x + 9, y0, "brick", LIGHT, lock=True)
            c.ellipse(x + 5, y0 + 1, 4, 3.4, "brick", LIGHT, lock=True)
            c.px(x + 3, y0 + 1, "brick", HILITE, lock=True)
        c.line(0, y0 + 6, N - 1, y0 + 6, "brick", DEEP, lock=True)
    _bevel(c, "brick", top=LIGHT)


@icon(BUILT, "Iron Bars")
def blk_iron_bars(c):
    _grad(c, "night", (SHADOW, DEEP, DEEP, OUTLINE))         # gap behind
    for x0 in (4, 12, 20, 28):                               # vertical bars
        c.rect(x0 - 1, 0, x0 + 1, N - 1, "iron", BASE, lock=True)
        c.line(x0 - 1, 0, x0 - 1, N - 1, "iron", HILITE, lock=True)
        c.line(x0 + 1, 0, x0 + 1, N - 1, "iron", DEEP, lock=True)
    for y in (2, 29):                                        # top and toe rail
        c.rect(0, y - 1, N - 1, y + 1, "iron", BASE, lock=True)
        c.line(0, y - 1, N - 1, y - 1, "iron", HILITE, lock=True)
        c.line(0, y + 1, N - 1, y + 1, "iron", DEEP, lock=True)
    c.frame(0, 0, N - 1, N - 1, "iron", OUTLINE, lock=True)


@icon(BUILT, "Wooden Fence")
def blk_wooden_fence(c):
    _grad(c, "night", (SHADOW, DEEP, DEEP, OUTLINE))
    for y0 in (6, 19):                                       # two rails
        c.rect(0, y0, N - 1, y0 + 5, "wood", BASE, lock=True)
        c.line(0, y0, N - 1, y0, "wood_light", LIGHT, lock=True)
        c.line(0, y0 + 5, N - 1, y0 + 5, "wood", SHADOW, lock=True)
        for gx in range(3, N, 9):
            c.line(gx, y0 + 2, gx + 4, y0 + 2, "wood", SHADOW, lock=True)
    for x0 in (5, 22):                                       # posts
        c.rect(x0, 0, x0 + 5, N - 1, "wood_dark", BASE, lock=True)
        c.line(x0, 0, x0, N - 1, "wood", LIGHT, lock=True)
        c.line(x0 + 5, 0, x0 + 5, N - 1, "wood_dark", DEEP, lock=True)
        c.px(x0 + 2, 9, "iron", LIGHT, lock=True)            # nails
        c.px(x0 + 2, 22, "iron", LIGHT, lock=True)
    c.frame(0, 0, N - 1, N - 1, "wood_dark", OUTLINE, lock=True)


@icon(BUILT, "Ladder")
def blk_ladder(c):
    _grad(c, "night", (SHADOW, DEEP, DEEP, OUTLINE))
    for x0 in (4, 24):                                       # stiles
        c.rect(x0, 0, x0 + 3, N - 1, "wood", BASE, lock=True)
        c.line(x0, 0, x0, N - 1, "wood_light", LIGHT, lock=True)
        c.line(x0 + 3, 0, x0 + 3, N - 1, "wood", SHADOW, lock=True)
    for y in (3, 13, 23):                                    # rungs
        c.rect(6, y, 26, y + 3, "wood_light", BASE, lock=True)
        c.line(6, y, 26, y, "wood_light", HILITE, lock=True)
        c.line(6, y + 3, 26, y + 3, "wood", SHADOW, lock=True)
    c.frame(0, 0, N - 1, N - 1, "wood_dark", OUTLINE, lock=True)


@icon(BUILT, "Window Block")
def blk_window(c):
    _grad(c, "glass", (HILITE, LIGHT, LIGHT, BASE))
    c.poly([(4, 27), (14, 4), (19, 4), (9, 27)], "white", SPEC, lock=True)
    c.poly([(20, 27), (26, 12), (29, 12), (24, 27)], "white", HILITE,
           lock=True)
    c.rect(14, 0, 17, N - 1, "wood", BASE, lock=True)        # mullions
    c.rect(0, 14, N - 1, 17, "wood", BASE, lock=True)
    c.line(14, 0, 14, N - 1, "wood_light", LIGHT, lock=True)
    c.line(0, 14, N - 1, 14, "wood_light", LIGHT, lock=True)
    c.line(17, 0, 17, N - 1, "wood_dark", DEEP, lock=True)
    c.line(0, 17, N - 1, 17, "wood_dark", DEEP, lock=True)
    c.frame(0, 0, N - 1, N - 1, "wood", BASE, lock=True)
    c.frame(1, 1, N - 2, N - 2, "wood_light", LIGHT, lock=True)
    c.frame(0, 0, N - 1, N - 1, "wood_dark", OUTLINE, lock=True)


@icon(BUILT, "Mosaic Tile")
def blk_mosaic(c):
    _fill(c, "stone_dark", DEEP)                             # grout
    tones = ("sapphire", "aqua", "emerald", "amethyst", "topaz", "white")
    r = _rng(307)
    for gy in range(6):
        for gx in range(6):
            tone = tones[(gx + gy * 2 + r(2)) % len(tones)]
            x0, y0 = gx * 5 + 1, gy * 5 + 1
            c.rect(x0, y0, x0 + 3, y0 + 3, tone, BASE, lock=True)
            c.line(x0, y0, x0 + 3, y0, tone, HILITE, lock=True)
            c.px(x0 + 3, y0 + 3, tone, SHADOW, lock=True)
    _bevel(c, "stone_dark", top=LIGHT, bottom=DEEP)


@icon(BUILT, "Concrete")
def blk_concrete(c):
    _grad(c, "stone", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "stone", 311, 30, (LIGHT, SHADOW), margin=3)
    for pts in (((3, 9), (11, 13), (9, 21)),):               # hairline crack
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "stone", DEEP, lock=True)
    for x, y in ((21, 7), (25, 19), (16, 26)):               # aggregate
        c.disc(x, y, 1.6, "stone", SHADOW, lock=True)
        c.px(x - 1, y - 1, "stone", HILITE, lock=True)
    c.line(0, 15, N - 1, 15, "stone", SHADOW, lock=True)     # pour joint
    c.line(0, 16, N - 1, 16, "stone", LIGHT, lock=True)
    _bevel(c, "stone")


@icon(BUILT, "Road Block")
def blk_road(c):
    _grad(c, "coal", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "coal", 313, 34, (LIGHT, SHADOW, DEEP), margin=2)
    _speckle(c, "stone", 317, 12, (BASE, SHADOW), margin=3)
    for y in (13, 18):                                       # centre marking
        c.rect(2, y, 11, y + 1, "yellow", BASE, lock=True)
        c.rect(20, y, 29, y + 1, "yellow", BASE, lock=True)
    c.rect(2, 13, 11, 13, "yellow", HILITE, lock=True)
    c.rect(20, 13, 29, 13, "yellow", HILITE, lock=True)
    _bevel(c, "coal", top=LIGHT, bottom=OUTLINE)


@icon(BUILT, "Steel Girder")
def blk_steel_girder(c):
    _grad(c, "steel", (LIGHT, BASE, BASE, SHADOW))
    c.rect(0, 0, N - 1, 6, "iron", BASE, lock=True)          # I-beam flanges
    c.rect(0, N - 7, N - 1, N - 1, "iron", BASE, lock=True)
    c.rect(0, 0, N - 1, 1, "iron", HILITE, lock=True)
    c.rect(0, 6, N - 1, 6, "steel", DEEP, lock=True)
    c.rect(0, N - 7, N - 1, N - 7, "steel", DEEP, lock=True)
    c.rect(0, N - 2, N - 1, N - 1, "iron", SHADOW, lock=True)
    for x in (7, 24):                                        # lightening holes
        c.disc(x, 16, 4.2, "steel", DEEP, lock=True)
        c.disc(x, 16, 3.2, "night", SHADOW, lock=True)
        c.px(x - 2, 14, "steel", LIGHT, lock=True)
    for x, y in ((4, 3), (16, 3), (28, 3), (4, 28), (16, 28), (28, 28)):
        c.disc(x, y, 1.8, "iron", DEEP, lock=True)           # rivets
        c.disc(x, y, 1.1, "silver", LIGHT, lock=True)
        c.px(x - 1, y - 1, "silver", SPEC, lock=True)
    _bevel(c, "steel", top=LIGHT, bottom=DEEP)


@icon(BUILT, "Rusty Metal")
def blk_rusty_metal(c):
    _grad(c, "iron", (LIGHT, BASE, BASE, SHADOW))
    r = _rng(331)
    for _ in range(16):                                      # corrosion blooms
        x, y = r(28) + 2, r(28) + 2
        rad = 2 + r(4)
        c.disc(x, y, rad, "rust", SHADOW, lock=True)
        c.disc(x, y, rad - 1, "rust", BASE, lock=True)
        c.px(x - 1, y - 1, "rust", LIGHT, lock=True)
    _speckle(c, "rust", 337, 24, (DEEP, BASE), margin=2)
    c.rect(0, 14, N - 1, 15, "iron", DEEP, lock=True)        # panel seam
    for x, y in ((5, 6), (26, 25)):
        c.disc(x, y, 1.8, "iron", DEEP, lock=True)
        c.disc(x, y, 1.1, "iron", LIGHT, lock=True)
    _bevel(c, "iron", top=LIGHT, bottom=DEEP)


@icon(BUILT, "Crate")
def blk_crate(c):
    _grad(c, "wood", (LIGHT, BASE, BASE, SHADOW))
    for y in range(3, N - 2, 6):                             # slat gaps
        c.line(1, y, N - 2, y, "wood_dark", DEEP, lock=True)
        c.line(1, y + 1, N - 2, y + 1, "wood_light", LIGHT, lock=True)
    c.line(3, 3, 28, 28, "wood_light", BASE, width=3, lock=True)   # X bracing
    c.line(28, 3, 3, 28, "wood_light", BASE, width=3, lock=True)
    c.line(3, 2, 28, 27, "wood_light", HILITE, lock=True)
    c.line(28, 2, 3, 27, "wood_light", HILITE, lock=True)
    c.rect(0, 0, N - 1, 3, "wood_dark", BASE, lock=True)     # banding
    c.rect(0, N - 4, N - 1, N - 1, "wood_dark", BASE, lock=True)
    c.rect(0, 0, N - 1, 0, "wood", LIGHT, lock=True)
    for x, y in ((3, 1), (16, 1), (28, 1), (3, 29), (16, 29), (28, 29)):
        c.px(x, y, "iron", LIGHT, lock=True)                 # nails
    _bevel(c, "wood_dark", top=LIGHT, bottom=OUTLINE)


def _gem_block(c, ramp, seed):
    """Solid refined block: a lattice of cut gems in a metal setting."""
    _grad(c, ramp, (LIGHT, BASE, BASE, SHADOW))
    for gy in range(2):
        for gx in range(2):
            cx, cy = gx * 16 + 8, gy * 16 + 8
            c.poly([(cx, cy - 6), (cx + 6, cy), (cx, cy + 6), (cx - 6, cy)],
                   ramp, DEEP, lock=True)
            c.poly([(cx, cy - 5), (cx + 5, cy), (cx, cy + 5), (cx - 5, cy)],
                   ramp, BASE, lock=True)
            c.poly([(cx, cy - 5), (cx, cy), (cx - 5, cy)], ramp, HILITE,
                   lock=True)
            c.poly([(cx + 5, cy), (cx, cy + 5), (cx, cy)], ramp, SHADOW,
                   lock=True)
            c.px(cx - 2, cy - 2, ramp, SPEC, lock=True)
    _speckle(c, ramp, seed, 8, (HILITE, SHADOW), margin=3)
    _bevel(c, ramp)


@icon(BUILT, "Gold Block")
def blk_gold_block(c):
    _gem_block(c, "gold", 347)


@icon(BUILT, "Diamond Block")
def blk_diamond_block(c):
    _gem_block(c, "diamond", 349)


@icon(BUILT, "Emerald Block")
def blk_emerald_block(c):
    _gem_block(c, "emerald", 353)


@icon(BUILT, "Bone Block")
def blk_bone_block(c):
    _grad(c, "bone", (HILITE, LIGHT, BASE, SHADOW))
    for y0 in (2, 13, 24):                                   # stacked femurs
        c.rect(0, y0, N - 1, y0 + 5, "bone", BASE, lock=True)
        c.line(0, y0, N - 1, y0, "bone", HILITE, lock=True)
        c.line(0, y0 + 5, N - 1, y0 + 5, "bone", SHADOW, lock=True)
        for x in (3, 16, 29):                                # knuckle ends
            c.disc(x - 2, y0 + 1, 2.4, "bone", LIGHT, lock=True)
            c.disc(x - 2, y0 + 4, 2.4, "bone", BASE, lock=True)
            c.disc(x + 2, y0 + 1, 2.4, "bone", LIGHT, lock=True)
            c.disc(x + 2, y0 + 4, 2.4, "bone", BASE, lock=True)
            c.line(x, y0 - 1, x, y0 + 6, "bone", DEEP, lock=True)
        c.line(0, y0 - 1, N - 1, y0 - 1, "bone", DEEP, lock=True)
    _speckle(c, "bone", 359, 12, (SHADOW, DEEP), margin=3)
    _bevel(c, "bone", seam=DEEP, top=SPEC, bottom=SHADOW)


# ------------------------------------------------------------- more nature
@icon(NATURE, "Tall Grass")
def blk_tall_grass(c):
    _grad(c, "dirt", (SHADOW, SHADOW, DEEP, DEEP))
    r = _rng(367)
    for x in range(0, N):                                    # dense sward, each
        h = 12 + r(17)                                       # blade a bit taller
        tone = ("grass", "leaf", "leaf_light", "moss")[r(4)]
        lean = 1 if r(2) else -1
        for i in range(h):
            c.px(x + (i // 8) * lean, N - 1 - i, tone,
                 LIGHT if i > h - 4 else BASE, lock=True)
        c.px(x + (h // 8) * lean, N - h, tone, HILITE, lock=True)
    c.rect(0, N - 5, N - 1, N - 1, "moss", SHADOW, lock=True)
    c.rect(0, N - 2, N - 1, N - 1, "moss", DEEP, lock=True)
    _bevel(c, "moss", top=LIGHT, bottom=OUTLINE)


@icon(NATURE, "Flower Bed")
def blk_flower_bed(c):
    _grad(c, "grass", (LIGHT, BASE, BASE, SHADOW))
    _speckle(c, "leaf_light", 373, 14, (LIGHT, HILITE), margin=2)
    for x, y, petal in ((7, 9, "cloth_red"), (21, 7, "yellow"),
                        (13, 20, "amethyst"), (26, 21, "white"),
                        (3, 24, "pink")):
        c.line(x, y + 2, x, y + 7, "moss", BASE, lock=True)  # stem
        for dx, dy in ((0, -3), (3, -1), (2, 2), (-2, 2), (-3, -1)):
            c.disc(x + dx, y + dy, 1.8, petal, BASE, lock=True)
            c.px(x + dx - 1, y + dy - 1, petal, HILITE, lock=True)
        c.disc(x, y, 1.4, "yellow", LIGHT, lock=True)
        c.px(x, y, "yellow", SPEC, lock=True)
    _bevel(c, "grass")


@icon(NATURE, "Pine Leaves")
def blk_pine_leaves(c):
    _fill(c, "leaf_dark", OUTLINE)
    r = _rng(379)
    for _ in range(46):                                      # dense needle sprays
        x, y = r(30) + 1, r(30) + 1
        tone = ("leaf_dark", "moss", "leaf")[r(3)]
        for i in range(-3, 4):                               # V of needles
            c.px(x + i, y + abs(i) - 2, tone, BASE, lock=True)
            c.px(x + i, y + abs(i) - 1, tone,
                 LIGHT if i < 0 else SHADOW, lock=True)
    for x, y in ((8, 20), (23, 11)):                         # cones
        c.ellipse(x, y, 2, 3, "bark", BASE, lock=True)
        c.px(x - 1, y - 1, "bark", LIGHT, lock=True)
    _speckle(c, "leaf_light", 383, 8, (LIGHT, HILITE), margin=3)
    _bevel(c, "leaf_dark", top=LIGHT, bottom=OUTLINE)


@icon(NATURE, "Coral Block")
def blk_coral(c):
    _grad(c, "water", (LIGHT, BASE, SHADOW, DEEP))
    for x0, tone in ((6, "coral"), (16, "pink"), (25, "topaz")):
        c.line(x0, N - 1, x0, 14, tone, BASE, width=3, lock=True)  # trunk
        for y, side in ((20, -1), (16, 1), (24, 1)):         # branches
            c.line(x0, y, x0 + side * 5, y - 5, tone, BASE, width=2, lock=True)
            c.disc(x0 + side * 5, y - 5, 2, tone, LIGHT, lock=True)
            c.px(x0 + side * 5 - 1, y - 6, tone, HILITE, lock=True)
        c.disc(x0, 13, 2.4, tone, LIGHT, lock=True)
        c.px(x0 - 1, 12, tone, SPEC, lock=True)
    for x, y in ((11, 8), (20, 5), (29, 10)):                # bubbles
        c.ring(x, y, 1.8, 1, "aqua", SPEC, lock=True)
    _bevel(c, "water", seam=DEEP, top=HILITE, bottom=DEEP)


@icon(NATURE, "Kelp")
def blk_kelp(c):
    _grad(c, "water", (LIGHT, BASE, SHADOW, DEEP))
    r = _rng(389)
    for x0 in (6, 15, 25):                                   # swaying fronds
        x = x0
        for y in range(N - 1, -1, -1):
            c.px(x, y, "leaf_dark", BASE, lock=True)
            c.px(x - 1, y, "moss", LIGHT, lock=True)
            if y % 5 == 0:                                   # blades
                side = 1 if r(2) else -1
                c.ellipse(x + side * 3, y, 2.6, 1.4, "leaf_dark", BASE,
                          lock=True)
                c.px(x + side * 3, y - 1, "leaf", LIGHT, lock=True)
            if y % 6 == 0:
                x += 1 if r(2) else -1
            x = max(3, min(N - 4, x))
    for x, y in ((10, 7), (21, 12)):
        c.ring(x, y, 1.6, 1, "aqua", SPEC, lock=True)
    _bevel(c, "water", seam=DEEP, top=HILITE, bottom=DEEP)


@icon(NATURE, "Pumpkin Block")
def blk_pumpkin(c):
    _grad(c, "orange", (LIGHT, BASE, BASE, SHADOW))
    for x0 in (0, 8, 16, 24):                                # ribs
        c.line(x0, 0, x0, N - 1, "orange", DEEP, lock=True)
        c.line(x0 + 1, 0, x0 + 1, N - 1, "orange", HILITE, lock=True)
        c.line(x0 + 7, 0, x0 + 7, N - 1, "orange", SHADOW, lock=True)
    # no stem: a stem on every tile reads as stripes across a wall
    for y0 in (5, 16, 27):                                   # gourd banding
        c.line(0, y0, N - 1, y0, "orange", SHADOW, lock=True)
        c.line(0, y0 - 1, N - 1, y0 - 1, "orange", HILITE, lock=True)
    _speckle(c, "orange", 397, 14, (HILITE, SHADOW), margin=3)
    for x, y in ((6, 9), (20, 13), (13, 24)):                # warty skin
        c.disc(x, y, 1.8, "orange", SHADOW, lock=True)
        c.px(x - 1, y - 1, "orange", HILITE, lock=True)
    _bevel(c, "orange")


@icon(NATURE, "Sponge")
def blk_sponge(c):
    _grad(c, "sponge", (LIGHT, BASE, BASE, SHADOW))
    r = _rng(401)
    for _ in range(26):                                      # pores
        x, y = r(28) + 2, r(28) + 2
        rad = 1.2 + r(3) * 0.5
        c.disc(x, y, rad, "sponge", DEEP, lock=True)
        c.disc(x - 0.4, y - 0.4, rad - 0.8, "wood_dark", SHADOW, lock=True)
        c.px(x, y + 1, "sponge", LIGHT, lock=True)
    _speckle(c, "sponge", 409, 14, (HILITE, LIGHT), margin=3)
    _bevel(c, "sponge")


# ------------------------------------------------------------- more liquid
@icon(LIQUID, "Acid")
def blk_acid(c):
    _grad(c, "poison", (HILITE, BASE, BASE, SHADOW))
    r = _rng(419)
    for _ in range(12):                                      # fizzing cells
        x, y = r(28) + 2, r(26) + 4
        rad = 2 + r(3)
        c.disc(x, y, rad, "poison", DEEP, lock=True)
        c.disc(x, y, rad - 1, "leaf_light", LIGHT, lock=True)
        c.px(x - 1, y - 1, "white", SPEC, lock=True)
    c.rect(0, 0, N - 1, 2, "leaf_light", HILITE, lock=True)  # caustic surface
    c.rect(0, 0, N - 1, 0, "white", SPEC, lock=True)
    for x, y in ((8, 22), (19, 26), (27, 20)):
        c.ring(x, y, 2, 1, "leaf_light", SPEC, lock=True)
    _bevel(c, "poison", seam=DEEP, top=SPEC, bottom=DEEP)


@icon(LIQUID, "Honey")
def blk_honey(c):
    _grad(c, "honey", (HILITE, LIGHT, BASE, BASE, SHADOW))
    for x0, drop in ((6, 12), (16, 8), (26, 14)):            # drips off the top
        c.rect(x0 - 2, 0, x0 + 2, drop, "honey", LIGHT, lock=True)
        c.disc(x0, drop, 3.2, "honey", LIGHT, lock=True)
        c.disc(x0 - 1, drop - 1, 1.6, "honey", HILITE, lock=True)
        c.line(x0 - 2, 0, x0 - 2, drop, "honey", HILITE, lock=True)
        c.line(x0 + 2, 0, x0 + 2, drop, "honey", SHADOW, lock=True)
    for x, y, rad in ((10, 22, 2.4), (22, 26, 2), (16, 19, 1.6)):
        c.disc(x, y, rad, "honey", DEEP, lock=True)          # trapped bubbles
        c.disc(x, y, rad - 0.9, "honey", HILITE, lock=True)
        c.px(x - 1, y - 1, "white", SPEC, lock=True)
    c.poly([(3, 29), (8, 17), (11, 17), (6, 29)], "white", SPEC, lock=True)
    _bevel(c, "honey", top=SPEC, bottom=DEEP)


@icon(LIQUID, "Quicksand")
def blk_quicksand(c):
    _grad(c, "sandstone", (LIGHT, BASE, BASE, SHADOW))
    for rad, lv in ((12, SHADOW), (9, BASE), (6, SHADOW), (3.5, DEEP)):
        c.ring(16, 16, rad, 1.6, "sandstone", lv, lock=True)  # sinking swirl
        c.ring(16, 16, rad - 1.6, 1, "sandstone", LIGHT, lock=True)
    c.disc(16, 16, 2.4, "wood_dark", DEEP, lock=True)
    _speckle(c, "sand", 421, 20, (HILITE, SHADOW), margin=2)
    for x, y in ((7, 8), (25, 23)):
        c.px(x, y, "sand", SPEC, lock=True)
    _bevel(c, "sandstone", bottom=DEEP)


@icon(LIQUID, "Magma Rock")
def blk_magma_rock(c):
    _grad(c, "basalt", (BASE, BASE, SHADOW, DEEP))
    _speckle(c, "basalt", 431, 20, (LIGHT, DEEP), margin=2)
    for pts in (((0, 8), (9, 12), (7, 21), (14, 27)),        # glowing fissures
                ((31, 6), (22, 11), (25, 19), (19, 28)),
                ((9, 12), (22, 11))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "lava", BASE, width=2, lock=True)
            c.line(*pts[i], *pts[i + 1], "flame", LIGHT, lock=True)
    for x, y in ((9, 12), (22, 11), (7, 21), (25, 19)):
        c.px(x, y, "flame_hot", SPEC, lock=True)
    _bevel(c, "basalt", seam=OUTLINE, top=LIGHT, bottom=OUTLINE)


# ------------------------------------------------------------ more special
@icon(SPECIAL, "Void Block")
def blk_void(c):
    _grad(c, "void", (SHADOW, BASE, DEEP, OUTLINE))
    r = _rng(433)
    for _ in range(26):                                      # distant stars
        x, y = r(30) + 1, r(30) + 1
        lv = (BASE, LIGHT, HILITE)[r(3)]
        c.px(x, y, "white", lv, lock=True)
    for x, y, rad in ((10, 12, 4), (23, 21, 3)):             # nebular haze
        c.disc(x, y, rad, "magic_deep", SHADOW, lock=True)
        c.disc(x, y, rad - 1.5, "magic", BASE, lock=True)
        c.px(x, y, "white", SPEC, lock=True)
    c.px(6, 25, "white", SPEC, lock=True)
    c.px(27, 7, "white", SPEC, lock=True)
    # faint violet rim: the only thing that keeps voids apart when tiled
    c.frame(1, 1, N - 2, N - 2, "magic_deep", SHADOW, lock=True)
    c.frame(2, 2, N - 3, N - 3, "magic_deep", DEEP, lock=True)
    c.frame(0, 0, N - 1, N - 1, "void", OUTLINE, lock=True)


@icon(SPECIAL, "Rainbow Block")
def blk_rainbow(c):
    bands = ("cloth_red", "orange", "yellow", "leaf", "sapphire", "amethyst")
    for i, tone in enumerate(bands):                         # diagonal spectrum
        for t in range(11):
            off = i * 11 + t - 22
            c.line(off, 0, off + N, N - 1, tone,
                   (HILITE if t < 3 else BASE if t < 8 else SHADOW), lock=True)
    c.poly([(2, 27), (11, 4), (15, 4), (6, 27)], "white", SPEC, lock=True)
    _speckle(c, "white", 439, 8, (HILITE, SPEC), margin=4)
    _bevel(c, "white", seam=SHADOW, top=SPEC, bottom=SHADOW)


@icon(SPECIAL, "Circuit Block")
def blk_circuit(c):
    _grad(c, "leaf_dark", (BASE, SHADOW, SHADOW, DEEP))
    for pts in (((0, 7), (11, 7), (11, 18), (24, 18), (24, 31)),
                ((31, 11), (20, 11), (20, 4)),
                ((0, 24), (7, 24), (7, 14)),
                ((14, 31), (14, 24), (28, 24))):
        for i in range(len(pts) - 1):                        # copper traces
            c.line(*pts[i], *pts[i + 1], "gold", BASE, width=2, lock=True)
            c.line(*pts[i], *pts[i + 1], "gold", HILITE, lock=True)
    for x, y in ((11, 7), (11, 18), (24, 18), (20, 11), (7, 14), (14, 24)):
        c.disc(x, y, 2.2, "gold", SHADOW, lock=True)         # solder pads
        c.disc(x, y, 1.2, "gold", HILITE, lock=True)
    for x, y in ((5, 5), (26, 6), (5, 28), (28, 28)):        # components
        c.rect(x - 2, y - 1, x + 2, y + 1, "ink", BASE, lock=True)
        c.px(x - 2, y - 1, "ink", LIGHT, lock=True)
    c.disc(16, 16, 2.4, "aqua", HILITE, lock=True)           # status LED
    c.px(16, 16, "white", SPEC, lock=True)
    _bevel(c, "leaf_dark", top=LIGHT, bottom=OUTLINE)


@icon(SPECIAL, "Web Block")
def blk_web(c):
    _grad(c, "night", (SHADOW, DEEP, DEEP, OUTLINE))
    import math
    for i in range(8):                                       # radial anchors
        a = i * math.pi / 4
        c.line(16, 16, 16 + math.cos(a) * 22, 16 + math.sin(a) * 22,
               "white", LIGHT, lock=True)
    for rad in (5, 9, 13):                                   # spiral chords
        pts = [(16 + math.cos(i * math.pi / 4) * rad,
                16 + math.sin(i * math.pi / 4) * rad) for i in range(8)]
        for i in range(8):
            a, b = pts[i], pts[(i + 1) % 8]
            c.line(a[0], a[1], b[0], b[1], "white", BASE, lock=True)
    c.disc(16, 16, 1.6, "white", SPEC, lock=True)
    for x, y in ((6, 7), (25, 9), (8, 25)):                  # dew
        c.px(x, y, "white", SPEC, lock=True)
    _bevel(c, "night", seam=OUTLINE, top=SHADOW, bottom=OUTLINE)


@icon(SPECIAL, "Chocolate Block")
def blk_chocolate(c):
    _grad(c, "choco", (LIGHT, BASE, BASE, SHADOW))
    for gy in range(2):
        for gx in range(2):                                  # moulded segments
            x0, y0 = gx * 16 + 1, gy * 16 + 1
            c.rect(x0, y0, x0 + 13, y0 + 13, "choco", BASE, lock=True)
            c.line(x0, y0, x0 + 13, y0, "choco", HILITE, lock=True)
            c.line(x0, y0, x0, y0 + 13, "choco", LIGHT, lock=True)
            c.line(x0 + 13, y0, x0 + 13, y0 + 13, "choco", DEEP, lock=True)
            c.line(x0, y0 + 13, x0 + 13, y0 + 13, "choco", DEEP, lock=True)
            c.px(x0 + 2, y0 + 2, "choco", SPEC, lock=True)
    _speckle(c, "choco", 443, 8, (HILITE, SHADOW), margin=4)
    _bevel(c, "choco", top=LIGHT, bottom=OUTLINE)


# --------------------------------------------------------- more background
@icon(BG, "Stone Background")
def blk_bg_stone(c):
    _bricks(c, "stone", "stone_dark", rows=4, seed=449)
    for y in range(N):                                       # push it back
        for x in range(N):
            cell = c.g[y][x]
            if cell:
                ramp, lv, _ = cell
                c.px(x, y, ramp, max(OUTLINE, lv - 2), lock=True)
    _background(c, "stone_dark")


@icon(BG, "Dungeon Background")
def blk_bg_dungeon(c):
    _bricks(c, "stone_dark", "coal", rows=4, seed=457)
    for y in range(N):
        for x in range(N):
            cell = c.g[y][x]
            if cell:
                ramp, lv, _ = cell
                c.px(x, y, ramp, max(OUTLINE, lv - 2), lock=True)
    r = _rng(461)
    for _ in range(10):                                      # creeping moss
        x, y = r(28) + 2, r(28) + 2
        c.disc(x, y, 1.6 + r(2) * 0.5, "moss", DEEP, lock=True)
        c.px(x, y - 1, "moss", SHADOW, lock=True)
    _background(c, "stone_dark")


@icon(BG, "Night Sky Background")
def blk_bg_night(c):
    _grad(c, "night", (SHADOW, BASE, BASE, SHADOW, DEEP))
    r = _rng(463)
    for _ in range(30):                                      # starfield
        x, y = r(30) + 1, r(30) + 1
        c.px(x, y, "white", (BASE, LIGHT, HILITE)[r(3)], lock=True)
    for x, y in ((7, 6), (24, 19), (14, 25)):                # brighter stars
        c.px(x, y, "white", SPEC, lock=True)
        c.px(x - 1, y, "white", BASE, lock=True)
        c.px(x + 1, y, "white", BASE, lock=True)
        c.px(x, y - 1, "white", BASE, lock=True)
        c.px(x, y + 1, "white", BASE, lock=True)
    c.disc(23, 8, 5, "cream", LIGHT, lock=True)              # moon
    c.disc(21, 6, 4, "cream", HILITE, lock=True)
    c.disc(19, 5, 2.2, "cream", BASE, lock=True)
    _background(c, "night")


@icon(BG, "Sunset Background")
def blk_bg_sunset(c):
    for i, (tone, lv) in enumerate(((("magic"), SHADOW), ("cloth_purple", BASE),
                                    ("cloth_red", BASE), ("orange", BASE),
                                    ("topaz", LIGHT), ("yellow", HILITE))):
        c.rect(0, i * 6, N - 1, min(N - 1, i * 6 + 5), tone, lv, lock=True)
    c.disc(20, 26, 7, "yellow", SPEC, lock=True)             # low sun
    c.disc(20, 26, 5, "white", SPEC, lock=True)
    for x, y, rx in ((7, 9, 6), (22, 5, 5), (12, 16, 5)):    # banded clouds
        c.ellipse(x, y, rx, 1.6, "cloth_purple", SHADOW, lock=True)
        c.ellipse(x - 1, y - 1, rx - 2, 1, "pink", LIGHT, lock=True)
    _background(c, "cloth_purple")
