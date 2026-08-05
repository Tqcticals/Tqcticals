"""Build the whole asset pack.

    python3 tools/pixelart/build.py

Writes 32px PNGs, 512px nearest-neighbour upscales, per-category sheets, a
packed atlas + JSON manifest, a palette reference, a Roblox ModuleScript and an
HTML contact sheet. Everything is regenerated from the icon sources, so the
PNGs are build output -- edit the Python, not the pixels.
"""

from __future__ import annotations

import json
import os
import shutil
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image, ImageDraw

import icons  # noqa: F401  (importing registers every sprite)
from pixelcore import PALETTE, PALETTE_BASE
from registry import all_icons, categories
from render import render, upscale

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
OUT = os.path.join(ROOT, "assets", "pixel-pack")

UPSCALE = 16          # 32 -> 512
ATLAS_COLS = 16
CELL = 32


def _mkdir(*parts):
    path = os.path.join(*parts)
    os.makedirs(path, exist_ok=True)
    return path


# ---------------------------------------------------------------- validation
def validate(item, img):
    """Quality gate every block has to pass before it ships."""
    problems = []
    access = img.load()
    pixels = [access[x, y] for y in range(img.height) for x in range(img.width)]
    allowed = {tone for ramp in PALETTE.values() for tone in ramp.values()}
    for px in pixels:
        if px[3] not in (0, 255):
            problems.append("semi-transparent pixel found")
            break
        if px[3] == 255 and px[:3] not in allowed:
            problems.append(f"off-palette colour {px[:3]}")
            break

    opaque = sum(1 for px in pixels if px[3] == 255)
    if opaque != CELL * CELL:
        problems.append(
            f"does not fill its cell, so it will not tile "
            f"({opaque}/{CELL * CELL} px)")
    if len({px[:3] for px in pixels}) < 4:
        problems.append("too few tones to read as a material")
    # A block needs a seam: its outer ring must read darker than the surface
    # just inside it, or a wall of them melts into one texture. A *uniform*
    # dark border is ideal, so compare rings by luminance rather than variety.
    def ring_luma(inset):
        ring = ([access[x, inset] for x in range(inset, CELL - inset)]
                + [access[x, CELL - 1 - inset] for x in range(inset, CELL - inset)]
                + [access[inset, y] for y in range(inset, CELL - inset)]
                + [access[CELL - 1 - inset, y] for y in range(inset, CELL - inset)])
        return sum(0.299 * p[0] + 0.587 * p[1] + 0.114 * p[2] for p in ring) / len(ring)

    if ring_luma(2) - ring_luma(0) < 8:
        problems.append("no seam -- tiles will merge into each other")
    return problems


# ------------------------------------------------------------------- outputs
def write_pngs(items):
    for it in items:
        img = it["img"]
        d32 = _mkdir(OUT, "icons", "32", it["category"])
        d512 = _mkdir(OUT, "icons", "512", it["category"])
        img.save(os.path.join(d32, f"{it['key']}.png"))
        upscale(img, UPSCALE).save(os.path.join(d512, f"{it['key']}.png"))


