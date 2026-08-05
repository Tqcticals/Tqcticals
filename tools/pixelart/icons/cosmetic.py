"""Cosmetic items -- hats, masks, badges and vanity drops."""

from pixelcore import BASE, LIGHT, SHADOW, HILITE, OUTLINE
from registry import icon

C = "cosmetic"

# minimal 3x5 caps, only the letters the badges need
FONT = {
    "V": ["X X", "X X", "X X", "X X", " X "],
    "I": ["XXX", " X ", " X ", " X ", "XXX"],
    "P": ["XX ", "X X", "XX ", "X  ", "X  "],
}


def _text(c, word, x, y, ramp, level=OUTLINE):
    for ch in word:
        c.stamp(FONT[ch], {"X": (ramp, level)}, x, y)
        x += 4


@icon(C, "Rubber Duck")
def rubber_duck(c):
    c.ellipse(15, 21, 11, 7, "yellow")           # body
    c.poly([(20, 16), (28, 13), (24, 22)], "yellow")         # tail
    c.disc(11, 11, 6, "yellow")                  # head
    c.poly([(5, 11), (0, 13), (5, 15)], "orange")            # bill
    c.px(5, 13, "orange", SHADOW, lock=True)
    c.disc(10, 9, 1.6, "ink", BASE, lock=True)   # eye
    c.px(10, 9, "white", HILITE, lock=True)
    c.px(8, 6, "yellow", HILITE, lock=True)
    c.ellipse(15, 26, 9, 2, "yellow", SHADOW, lock=True)     # waterline


@icon(C, "Trophy")
def trophy(c):
    c.poly([(8, 4), (24, 4), (22, 15), (16, 19), (10, 15)], "gold")   # cup
    c.rect(8, 4, 24, 6, "gold", LIGHT)
    c.ring(6, 9, 5, 2, "gold")                   # handles
    c.ring(26, 9, 5, 2, "gold")
    c.clear_rect(9, 4, 23, 14)
    c.poly([(8, 4), (24, 4), (22, 15), (16, 19), (10, 15)], "gold")
    c.poly([(9, 5), (14, 5), (13, 14), (10, 12)], "gold", HILITE)
    c.rect(14, 19, 18, 23, "gold_deep")          # stem
    c.rect(9, 23, 23, 26, "wood_dark")           # plinth
    c.rect(7, 26, 25, 29, "wood_dark")
    c.rect(12, 24, 20, 25, "brass", LIGHT)


@icon(C, "Crown Badge")
def crown_badge(c):
    c.disc(16, 16, 13, "gold_deep", BASE, lock=True)
    c.sphere(16, 16, 11.4, "gold")
    c.ring(16, 16, 11.4, 1, "gold_deep", BASE, lock=True)
    crown = [
        "X    X    X",
        "X    X    X",
        "XX  XXX  XX",
        "XXXXXXXXXXX",
        "XXXXXXXXXXX",
        " XXXXXXXXX ",
        " XXXXXXXXX ",
    ]
    c.stamp(crown, {"X": ("gold_deep", OUTLINE)}, 11, 11)
    for x in (13, 16, 19):
        c.px(x, 17, "ruby", BASE, lock=True)
    c.px(11, 11, "gold", HILITE, lock=True)


@icon(C, "VIP Badge")
def vip_badge(c):
    c.poly([(4, 4), (28, 4), (28, 19), (16, 29), (4, 19)], "amethyst")  # shield
    c.poly([(4, 4), (16, 4), (16, 29), (4, 19)], "amethyst", LIGHT)
    c.frame(4, 4, 28, 19, "gold")
    c.line(4, 19, 16, 29, "gold", BASE)
    c.line(28, 19, 16, 29, "gold", BASE)
    _text(c, "VIP", 10, 10, "gold", HILITE)
    c.px(7, 7, "amethyst", HILITE, lock=True)


@icon(C, "Moderator Badge")
def moderator_badge(c):
    c.poly([(16, 2), (28, 8), (28, 18), (16, 30), (4, 18), (4, 8)], "ui_blue")
    c.poly([(16, 2), (28, 8), (28, 18), (16, 22), (16, 2)], "ui_blue", SHADOW)
    c.poly([(16, 2), (4, 8), (4, 18), (16, 22)], "ui_blue", LIGHT)
    c.ring(16, 15, 12, 1.4, "platinum", BASE, lock=True)
    check = [
        "      XX",
        "     XX ",
        "X   XX  ",
        "XX XX   ",
        " XXX    ",
        "  X     ",
    ]
    c.stamp(check, {"X": ("white", HILITE)}, 12, 10)
    c.px(9, 9, "ui_blue", HILITE, lock=True)


