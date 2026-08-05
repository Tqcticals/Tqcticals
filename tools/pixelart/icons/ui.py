"""UI icons.

These follow a tighter rule set than the item art: bolder masses, fewer
materials, and the shared UI blue/steel accent, so a toolbar of them reads as
chrome rather than as loot.
"""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

U = "ui"


@icon(U, "Inventory")
def ui_inventory(c):
    c.rect(3, 4, 28, 27, "ui_dark")              # bag frame
    c.rect(5, 6, 26, 25, "ui_light", SHADOW)
    for gx in (6, 17):                           # four slots
        for gy in (7, 17):
            c.rect(gx, gy, gx + 8, gy + 7, "ui_blue")
            c.rect(gx, gy, gx + 8, gy + 1, "ui_blue", LIGHT)
    c.line(16, 6, 16, 25, "ui_dark", OUTLINE, lock=True)
    c.line(5, 16, 26, 16, "ui_dark", OUTLINE, lock=True)
    c.px(4, 5, "ui_dark", LIGHT, lock=True)


@icon(U, "Backpack")
def ui_backpack(c):
    c.poly([(7, 12), (16, 5), (25, 12), (25, 27), (7, 27)], "ui_blue")
    c.rect(7, 16, 25, 19, "ui_dark")             # cinch strap
    c.rect(11, 19, 21, 27, "ui_blue", LIGHT)     # front pocket
    c.rect(14, 21, 18, 24, "ui_dark")            # buckle
    c.rect(9, 6, 12, 13, "ui_dark")              # shoulder loop
    c.rect(20, 6, 23, 13, "ui_dark")
    c.px(9, 12, "ui_blue", HILITE, lock=True)


@icon(U, "Crafting")
def ui_crafting(c):
    c.poly([(4, 14), (28, 14), (24, 20), (8, 20)], "steel")   # anvil face
    c.rect(13, 20, 19, 25, "steel", SHADOW)                   # waist
    c.rect(8, 25, 24, 28, "steel")                            # base
    c.poly([(2, 14), (8, 11), (8, 17)], "steel")              # horn
    c.rect(4, 14, 28, 15, "silver", LIGHT)
    c.line(18, 10, 26, 3, "wood", BASE, width=2)              # hammer
    c.rect(12, 3, 20, 9, "iron")
    c.rect(12, 3, 20, 4, "iron", LIGHT)
    for x, y in ((6, 9), (10, 6), (27, 12)):                  # sparks
        c.px(x, y, "yellow", HILITE, lock=True)


@icon(U, "Settings")
def ui_settings(c):
    c.disc(16, 16, 11.5, "steel")
    for i in range(8):                           # eight teeth
        import math
        a = i * math.pi / 4
        x = 16 + math.cos(a) * 12.5
        y = 16 + math.sin(a) * 12.5
        c.rect(x - 2, y - 2, x + 2, y + 2, "steel")
    c.disc(16, 16, 9, "iron", LIGHT)
    c.disc(16, 16, 4.6, "__hole__")
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__hole__":
                c.g[y][x] = None
    c.px(9, 10, "silver", HILITE, lock=True)
    c.px(10, 9, "silver", HILITE, lock=True)


@icon(U, "Friends")
def ui_friends(c):
    # back figure
    c.disc(21, 12, 5, "ui_blue")
    c.poly([(12, 28), (13, 20), (21, 17), (29, 20), (30, 28)], "ui_blue")
    # front figure, overlapping and lighter
    c.disc(11, 14, 5.6, "ui_light")
    c.poly([(2, 29), (3, 22), (11, 19), (19, 22), (20, 29)], "ui_light")
    c.line(17, 17, 13, 20, "ui_blue", OUTLINE, lock=True)     # separation seam
    c.px(8, 11, "ui_light", HILITE, lock=True)


@icon(U, "Mail")
def ui_mail(c):
    c.rect(3, 8, 28, 25, "ui_light")
    c.rect(3, 8, 28, 9, "white", HILITE)
    c.poly([(3, 8), (16, 20), (28, 8), (28, 10), (16, 22), (3, 10)], "ui_blue")
    c.line(3, 24, 12, 16, "ui_light", SHADOW, lock=True)
    c.line(28, 24, 20, 16, "ui_light", SHADOW, lock=True)
    c.disc(25, 8, 4, "cloth_red", BASE, lock=True)            # unread pip
    c.px(24, 7, "cloth_red", HILITE, lock=True)


