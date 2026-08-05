"""
pixelcore -- a tiny deterministic pixel-art engine.

Everything in this asset pack is drawn as flat shapes on a 32x32 grid where each
pixel stores a *palette ramp* plus a *shade level* instead of a raw RGB value.
That indirection is what makes ~150 hand-authored icons look like one game:

  * every ramp is generated from a single base colour with the same maths, so
    every shadow leans into the same indigo and every highlight into the same
    cream (one global light source, one shadow temperature);
  * `shade()` applies the same top-left key light to every sprite;
  * `outline()` wraps every silhouette in the same 1px darkened contour.

Nothing here is random and nothing is sampled from another game's art -- the
shapes are authored by hand in the icon modules, this file only handles colour,
lighting and rasterisation.
"""

from __future__ import annotations

# Global lighting constants. Shadows cool toward indigo, lights warm toward
# cream. Used by every ramp so the whole pack shares one light rig.
INDIGO = (30, 22, 54)
CREAM = (255, 246, 219)

W = H = 32

# Seven tonal stops. OUTLINE/SHADOW/BASE/LIGHT/HILITE keep the values the item
# icons were drawn against; DEEP and SPEC were added for the block set, which
# needs crevice darks and wet speculars to read as chunky rendered tiles.
OUTLINE = -3
DEEP = -2
SHADOW = -1
BASE = 0
LIGHT = 1
HILITE = 2
SPEC = 3


def _mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _scale(rgb, m):
    return tuple(max(0, min(255, round(c * m))) for c in rgb)


def make_ramp(base):
    """Build a 5 step ramp (outline..highlight) from one base colour."""
    return {
        OUTLINE: _mix(_scale(base, 0.36), INDIGO, 0.58),
        DEEP: _mix(_scale(base, 0.50), INDIGO, 0.38),
        SHADOW: _mix(_scale(base, 0.68), INDIGO, 0.22),
        BASE: tuple(base),
        LIGHT: _mix(_scale(base, 1.16), CREAM, 0.20),
        HILITE: _mix(_scale(base, 1.26), CREAM, 0.46),
        SPEC: _mix(_scale(base, 1.40), CREAM, 0.74),
    }


