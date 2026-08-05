"""Furniture -- house decoration items."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

FU = "furniture"


@icon(FU, "Wooden Chair")
def wooden_chair(c):
    c.rect(8, 3, 12, 22, "wood")                 # back posts
    c.rect(20, 3, 24, 22, "wood")
    for y in (6, 10, 14):                        # ladder slats
        c.rect(12, y, 20, y + 2, "wood_light")
    c.rect(6, 17, 26, 21, "wood_light")          # seat
    c.rect(6, 17, 26, 18, "wood_light", LIGHT)
    c.rect(8, 21, 11, 29, "wood_dark")           # legs
    c.rect(21, 21, 24, 29, "wood_dark")
    c.px(9, 5, "wood", HILITE, lock=True)


@icon(FU, "Table")
def table(c):
    c.rect(2, 9, 29, 14, "wood_light")           # top
    c.rect(2, 9, 29, 10, "wood_light", LIGHT)
    c.rect(2, 14, 29, 15, "wood_dark", SHADOW)
    c.rect(5, 15, 9, 28, "wood")                 # legs
    c.rect(22, 15, 26, 28, "wood")
    c.rect(9, 18, 22, 20, "wood_dark")           # stretcher
    c.px(4, 11, "wood_light", HILITE, lock=True)
    c.px(6, 27, "wood", SHADOW, lock=True)


@icon(FU, "Chest")
def chest(c):
    c.rect(3, 13, 28, 27, "wood")                # body
    c.poly([(3, 13), (5, 7), (26, 7), (28, 13)], "wood_light")   # domed lid
    c.rect(3, 12, 28, 14, "wood_dark", SHADOW)
    for x in (7, 24):                            # iron bands
        c.rect(x, 7, x + 2, 27, "bronze")
    c.rect(14, 13, 18, 20, "brass")              # lock plate
    c.px(16, 17, "ink", OUTLINE, lock=True)
    c.px(6, 9, "wood_light", HILITE, lock=True)
    c.rect(3, 26, 28, 27, "wood_dark", SHADOW)


@icon(FU, "Lamp")
def lamp(c):
    c.poly([(9, 4), (23, 4), (26, 15), (6, 15)], "cream")        # shade
    c.poly([(9, 4), (14, 4), (12, 15), (6, 15)], "cream", LIGHT)
    c.rect(6, 15, 26, 16, "linen", SHADOW)
    c.rect(15, 16, 18, 25, "bronze")             # stem
    c.ellipse(16, 27, 8, 3, "bronze")            # base
    c.px(11, 6, "cream", HILITE, lock=True)
    for x, y in ((4, 10), (28, 12), (5, 18), (27, 19)):          # glow motes
        c.px(x, y, "yellow", LIGHT, lock=True)


@icon(FU, "Fireplace")
def fireplace(c):
    c.rect(2, 5, 29, 29, "brick")                # surround
    for y in range(6, 29, 4):                    # coursework
        c.line(3, y, 28, y, "brick", OUTLINE, lock=True)
    c.rect(2, 3, 29, 6, "stone")                 # mantel
    c.poly([(8, 29), (8, 16), (12, 11), (20, 11), (24, 16), (24, 29)], "ink")
    c.rect(9, 24, 23, 28, "wood_dark")           # logs
    c.poly([(16, 13), (20, 20), (18, 26), (13, 26), (12, 19)], "flame")
    c.poly([(16, 17), (18, 21), (16, 25), (14, 21)], "flame_hot")
    c.px(16, 22, "yellow", HILITE, lock=True)


@icon(FU, "Couch")
def couch(c):
    c.rect(3, 10, 29, 20, "cloth_blue")          # backrest
    c.rect(3, 10, 29, 11, "cloth_blue", LIGHT)
    c.rect(1, 14, 7, 25, "cloth_blue")           # arms
    c.rect(25, 14, 31, 25, "cloth_blue")
    c.rect(5, 19, 27, 25, "cloth_blue", LIGHT)   # seat cushions
    c.line(16, 19, 16, 25, "cloth_blue", OUTLINE, lock=True)
    c.line(5, 19, 27, 19, "cloth_blue", SHADOW, lock=True)
    c.rect(4, 25, 28, 27, "wood_dark")           # plinth
    c.rect(5, 27, 8, 29, "wood_dark")
    c.rect(24, 27, 27, 29, "wood_dark")
    c.px(3, 12, "cloth_blue", HILITE, lock=True)


@icon(FU, "Bookshelf")
def bookshelf(c):
    c.rect(3, 2, 28, 29, "wood_dark")            # carcass
    c.rect(5, 4, 26, 27, "wood", SHADOW)
    for y in (11, 19):                           # shelves
        c.rect(5, y, 26, y + 1, "wood_light")
    spines = ("cloth_red", "cloth_blue", "leaf", "cloth_purple",
              "brass", "cloth_green", "clay", "berry")
    i = 0
    for top, bot in ((4, 10), (12, 18), (20, 26)):
        x = 6
        while x < 25:
            w = 2 if i % 3 else 3
            h = 0 if i % 4 else 1
            c.rect(x, top + h, min(24, x + w - 1), bot, spines[i % len(spines)])
            c.px(x, top + h, spines[i % len(spines)], LIGHT, lock=True)
            x += w + 1
            i += 1
    c.px(4, 3, "wood_dark", LIGHT, lock=True)


@icon(FU, "Bed")
def bed(c):
    c.rect(2, 6, 7, 24, "wood_dark")             # headboard
    c.rect(25, 12, 30, 24, "wood_dark")          # footboard
    c.rect(6, 13, 26, 24, "cloth_red")           # mattress + quilt
    c.rect(6, 13, 26, 15, "cloth_red", LIGHT)
    c.rect(6, 18, 26, 19, "cloth_red", SHADOW)
    c.rect(7, 9, 16, 15, "white")                # pillow
    c.rect(7, 9, 16, 10, "white", HILITE)
    c.rect(4, 24, 28, 26, "wood")                # frame rail
    c.rect(5, 26, 8, 29, "wood_dark")            # feet
    c.rect(24, 26, 27, 29, "wood_dark")
    c.px(3, 8, "wood_dark", LIGHT, lock=True)