@icon(U, "Quest")
def ui_quest(c):
    c.poly([(6, 2), (26, 2), (26, 30), (16, 24), (6, 30)], "gold")   # banner
    c.poly([(6, 2), (16, 2), (16, 27), (6, 30)], "gold", LIGHT)
    c.rect(4, 2, 28, 5, "gold_deep")             # rail
    bang = ["XXXXX", "XXXXX", "XXXXX", "XXXXX", "XXXXX", "XXXXX",
            "     ", "     ", "XXXXX", "XXXXX"]
    c.stamp(bang, {"X": ("ink", BASE)}, 14, 8)
    c.px(7, 4, "gold", HILITE, lock=True)


@icon(U, "Shop")
def ui_shop(c):
    c.rect(4, 13, 28, 28, "ui_light")            # storefront
    c.rect(4, 13, 28, 14, "ui_light", SHADOW)
    c.rect(11, 18, 21, 28, "ui_blue")            # doorway
    c.rect(11, 18, 21, 19, "ui_blue", SHADOW)
    c.px(19, 23, "gold", BASE, lock=True)        # handle
    for i, x in enumerate(range(3, 29, 5)):      # scalloped awning
        ramp = "cloth_red" if i % 2 == 0 else "cream"
        c.rect(x, 6, x + 4, 12, ramp)
        c.disc(x + 2, 12, 2.4, ramp)
    c.rect(2, 5, 30, 7, "wood_dark")
    c.px(4, 6, "wood_dark", LIGHT, lock=True)


@icon(U, "Currency")
def ui_currency(c):
    # a stack, so it never reads as the single Gold Coin item
    for i, (x, y) in enumerate(((10, 24), (13, 19), (16, 14))):
        c.ellipse(x + 3, y, 10, 4, "gold_deep")
        c.rect(x - 7, y - 3, x + 13, y, "gold_deep")
        c.ellipse(x + 3, y - 3, 10, 4, "gold")
        c.ellipse(x + 1, y - 4, 5, 2, "gold", HILITE, lock=True)
    c.px(9, 9, "gold", HILITE, lock=True)


@icon(U, "Skills")
def ui_skills(c):
    for i, (x, h) in enumerate(((5, 8), (12, 14), (19, 20))):     # rising bars
        c.rect(x, 28 - h, x + 5, 28, "ui_blue")
        c.rect(x, 28 - h, x + 5, 29 - h, "ui_blue", LIGHT)
    c.rect(2, 29, 30, 30, "ui_dark")
    star = ["   X   ", "  XXX  ", "XXXXXXX", " XXXXX ", " XX XX "]
    c.stamp(star, {"X": ("gold", BASE)}, 22, 2)
    c.stamp(["   X  ", "  XXX "], {"X": ("gold", HILITE)}, 22, 2)


@icon(U, "Pets")
def ui_pets(c):
    c.ellipse(16, 22, 9, 7.5, "ui_blue")         # paw pad
    c.ellipse(14, 20, 5, 4, "ui_blue", LIGHT, lock=True)
    # toes spaced so the auto-outline draws a seam between each one
    for x, y in ((5.5, 12), (12, 8.5), (20, 8.5), (26.5, 12)):
        c.ellipse(x, y, 2.9, 3.6, "ui_blue")
        c.px(x - 1, y - 2, "ui_blue", HILITE, lock=True)


@icon(U, "Trading")
def ui_trading(c):
    # two arrows swapping past each other
    c.rect(6, 8, 24, 11, "ui_blue")
    c.poly([(24, 5), (30, 9.5), (24, 14)], "ui_blue")
    c.rect(8, 20, 26, 23, "gold")
    c.poly([(8, 17), (2, 21.5), (8, 26)], "gold")
    c.rect(6, 8, 24, 9, "ui_blue", LIGHT)
    c.rect(8, 20, 26, 21, "gold", LIGHT)


@icon(U, "Market")
def ui_market(c):
    c.poly([(4, 14), (28, 14), (25, 28), (7, 28)], "wood")    # basket
    for x in range(7, 26, 4):                    # weave
        c.line(x, 14, x - 1, 28, "wood", OUTLINE, lock=True)
    c.line(5, 20, 27, 20, "wood", OUTLINE, lock=True)
    c.rect(3, 12, 29, 15, "wood_dark")           # rim
    c.disc(11, 10, 4, "cloth_red", BASE, lock=True)           # produce
    c.disc(20, 9, 4, "leaf", BASE, lock=True)
    c.disc(16, 12, 3.4, "orange", BASE, lock=True)
    c.px(10, 8, "cloth_red", HILITE, lock=True)
    c.px(19, 7, "leaf", HILITE, lock=True)


