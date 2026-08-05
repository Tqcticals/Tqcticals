"""Farming crops -- the harvest side of the sandbox loop."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

F = "farming"


@icon(F, "Wheat")
def wheat(c):
    # three stalks, tallest in the middle, tied at the base
    for sx, top, bend in ((16, 2, 0), (8, 7, -1), (24, 7, 1)):
        c.line(sx, top + 4, 16 - bend, 28, "leaf_dark", BASE, width=1)
        for i in range(5):                      # paired grain kernels
            y = top + i * 3
            c.rect(sx - 3, y, sx - 1, y + 1, "wheat", BASE)
            c.rect(sx + 1, y, sx + 3, y + 1, "wheat", BASE)
            c.px(sx - 2, y, "wheat", LIGHT, lock=True)
            c.px(sx + 2, y, "wheat", LIGHT, lock=True)
            c.px(sx, y + 1, "wheat", SHADOW, lock=True)
        c.rect(sx - 1, top - 2, sx + 1, top + 1, "wheat", BASE)
        c.px(sx, top - 2, "wheat", HILITE, lock=True)
    c.rect(13, 24, 19, 26, "leather")           # binding twine
    c.line(13, 24, 19, 24, "leather", LIGHT, lock=True)


@icon(F, "Carrot")
def carrot(c):
    c.poly([(11, 10), (20, 10), (16, 29)], "orange")
    c.poly([(11, 10), (14, 10), (15, 25)], "orange", LIGHT)
    for y in (14, 18, 22):                      # root grooves
        c.line(12, y, 19, y, "orange", SHADOW, lock=True)
        c.erase(20, y)
    c.poly([(15, 9), (10, 2), (7, 8)], "leaf")  # tops
    c.poly([(16, 9), (16, 1), (12, 4)], "leaf_light")
    c.poly([(17, 9), (23, 3), (24, 9)], "leaf_dark")


@icon(F, "Potato")
def potato(c):
    # tan skin keeps it clearly apart from the brown Dirt clod
    c.ellipse(16, 17, 11, 8, "wood_light")
    c.ellipse(12, 13, 5, 4, "wood_light")       # lumpy, not a clean oval
    c.ellipse(22, 20, 5, 4, "wood_light")
    for x, y in ((10, 15), (15, 12), (20, 14), (13, 21), (22, 18), (18, 22)):
        c.px(x, y, "wood_dark", SHADOW, lock=True)          # eyes
        c.px(x + 1, y, "wood_dark", SHADOW, lock=True)
        c.px(x, y - 1, "wood_light", HILITE, lock=True)
    c.poly([(19, 11), (23, 7), (24, 12)], "leaf")           # sprout
    c.px(22, 9, "leaf_light", LIGHT, lock=True)


@icon(F, "Tomato")
def tomato(c):
    c.sphere(16, 19, 10, "red")
    c.rect(15, 5, 17, 10, "leaf_dark")          # stem
    star = [
        "  X   X  ",
        "X XXXXX X",
        "XXXXXXXXX",
        " XX XXX  ",
    ]
    c.stamp(star, {"X": ("leaf", BASE)}, 12, 8)
    c.stamp([" X   X ", "XXXX X"], {"X": ("leaf", LIGHT)}, 13, 8)


@icon(F, "Pumpkin")
def pumpkin(c):
    c.ellipse(16, 19, 13, 9, "orange")
    c.ellipse(16, 19, 4.5, 9, "orange", LIGHT, lock=True)  # centre rib catches light
    c.ellipse(8, 19, 4, 7.5, "orange", BASE, lock=True)
    c.ellipse(24, 19, 4, 7.5, "orange", BASE, lock=True)
    c.ellipse(4, 19, 2, 5.5, "orange", SHADOW, lock=True)
    c.ellipse(28, 19, 2, 5.5, "orange", SHADOW, lock=True)
    c.ellipse(12, 19, 0.6, 8, "orange", SHADOW, lock=True)  # rib seams
    c.ellipse(20, 19, 0.6, 8, "orange", SHADOW, lock=True)
    c.rect(15, 6, 18, 11, "leaf_dark")                    # stem
    c.line(18, 6, 22, 4, "leaf", BASE)                    # curly vine
    c.px(23, 5, "leaf", BASE)
    c.px(12, 13, "orange", HILITE, lock=True)


@icon(F, "Corn")
def corn(c):
    c.ellipse(16, 16, 6, 12, "yellow")          # cob
    for y in range(6, 27, 2):                   # kernel rows
        for x in range(11, 22, 2):
            off = 1 if (y // 2) % 2 else 0
            c.px(x + off, y, "yellow", SHADOW, lock=True)
    c.poly([(10, 8), (4, 16), (8, 27), (12, 20)], "leaf")   # husk
    c.poly([(22, 8), (28, 16), (24, 27), (20, 20)], "leaf_dark")
    c.line(6, 16, 9, 24, "leaf", LIGHT, lock=True)
    c.stamp(["X", "X", "X"], {"X": ("wheat", LIGHT)}, 16, 2)  # silk
    c.px(15, 3, "wheat", BASE)
    c.px(17, 2, "wheat", BASE)


@icon(F, "Cotton")
def cotton(c):
    c.line(16, 29, 16, 14, "leaf_dark", BASE, width=2)
    c.line(16, 20, 10, 16, "leaf_dark", BASE)
    c.line(16, 22, 22, 18, "leaf_dark", BASE)
    for cx, cy, r in ((16, 9, 6), (8, 14, 4.6), (24, 16, 4.6)):
        c.disc(cx, cy, r, "linen", BASE)
        c.disc(cx - 1, cy - 1, r * 0.55, "white", HILITE, lock=True)
        c.px(cx + int(r) - 1, cy + int(r) - 2, "linen", SHADOW, lock=True)
    # husk leaves peeking from under each boll
    c.poly([(11, 12), (16, 15), (21, 12), (16, 17)], "leaf_dark", SHADOW)


@icon(F, "Watermelon")
def watermelon(c):
    # whole melon on the left, cut wedge leaning against it
    c.ellipse(12, 18, 10, 9.5, "leaf_dark")
    for dx in (-6, -2, 2, 6):                   # rind stripes
        c.ellipse(12 + dx, 18, 1.2, 9.5, "leaf", BASE, lock=True)
    c.px(7, 12, "leaf", HILITE, lock=True)
    wedge = [(22, 6), (30, 21), (19, 26)]
    c.poly(wedge, "leaf_dark")
    for i in range(3):                          # own contour: reads as separate
        a, b = wedge[i], wedge[(i + 1) % 3]
        c.line(a[0], a[1], b[0], b[1], "leaf_dark", OUTLINE, lock=True)
    c.poly([(22, 9), (28, 20), (21, 23)], "cream", BASE, lock=True)
    c.poly([(22, 11), (27, 20), (22, 22)], "melon", BASE, lock=True)
    c.poly([(22, 11), (25, 16), (22, 17)], "melon", LIGHT, lock=True)
    for x, y in ((24, 15), (25, 19), (23, 20)):
        c.px(x, y, "ink", BASE, lock=True)


@icon(F, "Blueberry")
def blueberry(c):
    for cx, cy, r in ((12, 20, 6), (21, 22, 5), (18, 13, 5.4)):
        c.sphere(cx, cy, r, "berry")
        c.stamp([" X ", "X X", " X "], {"X": ("night", SHADOW)},
                cx - 1, cy - r + 1)             # calyx crown
    c.line(18, 8, 20, 4, "leaf_dark", BASE)
    c.poly([(20, 4), (26, 3), (24, 8)], "leaf")
    c.px(25, 5, "leaf", LIGHT, lock=True)


@icon(F, "Apple")
def apple(c):
    # orchard apple: still on the twig, with a leaf
    c.sphere(14, 19, 9.2, "red")
    c.sphere(21, 20, 6.4, "red", lx=-0.2, ly=-0.6)  # second lobe, lit to match
    c.line(18, 12, 18, 18, "red", SHADOW, lock=True)  # seam between the lobes
    c.line(16, 11, 18, 5, "wood_dark", BASE, width=2)
    c.poly([(18, 6), (26, 4), (24, 10), (19, 9)], "leaf")
    c.poly([(19, 7), (24, 5), (23, 7)], "leaf_light")
    c.line(20, 8, 25, 6, "leaf_dark", OUTLINE, lock=True)