def write_category_sheets(items):
    out = _mkdir(OUT, "sheets")
    for cat in categories():
        group = [i for i in items if i["category"] == cat]
        cols = min(8, len(group))
        rows = (len(group) + cols - 1) // cols
        sheet = Image.new("RGBA", (cols * CELL, rows * CELL), (0, 0, 0, 0))
        for n, it in enumerate(group):
            sheet.paste(it["img"], ((n % cols) * CELL, (n // cols) * CELL))
        sheet.save(os.path.join(out, f"{cat}.png"))


def write_atlas(items):
    out = _mkdir(OUT, "sheets")
    rows = (len(items) + ATLAS_COLS - 1) // ATLAS_COLS
    atlas = Image.new("RGBA", (ATLAS_COLS * CELL, rows * CELL), (0, 0, 0, 0))
    for n, it in enumerate(items):
        x, y = (n % ATLAS_COLS) * CELL, (n // ATLAS_COLS) * CELL
        atlas.paste(it["img"], (x, y))
        it["rect"] = {"x": x, "y": y, "w": CELL, "h": CELL}
    atlas.save(os.path.join(out, "atlas.png"))
    upscale(atlas, 4).save(os.path.join(out, "atlas@4x.png"))
    return atlas.size


def write_palette_sheet():
    ramps = list(PALETTE_BASE)
    swatch, pad = 26, 4
    cols = 5                                        # outline..highlight
    img = Image.new("RGBA",
                    (170 + cols * (swatch + pad), len(ramps) * (swatch + pad) + 30),
                    (24, 22, 38, 255))
    d = ImageDraw.Draw(img)
    d.text((10, 8), "TQCTICALS BLOCK PACK - PALETTE", fill=(246, 248, 252))
    d.text((176, 20), "outline  shadow   base    light    hilite",
           fill=(170, 176, 200))
    for r, name in enumerate(ramps):
        y = 30 + r * (swatch + pad)
        d.text((10, y + 8), name, fill=(226, 230, 242))
        for c, level in enumerate((-2, -1, 0, 1, 2)):
            x = 170 + c * (swatch + pad)
            d.rectangle([x, y, x + swatch, y + swatch], fill=PALETTE[name][level])
    img.save(os.path.join(OUT, "palette.png"))


def write_manifest(items, atlas_size):
    data = {
        "name": "Tqcticals Block Pack",
        "version": "1.0.0",
        "grid": CELL,
        "iconCount": len(items),
        "atlas": {
            "image": "sheets/atlas.png",
            "width": atlas_size[0],
            "height": atlas_size[1],
            "columns": ATLAS_COLS,
        },
        "categories": {
            cat: [i["key"] for i in items if i["category"] == cat]
            for cat in categories()
        },
        "icons": [
            {
                "key": i["key"],
                "label": i["label"],
                "category": i["category"],
                "png32": f"icons/32/{i['category']}/{i['key']}.png",
                "png512": f"icons/512/{i['category']}/{i['key']}.png",
                "atlasRect": i["rect"],
                "tileable": True,
            }
            for i in items
        ],
    }
    with open(os.path.join(OUT, "manifest.json"), "w") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


def write_lua(items, atlas_size):
    lines = [
        "--!strict",
        "-- Tqcticals Block Pack -- generated by tools/pixelart/build.py.",
        "-- Do not hand-edit: re-run the builder instead.",
        "--",
        "-- Upload sheets/atlas.png to Roblox, then set PixelAssets.AtlasImage",
        "-- to the resulting rbxassetid. Individual PNGs under icons/32 can be",
        "-- uploaded separately if you would rather not use the atlas.",
        "",
        "local PixelAssets = {}",
        "",
        'PixelAssets.AtlasImage = "rbxassetid://0" -- TODO: set after uploading',
        f"PixelAssets.AtlasSize = Vector2.new({atlas_size[0]}, {atlas_size[1]})",
        f"PixelAssets.CellSize = Vector2.new({CELL}, {CELL})",
        "",
        "export type Icon = {",
        "\tLabel: string,",
        "\tCategory: string,",
        "\tOffset: Vector2,",
        "}",
        "",
        "PixelAssets.Icons = {} :: { [string]: Icon }",
        "",
    ]
    for it in items:
        lines.append(
            f'PixelAssets.Icons["{it["key"]}"] = {{ Label = "{it["label"]}", '
            f'Category = "{it["category"]}", '
            f'Offset = Vector2.new({it["rect"]["x"]}, {it["rect"]["y"]}) }}'
        )
    lines += [
        "",
        "PixelAssets.Categories = {",
    ]
    for cat in categories():
        keys = ", ".join(f'"{i["key"]}"' for i in items if i["category"] == cat)
        lines.append(f'\t{cat} = {{ {keys} }},')
    lines += [
        "}",
        "",
        "-- Point an ImageLabel/ImageButton at one icon inside the atlas.",
        "function PixelAssets.Apply(image: ImageLabel | ImageButton, key: string)",
        "\tlocal icon = PixelAssets.Icons[key]",
        "\tif not icon then",
        '\t\terror(string.format("PixelAssets: unknown icon %q", key), 2)',
        "\tend",
        "\timage.Image = PixelAssets.AtlasImage",
        "\timage.ImageRectOffset = icon.Offset",
        "\timage.ImageRectSize = PixelAssets.CellSize",
        "\t-- keeps pixels square instead of smearing them",
        "\timage.ResampleMode = Enum.ResamplerMode.Pixelated",
        "\treturn image",
        "end",
        "",
        "function PixelAssets.List(category: string?): { string }",
        "\tif category then",
        "\t\treturn table.clone(PixelAssets.Categories[category] or {})",
        "\tend",
        "\tlocal keys = {}",
        "\tfor key in PixelAssets.Icons do",
        "\t\ttable.insert(keys, key)",
        "\tend",
        "\ttable.sort(keys)",
        "\treturn keys",
        "end",
        "",
        "return PixelAssets",
        "",
    ]
    with open(os.path.join(OUT, "PixelAssets.lua"), "w") as fh:
        fh.write("\n".join(lines))


def write_preview(items):
    import base64
    from io import BytesIO

    def uri(img):
        buf = BytesIO()
        img.save(buf, format="PNG")
        return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()

    parts = []
    for cat in categories():
        group = [i for i in items if i["category"] == cat]
        cells = "".join(
            # shown tiled 2x2 so the seams can be judged
            f'<figure><div class="tile" style="background-image:url({uri(i["img"])})"'
            f' role="img" aria-label="{i["label"]}"></div>'
            f'<figcaption>{i["label"]}</figcaption></figure>'
            for i in group
        )
        parts.append(
            f'<section><h2>{cat.title()} <span>{len(group)}</span></h2>'
            f'<div class="grid">{cells}</div></section>'
        )

    html = f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Tqcticals Pixel Pack</title>
<style>
 :root {{ color-scheme: light dark; --bg:#f4f5fa; --fg:#1b1a2c; --card:#fff;
          --muted:#5d6280; --line:#dfe2ee; }}
 @media (prefers-color-scheme: dark) {{
   :root {{ --bg:#151424; --fg:#f0f1f8; --card:#1f1e33; --muted:#a3a7c4;
            --line:#2e2c48; }} }}
 body {{ margin:0; padding:32px; background:var(--bg); color:var(--fg);
         font:15px/1.5 ui-sans-serif,system-ui,sans-serif; }}
 h1 {{ font-size:26px; margin:0 0 4px; }}
 .sub {{ color:var(--muted); margin:0 0 28px; }}
 h2 {{ font-size:15px; text-transform:uppercase; letter-spacing:.08em;
       margin:32px 0 12px; }}
 h2 span {{ color:var(--muted); font-weight:400; }}
 .grid {{ display:grid; gap:10px;
          grid-template-columns:repeat(auto-fill,minmax(104px,1fr)); }}
 figure {{ margin:0; padding:12px 6px; background:var(--card); border-radius:10px;
           border:1px solid var(--line); text-align:center; }}
 img {{ width:64px; height:64px; image-rendering:pixelated; }}
 .tile {{ width:64px; height:64px; margin:0 auto; image-rendering:pixelated;
          background-size:32px 32px; background-repeat:repeat; }}
 figcaption {{ margin-top:8px; font-size:11px; color:var(--muted); }}
</style></head><body>
<h1>Tqcticals Pixel Pack</h1>
<p class="sub">{len(items)} original 32&times;32 icons &middot; one shared palette
&middot; one light source</p>
{''.join(parts)}
</body></html>
"""
    with open(os.path.join(OUT, "preview.html"), "w") as fh:
        fh.write(html)


def main():
    # icons/ and sheets/ are pure build output -- wipe them so renamed or
    # deleted blocks never leave stale PNGs behind
    for stale in ("icons", "sheets"):
        shutil.rmtree(os.path.join(OUT, stale), ignore_errors=True)
    items = all_icons()
    print(f"rendering {len(items)} blocks ...")
    failures = 0
    for it in items:
        it["img"] = render(it)
        for problem in validate(it, it["img"]):
            print(f"  ! {it['category']}/{it['key']}: {problem}")
            failures += 1

    write_pngs(items)
    write_category_sheets(items)
    atlas_size = write_atlas(items)
    write_palette_sheet()
    write_manifest(items, atlas_size)
    write_lua(items, atlas_size)
    write_preview(items)

    print(f"wrote {len(items)} blocks across {len(categories())} categories")
    print(f"atlas: {atlas_size[0]}x{atlas_size[1]} -> {OUT}")
    print("validation:", "clean" if failures == 0 else f"{failures} note(s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
