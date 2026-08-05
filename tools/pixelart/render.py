"""Rasterisation helpers shared by the builder and the QA contact sheets."""

from __future__ import annotations

from PIL import Image

from pixelcore import bake


def render(item):
    """Draw one registered icon and return a 32x32 RGBA image."""
    canvas = bake(item["fn"])
    img = Image.new("RGBA", (canvas.w, canvas.h))
    img.putdata([p for row in canvas.to_rgba() for p in row])
    return img


def upscale(img, factor):
    """Nearest-neighbour only -- pixels must stay square and crisp."""
    return img.resize((img.width * factor, img.height * factor), Image.NEAREST)


def bounds(img):
    """Bounding box of the non-transparent pixels (used by the centring check)."""
    return img.getbbox()
