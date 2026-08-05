"""Nature props -- the decorative greenery of the world."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

N = "nature"


@icon(N, "Bush")
def bush(c):
    c.ellipse(16, 21, 13, 8, "leaf_dark")
    c.disc(10, 17, 6, "leaf")
    c.disc(21, 16, 7, "leaf")
    c.disc(15, 13, 5.5, "leaf_light")
    for x, y in ((9, 14), (20, 12), (14, 10)):
        c.px(x, y, "leaf_light", HILITE, lock=True)
    for x, y in ((8, 22), (17, 24), (24, 20), (13, 19)):   # berries
        c.disc(x, y, 1.6, "ruby", BASE, lock=True)
        c.px(x - 1, y - 1, "ruby", LIGHT, lock=True)


@icon(N, "Flower")
def flower(c):
    c.line(16, 29, 16, 15, "leaf_dark", BASE, width=2)
    c.poly([(15, 24), (8, 20), (9, 26)], "leaf")           # leaf
    c.poly([(17, 20), (24, 17), (23, 23)], "leaf_light")
    for dx, dy in ((0, -6), (5, -2), (3, 4), (-3, 4), (-5, -2)):   # five petals
        c.disc(16 + dx, 13 + dy, 3.4, "pink")
        c.px(16 + dx - 1, 13 + dy - 1, "pink", HILITE, lock=True)
    c.disc(16, 13, 2.8, "yellow", BASE, lock=True)
    c.px(15, 12, "yellow", HILITE, lock=True)


@icon(N, "Rose")
def rose(c):
    c.line(16, 30, 16, 16, "leaf_dark", BASE, width=2)
    c.px(13, 24, "leaf_dark", BASE)                        # thorns
    c.px(19, 20, "leaf_dark", BASE)
    c.poly([(15, 27), (7, 23), (8, 29)], "leaf")
    c.poly([(17, 23), (25, 20), (24, 26)], "leaf")
    # overlapping petals wrapping a spiral centre
    c.disc(16, 12, 7.2, "red_dark")
    c.disc(13, 10, 4.6, "red")                             # outer petals
    c.disc(20, 11, 4.2, "red")
    c.disc(16, 16, 4.2, "red")
    c.line(11, 13, 16, 15, "red", OUTLINE, lock=True)      # petal seams
    c.line(21, 14, 17, 16, "red", OUTLINE, lock=True)
    c.line(16, 7, 16, 9, "red", OUTLINE, lock=True)
    c.disc(16, 12, 3.2, "red_dark", BASE, lock=True)       # inner cup
    c.disc(16, 12, 1.8, "red", LIGHT, lock=True)
    c.px(15, 11, "red", HILITE, lock=True)
    c.px(11, 8, "red", HILITE, lock=True)


@icon(N, "Tree Sapling")
def tree_sapling(c):
    c.ellipse(16, 27, 10, 4, "dirt")                       # soil mound
    c.px(9, 26, "dirt", LIGHT, lock=True)
    c.line(16, 26, 16, 12, "bark", BASE, width=2)
    c.poly([(15, 18), (6, 13), (7, 20)], "leaf")           # low leaves
    c.poly([(17, 16), (26, 11), (25, 18)], "leaf_dark")
    c.disc(16, 9, 5.5, "leaf_light")                       # sprout crown
    c.disc(11, 12, 3.4, "leaf")
    c.disc(21, 12, 3.4, "leaf")
    c.px(14, 6, "leaf_light", HILITE, lock=True)


@icon(N, "Palm Tree")
def palm_tree(c):
    c.ellipse(16, 29, 9, 3, "sand")
    # curved trunk
    for i, (x, y) in enumerate(((14, 28), (14, 25), (15, 22), (16, 19),
                                (17, 16), (17, 13), (17, 11))):
        c.rect(x, y, x + 2, y + 2, "bark")
        if i % 2 == 0:
            c.px(x, y + 1, "bark", LIGHT, lock=True)
    for pts in (((17, 10), (7, 6), (4, 12)),
                ((18, 10), (27, 5), (29, 12)),
                ((17, 9), (11, 2), (19, 3)),
                ((18, 11), (26, 14), (20, 15))):
        c.poly(list(pts), "leaf")
        c.line(*pts[0], *pts[1], "leaf_dark", SHADOW, lock=True)
    c.disc(15, 12, 1.8, "wood_dark", BASE, lock=True)      # coconuts
    c.disc(19, 13, 1.8, "wood_dark", BASE, lock=True)


@icon(N, "Mushroom")
def mushroom(c):
    c.rect(12, 18, 19, 27, "cream")                        # stem
    c.ellipse(16, 27, 6, 2.5, "cream", SHADOW, lock=True)
    c.ellipse(16, 15, 13, 9, "red")
    c.clear_rect(0, 18, 31, 31)
    c.rect(12, 18, 19, 27, "cream")
    c.ellipse(16, 27, 6, 2.5, "cream", SHADOW, lock=True)
    c.rect(4, 16, 28, 18, "red_dark")                      # cap underside rim
    for cx, cy, r in ((10, 12, 2.6), (18, 9, 2.2), (22, 14, 2.4), (14, 15, 1.8)):
        c.disc(cx, cy, r, "white", BASE, lock=True)        # spots
        c.px(cx - 1, cy - 1, "white", HILITE, lock=True)
    c.px(7, 13, "red", LIGHT, lock=True)


@icon(N, "Cactus")
def cactus(c):
    c.rect(13, 6, 19, 29, "cactus")
    c.rect(4, 14, 12, 18, "cactus")                        # left arm
    c.rect(4, 9, 8, 18, "cactus")
    c.rect(20, 18, 27, 22, "cactus")                       # right arm
    c.rect(24, 12, 27, 22, "cactus")
    for x, y in ((5, 8), (14, 5), (21, 11)):
        c.px(x, y, "cactus", HILITE, lock=True)
    for y in range(8, 29, 4):                              # spines
        c.px(12, y, "wheat", LIGHT)
        c.px(20, y, "wheat", LIGHT)
    c.disc(16, 4, 2.4, "pink", BASE)                       # bloom
    c.px(15, 3, "pink", HILITE, lock=True)


@icon(N, "Bamboo")
def bamboo(c):
    for x, top in ((9, 8), (16, 3), (23, 11)):
        c.rect(x - 2, top, x + 2, 30, "bamboo")
        for y in range(top + 4, 30, 6):                    # node rings
            c.line(x - 2, y, x + 2, y, "bamboo", OUTLINE, lock=True)
            c.line(x - 2, y + 1, x + 2, y + 1, "moss", SHADOW, lock=True)
        c.line(x - 2, top, x - 2, 30, "bamboo", LIGHT, lock=True)
    c.poly([(14, 6), (5, 2), (7, 8)], "leaf")
    c.poly([(18, 8), (28, 4), (26, 11)], "leaf_dark")
    c.poly([(12, 16), (4, 14), (8, 19)], "leaf")