# ---------------------------------------------------------------------------
# The pack palette.
#
# Deliberately small and hue-disciplined: warm earths, one green family, one
# blue family, one purple family, plus the metals. Icons may only reference
# these names, which is what keeps 149 sprites from drifting apart.
# ---------------------------------------------------------------------------
PALETTE_BASE = {
    # metals & currency
    "gold": (247, 190, 62),
    "gold_deep": (214, 141, 34),
    "silver": (198, 209, 224),
    "copper": (206, 121, 68),
    "platinum": (222, 238, 246),
    "iron": (151, 162, 180),
    "steel": (110, 124, 148),
    "bronze": (176, 116, 60),
    "brass": (222, 170, 78),
    # gems
    "sapphire": (74, 152, 240),
    "emerald": (62, 200, 132),
    "amethyst": (166, 108, 236),
    "ruby": (233, 66, 96),
    "topaz": (250, 170, 60),
    "diamond": (146, 230, 240),
    "crystal": (176, 222, 250),
    "rose_gem": (245, 128, 190),
    # earth & stone
    "dirt": (137, 92, 58),
    "dirt_dark": (105, 68, 43),
    "stone": (146, 148, 162),
    "stone_dark": (104, 106, 122),
    "sand": (231, 199, 133),
    "sandstone": (216, 178, 114),
    "coal": (68, 68, 84),
    "obsidian": (72, 58, 100),
    "brick": (192, 88, 72),
    "marble": (236, 238, 246),
    "clay": (198, 130, 96),
    # wood & plants
    "wood": (168, 116, 70),
    "wood_dark": (122, 80, 48),
    "wood_light": (206, 158, 100),
    "bark": (108, 76, 52),
    "leaf": (86, 186, 84),
    "leaf_dark": (54, 138, 66),
    "leaf_light": (140, 214, 96),
    "grass": (110, 200, 96),
    "moss": (98, 158, 72),
    "cactus": (94, 176, 108),
    "bamboo": (168, 206, 106),
    # organics / food
    "red": (226, 66, 66),
    "red_dark": (176, 44, 52),
    "orange": (244, 140, 54),
    "yellow": (250, 214, 84),
    "wheat": (232, 190, 96),
    "cream": (248, 226, 178),
    "bread": (214, 160, 92),
    "meat": (198, 82, 82),
    "meat_dark": (152, 54, 62),
    "pink": (246, 148, 178),
    "berry": (92, 116, 214),
    "melon": (236, 90, 100),
    "choco": (110, 68, 50),
    "cheese": (250, 196, 78),
    # liquids & fx
    "water": (78, 168, 236),
    "aqua": (108, 216, 226),
    "flame": (250, 148, 52),
    "flame_hot": (252, 216, 108),
    "ice": (168, 224, 250),
    "lava": (238, 96, 44),
    "magic": (186, 122, 246),
    "magic_deep": (124, 74, 200),
    "poison": (140, 220, 92),
    "shadow": (86, 76, 118),
    # neutrals & UI
    "white": (246, 248, 252),
    "bone": (232, 230, 218),
    "cloth": (226, 232, 240),
    "linen": (214, 206, 190),
    "night": (58, 52, 84),
    "ink": (46, 42, 68),
    "ui_blue": (92, 152, 236),
    "ui_dark": (76, 84, 122),
    "ui_light": (206, 216, 236),
    "leather": (150, 96, 64),
    "cloth_red": (206, 62, 74),
    "cloth_blue": (78, 118, 214),
    "cloth_green": (86, 172, 104),
    "cloth_purple": (146, 92, 208),
    "glass": (188, 226, 240),
    # materials the block set needs that the item palette never called for
    "rust": (160, 88, 52),
    "granite": (176, 140, 136),
    "basalt": (78, 78, 94),
    "limestone": (222, 214, 190),
    "coral": (250, 132, 122),
    "sponge": (238, 206, 96),
    "honey": (242, 172, 52),
    "void": (36, 30, 58),
}

PALETTE = {name: make_ramp(rgb) for name, rgb in PALETTE_BASE.items()}

# A few ramps read better with a hand-tuned outline (very dark or very light
# bases otherwise lose their contour).
PALETTE["obsidian"][OUTLINE] = (28, 22, 44)
PALETTE["coal"][OUTLINE] = (26, 26, 38)
PALETTE["ink"][OUTLINE] = (24, 22, 38)
PALETTE["night"][OUTLINE] = (26, 24, 42)
PALETTE["void"][OUTLINE] = (18, 15, 32)
PALETTE["basalt"][OUTLINE] = (28, 28, 42)
for _pale in ("white", "marble", "platinum", "cloth", "bone", "glass", "ice",
              "cream", "limestone"):
    PALETTE[_pale][OUTLINE] = _mix(PALETTE[_pale][OUTLINE], INDIGO, 0.35)