@icon(U, "Auction")
def ui_auction(c):
    c.rect(5, 25, 29, 30, "wood_dark")           # sounding block
    c.rect(5, 25, 29, 26, "wood", LIGHT)
    c.line(15, 12, 7, 24, "wood", BASE, width=3)             # handle
    c.rect(11, 4, 28, 13, "wood")                            # gavel head
    c.rect(11, 4, 28, 5, "wood_light", LIGHT)
    c.rect(11, 4, 14, 13, "brass")                           # end bands
    c.rect(25, 4, 28, 13, "brass")
    for x, y in ((5, 20), (2, 16), (8, 15)):                 # impact ticks
        c.px(x, y, "yellow", HILITE, lock=True)


@icon(U, "Teleport")
def ui_teleport(c):
    c.ellipse(16, 16, 12, 13, "magic_deep")      # portal rim
    c.ellipse(16, 16, 9, 10, "magic")
    c.ellipse(16, 16, 6, 7, "amethyst", LIGHT)
    c.ellipse(16, 16, 3, 3.5, "white", HILITE)
    for x, y in ((6, 6), (26, 8), (4, 24), (28, 22), (16, 1)):
        c.px(x, y, "magic", LIGHT, lock=True)    # escaping motes
    c.px(11, 9, "white", HILITE, lock=True)


@icon(U, "Home")
def ui_home(c):
    c.poly([(16, 2), (30, 15), (26, 15), (26, 29), (6, 29), (6, 15), (2, 15)],
           "cloth_red")                          # roof + walls
    c.rect(7, 16, 25, 29, "cream")
    c.poly([(16, 3), (29, 15), (3, 15)], "cloth_red")
    c.poly([(16, 3), (16, 15), (3, 15)], "cloth_red", LIGHT)
    c.rect(13, 20, 19, 29, "wood_dark")          # door
    c.px(18, 25, "gold", BASE, lock=True)
    c.rect(8, 18, 11, 21, "ui_blue")             # windows
    c.rect(21, 18, 24, 21, "ui_blue")
    c.px(8, 18, "ui_blue", HILITE, lock=True)


@icon(U, "Build")
def ui_build(c):
    # two courses laid, the next block hovering into place above them
    for x, y in ((1, 24), (12, 24), (23, 24), (6, 18), (17, 18)):
        c.rect(x, y, x + 9, y + 5, "ui_blue")
        c.rect(x, y, x + 9, y + 1, "ui_blue", LIGHT)
        c.rect(x, y, x + 9, y, "ui_dark", OUTLINE, lock=True)
    c.rect(5, 7, 19, 14, "ui_light")             # floating block
    c.rect(5, 7, 19, 8, "white", HILITE)
    plus = ["  XXX  ", "  XXX  ", "XXXXXXX", "XXXXXXX", "  XXX  ", "  XXX  "]
    c.stamp(plus, {"X": ("leaf", BASE)}, 22, 2)
    c.stamp(["  XX", "  XX"], {"X": ("leaf", HILITE)}, 22, 2)
    c.px(3, 4, "yellow", HILITE, lock=True)


@icon(U, "Destroy")
def ui_destroy(c):
    c.rect(4, 12, 28, 29, "stone")               # cracked block
    c.rect(4, 12, 28, 13, "stone", LIGHT)
    for pts in (((9, 12), (13, 18), (9, 23), (12, 29)),
                ((20, 12), (18, 19), (23, 22), (21, 29))):
        for i in range(len(pts) - 1):
            c.line(*pts[i], *pts[i + 1], "stone", OUTLINE, lock=True)
    c.line(13, 18, 18, 19, "stone", OUTLINE, lock=True)
    cross = ["XX     XX", "XXX   XXX", " XXX XXX ", "  XXXXX  ", "   XXX   ",
             "  XXXXX  ", " XXX XXX ", "XXX   XXX", "XX     XX"]
    c.stamp(cross, {"X": ("cloth_red", BASE)}, 12, 1)
    c.stamp(["XX", "XX"], {"X": ("cloth_red", HILITE)}, 12, 1)
