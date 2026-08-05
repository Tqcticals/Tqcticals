"""Dev-only contact sheet: renders one category big so shapes can be eyeballed."""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from PIL import Image, ImageDraw
import icons  # noqa: F401
from registry import all_icons
from render import render, upscale

want = sys.argv[1] if len(sys.argv) > 1 else None
out = sys.argv[2] if len(sys.argv) > 2 else "/tmp/qa.png"
items = [i for i in all_icons() if want in (None, i["category"])]
Z, COLS = 6, 8
cw, ch = 32 * Z + 8, 32 * Z + 20
rows = (len(items) + COLS - 1) // COLS
sheet = Image.new("RGBA", (cw * min(COLS, len(items)), ch * rows), (238, 240, 246, 255))
d = ImageDraw.Draw(sheet)
for i, it in enumerate(items):
    x, y = (i % COLS) * cw, (i // COLS) * ch
    if (i // COLS + i % COLS) % 2 == 0:
        d.rectangle([x, y, x + cw - 1, y + ch - 1], fill=(226, 230, 240, 255))
    ico = render(it)
    if True:   # every sprite is a tile now
        tiled = Image.new("RGBA", (64, 64))
        for ty in (0, 32):
            for tx in (0, 32):
                tiled.paste(ico, (tx, ty))
        sheet.alpha_composite(upscale(tiled, Z // 2), (x + 4, y + 4))
    else:
        sheet.alpha_composite(upscale(ico, Z), (x + 4, y + 4))
    d.text((x + 5, y + 32 * Z + 6), it["label"][:22], fill=(40, 40, 60))
sheet.save(out)
print(f"{len(items)} icons -> {out}")