@icon(C, "Paint Palette")
def paint_palette(c):
    c.ellipse(15, 18, 13, 10, "wood_light")
    c.disc(20, 22, 3.4, "__hole__")              # thumb hole
    for y in range(32):
        for x in range(32):
            if c.g[y][x] and c.g[y][x][0] == "__hole__":
                c.g[y][x] = None
    for x, y, ramp in ((8, 12, "cloth_red"), (15, 10, "yellow"),
                       (22, 13, "ui_blue"), (6, 20, "leaf"),
                       (11, 24, "magic"), (24, 20, "orange")):
        c.disc(x, y, 2.4, ramp, BASE, lock=True)
        c.px(x - 1, y - 1, ramp, LIGHT, lock=True)
    c.line(26, 6, 20, 15, "wood_dark", BASE, width=2)        # brush
    c.rect(24, 4, 28, 8, "cloth_red")
    c.px(4, 15, "wood_light", HILITE, lock=True)


@icon(C, "Party Hat")
def party_hat(c):
    c.poly([(16, 2), (26, 27), (6, 27)], "cloth_red")
    c.poly([(16, 2), (21, 15), (16, 27), (11, 15)], "yellow")           # stripe
    c.poly([(16, 2), (18, 8), (16, 12), (14, 8)], "cloth_red")
    for y, ramp in ((13, "aqua"), (19, "leaf"), (25, "ui_blue")):        # bands
        half = int((y - 2) * 0.4)
        c.rect(16 - half, y, 16 + half, y + 1, ramp)
    c.disc(16, 3, 3.2, "pink")                   # pompom
    c.px(15, 2, "pink", HILITE, lock=True)
    c.rect(5, 27, 27, 29, "cloth_red", SHADOW)


@icon(C, "Top Hat")
def top_hat(c):
    c.rect(9, 3, 23, 22, "ink")                  # crown
    c.ellipse(16, 3, 7, 2.4, "ink", LIGHT)
    c.rect(9, 17, 23, 21, "cloth_red")           # band
    c.rect(9, 17, 23, 18, "cloth_red", LIGHT)
    c.ellipse(16, 24, 15, 4, "ink")              # brim
    c.ellipse(16, 23, 15, 3, "night", LIGHT)
    c.px(11, 6, "ink", LIGHT, lock=True)
    c.px(12, 7, "ink", LIGHT, lock=True)


@icon(C, "Pirate Hat")
def pirate_hat(c):
    c.poly([(2, 22), (7, 10), (16, 6), (25, 10), (30, 22),
            (22, 19), (16, 20), (10, 19)], "ink")            # tricorn
    c.poly([(4, 20), (8, 12), (16, 8), (16, 19), (9, 18)], "night", LIGHT)
    c.line(3, 21, 16, 7, "gold", BASE, lock=True)            # gold trim
    c.line(29, 21, 16, 7, "gold", BASE, lock=True)
    skull = [
        " XXX ",
        "X X X",
        "XXXXX",
        " X X ",
    ]
    c.stamp(skull, {"X": ("bone", LIGHT)}, 14, 12)
    c.rect(13, 17, 19, 18, "bone", BASE, lock=True)
    c.px(8, 13, "night", HILITE, lock=True)


@icon(C, "Horse Mask")
def horse_mask(c):
    # long tapering head, jaw kicked forward, ears clear of the skull
    c.poly([(10, 7), (14, 4), (19, 5), (22, 10), (23, 16), (21, 21),
            (22, 26), (17, 30), (12, 28), (11, 21), (9, 14)], "wood")
    c.poly([(10, 7), (14, 4), (15, 27), (12, 28), (11, 21), (9, 14)],
           "wood_light")                         # lit near cheek
    c.poly([(12, 5), (9, 0), (15, 4)], "wood")   # ears
    c.poly([(19, 5), (23, 0), (20, 6)], "wood")
    c.px(10, 1, "wood_light", LIGHT, lock=True)
    c.poly([(19, 4), (25, 8), (26, 16), (22, 13), (20, 7)], "wood_dark")  # mane
    c.line(21, 7, 24, 13, "bark", SHADOW, lock=True)
    c.poly([(13, 24), (21, 25), (20, 29), (14, 28)], "wood_light", LIGHT)  # muzzle
    c.disc(13, 13, 2, "ink", BASE, lock=True)    # eye
    c.px(13, 13, "white", HILITE, lock=True)
    c.disc(16, 27, 1.4, "ink", BASE, lock=True)  # nostrils
    c.disc(19, 26, 1.4, "ink", BASE, lock=True)
    c.px(11, 9, "wood_light", HILITE, lock=True)