class Canvas:
    """A 32x32 grid of (ramp, level, locked) cells. `None` means transparent."""

    def __init__(self, w=W, h=H):
        self.w, self.h = w, h
        self.g = [[None] * w for _ in range(h)]

    # -- low level ---------------------------------------------------------
    def px(self, x, y, ramp, level=BASE, lock=False):
        x, y = int(x), int(y)
        if 0 <= x < self.w and 0 <= y < self.h:
            self.g[y][x] = (ramp, level, lock)

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.g[y][x]
        return None

    def erase(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.g[int(y)][int(x)] = None

    # -- primitives --------------------------------------------------------
    def rect(self, x0, y0, x1, y1, ramp, level=BASE, lock=False):
        """Inclusive filled rectangle."""
        for y in range(int(y0), int(y1) + 1):
            for x in range(int(x0), int(x1) + 1):
                self.px(x, y, ramp, level, lock)

    def frame(self, x0, y0, x1, y1, ramp, level=BASE, lock=False):
        for x in range(int(x0), int(x1) + 1):
            self.px(x, y0, ramp, level, lock)
            self.px(x, y1, ramp, level, lock)
        for y in range(int(y0), int(y1) + 1):
            self.px(x0, y, ramp, level, lock)
            self.px(x1, y, ramp, level, lock)

    def clear_rect(self, x0, y0, x1, y1):
        for y in range(int(y0), int(y1) + 1):
            for x in range(int(x0), int(x1) + 1):
                self.erase(x, y)

    def disc(self, cx, cy, rad, ramp, level=BASE, lock=False):
        r2 = rad * rad
        for y in range(self.h):
            for x in range(self.w):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                if dx * dx + dy * dy <= r2:
                    self.px(x, y, ramp, level, lock)

    def ring(self, cx, cy, rad, thickness, ramp, level=BASE, lock=False):
        outer, inner = rad * rad, (rad - thickness) * (rad - thickness)
        for y in range(self.h):
            for x in range(self.w):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                d = dx * dx + dy * dy
                if inner < d <= outer:
                    self.px(x, y, ramp, level, lock)

    def ellipse(self, cx, cy, rx, ry, ramp, level=BASE, lock=False):
        for y in range(self.h):
            for x in range(self.w):
                dx, dy = (x + 0.5 - cx) / rx, (y + 0.5 - cy) / ry
                if dx * dx + dy * dy <= 1.0:
                    self.px(x, y, ramp, level, lock)

    def line(self, x0, y0, x1, y1, ramp, level=BASE, width=1, lock=False):
        x0, y0, x1, y1 = int(x0), int(y0), int(x1), int(y1)
        dx, dy = abs(x1 - x0), -abs(y1 - y0)
        sx = 1 if x0 < x1 else -1
        sy = 1 if y0 < y1 else -1
        err = dx + dy
        half = width // 2
        while True:
            for oy in range(-half, width - half):
                for ox in range(-half, width - half):
                    self.px(x0 + ox, y0 + oy, ramp, level, lock)
            if x0 == x1 and y0 == y1:
                break
            e2 = 2 * err
            if e2 >= dy:
                err += dy
                x0 += sx
            if e2 <= dx:
                err += dx
                y0 += sy

    def poly(self, pts, ramp, level=BASE, lock=False):
        """Scanline fill of a closed polygon (points are pixel centres)."""
        if len(pts) < 3:
            return
        ys = [p[1] for p in pts]
        for y in range(int(min(ys)), int(max(ys)) + 1):
            xs = []
            n = len(pts)
            for i in range(n):
                ax, ay = pts[i]
                bx, by = pts[(i + 1) % n]
                if ay == by:
                    continue
                if min(ay, by) <= y < max(ay, by):
                    xs.append(ax + (y - ay) * (bx - ax) / (by - ay))
            xs.sort()
            for i in range(0, len(xs) - 1, 2):
                for x in range(int(round(xs[i])), int(round(xs[i + 1])) + 1):
                    self.px(x, y, ramp, level, lock)
        # close the contour so thin polys never drop out
        for i in range(len(pts)):
            ax, ay = pts[i]
            bx, by = pts[(i + 1) % len(pts)]
            self.line(ax, ay, bx, by, ramp, level, lock=lock)

    def tri(self, a, b, c, ramp, level=BASE, lock=False):
        self.poly([a, b, c], ramp, level, lock)

    def stamp(self, grid, mapping, ox=0, oy=0, lock=True):
        """Paint an ASCII block. `mapping` maps char -> ramp or (ramp, level)."""
        for j, row in enumerate(grid):
            for i, ch in enumerate(row):
                if ch in (" ", "."):
                    continue
                spec = mapping.get(ch)
                if spec is None:
                    continue
                if isinstance(spec, tuple):
                    ramp, level = spec
                else:
                    ramp, level = spec, BASE
                self.px(ox + i, oy + j, ramp, level, lock)

    # -- shading helpers ---------------------------------------------------
    def sphere(self, cx, cy, rad, ramp, lx=-0.50, ly=-0.55, lock=True,
               bands=(0.26, 0.50, 0.86)):
        """A lit ball: the workhorse for coins, orbs, fruit and potion bulbs.

        Shading is concentric around a key-light point offset toward the
        top-left, which reads as a rounded surface instead of a flat wedge.
        """
        r2 = rad * rad
        # light point sits just inside the upper-left of the form
        lpx, lpy = cx + lx * rad * 0.62, cy + ly * rad * 0.62
        hi, lit, mid = bands
        for y in range(self.h):
            for x in range(self.w):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                d2 = dx * dx + dy * dy
                if d2 > r2:
                    continue
                ex, ey = (x + 0.5 - lpx) / (2 * rad), (y + 0.5 - lpy) / (2 * rad)
                d = (ex * ex + ey * ey) ** 0.5
                if d < hi:
                    lv = HILITE
                elif d < lit:
                    lv = LIGHT
                elif d < mid:
                    lv = BASE
                else:
                    lv = SHADOW
                # keep the lit rim from blowing out at the very silhouette
                if d2 / r2 > 0.86 and lv == HILITE:
                    lv = LIGHT
                self.px(x, y, ramp, lv, lock)

    def facet(self, pts, ramp, level=BASE):
        """A locked flat plane -- used to cut crisp gem facets."""
        self.poly(pts, ramp, level, lock=True)

    def shade(self, internal=True):
        """One key light from the top-left, applied to every unlocked pixel."""
        src = [row[:] for row in self.g]

        def cell(x, y):
            if 0 <= x < self.w and 0 <= y < self.h:
                return src[y][x]
            return None

        for y in range(self.h):
            for x in range(self.w):
                c = src[y][x]
                if c is None or c[2]:
                    continue
                ramp, lv, _ = c

                def edge(ox, oy):
                    n = cell(x + ox, y + oy)
                    if n is None:
                        return True
                    return internal and n[0] != ramp

                lit = edge(0, -1) or edge(-1, 0) or edge(-1, -1)
                dark = edge(0, 1) or edge(1, 0) or edge(1, 1)
                if lit and not dark:
                    lv += 1
                elif dark and not lit:
                    lv -= 1
                self.g[y][x] = (ramp, max(SHADOW, min(LIGHT, lv)), False)

    def outline(self):
        """1px contour hugging the silhouette, tinted from the pixel it hugs."""
        src = [row[:] for row in self.g]
        for y in range(self.h):
            for x in range(self.w):
                if src[y][x] is not None:
                    continue
                pick = None
                for ox, oy in ((0, -1), (0, 1), (-1, 0), (1, 0)):
                    nx, ny = x + ox, y + oy
                    if 0 <= nx < self.w and 0 <= ny < self.h and src[ny][nx]:
                        pick = src[ny][nx][0]
                        break
                if pick:
                    self.g[y][x] = (pick, OUTLINE, True)

    def inner_line(self, x0, y0, x1, y1, ramp):
        """Draw a dark seam only where pixels already exist (panel details)."""
        pts = []
        self.line(x0, y0, x1, y1, "__probe__")
        for y in range(self.h):
            for x in range(self.w):
                if self.g[y][x] and self.g[y][x][0] == "__probe__":
                    pts.append((x, y))
        for x, y in pts:
            self.g[y][x] = None
        for x, y in pts:
            cur = None
            for ox, oy in ((0, 0), (0, -1), (0, 1), (-1, 0), (1, 0)):
                c = self.get(x + ox, y + oy)
                if c:
                    cur = c[0]
                    break
            if cur:
                self.px(x, y, ramp or cur, OUTLINE, lock=True)

    # -- output ------------------------------------------------------------
    def to_rgba(self):
        out = []
        for y in range(self.h):
            row = []
            for x in range(self.w):
                c = self.g[y][x]
                if c is None:
                    row.append((0, 0, 0, 0))
                else:
                    ramp, lv, _ = c
                    lv = max(OUTLINE, min(SPEC, lv))
                    row.append(PALETTE[ramp][lv] + (255,))
            out.append(row)
        return out


def bake(fn, shade=True, internal=True):
    """Run an icon function, then apply the shared light rig + contour."""
    c = Canvas()
    fn(c)
    if shade:
        c.shade(internal=internal)
    c.outline()
    return c