@icon(C, "Dragon Mask")
def dragon_mask(c):
    c.poly([(6, 10), (16, 6), (26, 10), (27, 19), (20, 27), (10, 25), (5, 18)],
           "leaf_dark")                          # skull
    c.poly([(6, 10), (16, 6), (17, 24), (10, 25), (5, 18)], "leaf", LIGHT)
    c.poly([(7, 10), (2, 2), (12, 7)], "bone")   # horns
    c.poly([(25, 10), (30, 2), (20, 7)], "bone")
    c.poly([(10, 19), (24, 21), (22, 28), (12, 26)], "leaf_dark", SHADOW)  # snout
    for x in (13, 16, 19, 22):                   # teeth
        c.px(x, 26, "bone", LIGHT, lock=True)
        c.px(x, 27, "bone", BASE, lock=True)
    c.disc(11, 14, 2.4, "flame", BASE, lock=True)            # eyes
    c.disc(21, 15, 2.4, "flame", BASE, lock=True)
    c.px(11, 14, "ink", OUTLINE, lock=True)
    c.px(21, 15, "ink", OUTLINE, lock=True)


@icon(C, "Robot Helmet")
def robot_helmet(c):
    c.rect(5, 7, 27, 26, "steel")                # boxy shell
    c.rect(5, 7, 27, 9, "silver", LIGHT)
    c.rect(8, 12, 24, 19, "ink")                 # visor
    c.rect(9, 13, 23, 15, "aqua", HILITE)
    c.rect(9, 16, 23, 18, "aqua", SHADOW)
    c.rect(2, 13, 5, 20, "iron")                 # ear pods
    c.rect(27, 13, 30, 20, "iron")
    c.rect(15, 2, 17, 7, "iron")                 # antenna
    c.disc(16, 2, 2, "cloth_red", BASE, lock=True)
    for x in (10, 16, 22):                       # vent grille
        c.rect(x, 22, x + 2, 24, "ink")
    c.px(7, 10, "silver", HILITE, lock=True)


@icon(C, "Pumpkin Helmet")
def pumpkin_helmet(c):
    c.ellipse(16, 18, 13, 11, "orange")
    c.ellipse(16, 18, 4.5, 11, "orange", LIGHT, lock=True)
    c.ellipse(7, 18, 3, 9, "orange", SHADOW, lock=True)
    c.ellipse(25, 18, 3, 9, "orange", SHADOW, lock=True)
    c.rect(14, 4, 18, 9, "leaf_dark")            # stem
    c.poly([(8, 13), (14, 13), (11, 18)], "night")           # carved eyes
    c.poly([(18, 13), (24, 13), (21, 18)], "night")
    mouth = [
        "XXXXXXXXXXXX",
        "X XX XX XX X",
        "XX XX XX XXX",
        " XXXXXXXXXX ",
    ]
    c.stamp(mouth, {"X": ("night", BASE)}, 10, 21)
    c.px(9, 12, "orange", HILITE, lock=True)


@icon(C, "Viking Helmet")
def viking_helmet(c):
    c.ellipse(16, 17, 9.5, 10, "iron")           # dome
    c.clear_rect(0, 24, 31, 31)
    c.rect(6, 21, 26, 25, "iron")                # brow band
    c.rect(6, 21, 26, 22, "silver", LIGHT)
    c.rect(14, 8, 18, 25, "steel")               # ridge
    for sgn, x0 in ((-1, 8), (1, 24)):           # thick tapering horns
        c.poly([(x0, 22), (x0 + sgn * 4, 18), (x0 + sgn * 6, 11),
                (x0 + sgn * 7, 4), (x0 + sgn * 3, 9), (x0 - sgn, 15),
                (x0 - sgn * 2, 20)], "bone")
        c.px(x0 + sgn * 6, 6, "bone", LIGHT, lock=True)
        c.px(x0 + sgn * 2, 17, "bone", SHADOW, lock=True)
    for x in (10, 16, 22):
        c.px(x, 23, "brass", BASE, lock=True)    # rivets
    c.px(12, 11, "iron", HILITE, lock=True)
