# Tqcticals Pixel Pack

194 original 32×32 pixel-art sprites for a Growtopia-flavoured Roblox sandbox:
**45 world blocks** you place in the world, and **149 item / UI / achievement
icons** that sit in menus.

Everything here is generated from source in [`tools/pixelart`](../../tools/pixelart).
The PNGs are build output — to change art, edit the Python and re-run the
builder, don't paint over the pixels.

```bash
pip install Pillow
python3 tools/pixelart/build.py
```

Open [`preview.html`](preview.html) to see the whole pack (blocks are shown
tiled 2×2 so you can judge the seams).

---

## Two kinds of sprite

The pack deliberately speaks two visual languages, because they do different jobs.

|                | **Blocks** (`blocks/`)                | **Icons** (everything else)          |
| -------------- | ------------------------------------- | ------------------------------------ |
| Framing        | Fills the full 32×32 cell             | Centred silhouette on transparency   |
| Edges          | Chunky bevel + dark seam, tiles       | 1px contour hugging the shape        |
| Tonal range    | 7 stops incl. crevice darks/speculars | 5 stops                              |
| Used for       | World terrain, walls, backgrounds     | Inventory, hotbar, shop, UI, badges  |

A block reads as an individual brick even in a wall of forty, because each tile
keeps its own bevel and seam. That's the Growtopia trick, and it's why blocks
aren't drawn as seamless noise.

## Contents

**Blocks (45)**
- *Ground* — Dirt, Grass, Cave Rock, Bedrock, Sand, Gravel, Snow, Clay
- *Ore veins* — Coal, Iron, Gold, Diamond, Ruby, Emerald
- *Built* — Brick Wall, Stone Brick, Sandstone Brick, Wood Plank, Log, Marble,
  Checker, Metal Plate, Glass, Neon
- *Nature* — Leaves, Bamboo, Cactus, Mushroom, Vine, Hay Bale
- *Liquids & FX* — Lava, Water, Ice, Slime, Cloud
- *Special* — Obsidian, Crystal, Magic, Portal, Candy, Spikes
- *Backgrounds* — Cave, Wood, Brick, Sky (darker and recessed, so they read as
  behind the player)

**Icons (149)** — currency (7), gems (7), tools (14), farming (10), resources
(10), nature (8), furniture (8), building (8), equipment (8), cosmetics (14),
food (8), potions (6), misc (12), UI (18), achievements (11).

## How it stays consistent

Every sprite is drawn against palette *ramps*, never raw RGB. A ramp is
generated from one base colour by fixed maths, so across all 194 sprites:

- every shadow cools toward the same indigo `#1E1636`;
- every highlight warms toward the same cream `#FFF6DB`;
- one key light from the top-left, applied by the same code path;
- every contour is a darkened tint of the colour it hugs, never flat black.

See [`palette.png`](palette.png) for all 70 ramps × 7 tonal stops.

The builder refuses to ship art that breaks the rules. Every sprite is checked
for off-palette colours and semi-transparent pixels; icons additionally for
centring, readable size and a transparent border; blocks for full cell
coverage. `validation: clean` in the build output means all 194 passed.

## Using it in Roblox

Upload `sheets/atlas.png` (512×416, 16 columns), put the returned asset id in
`PixelAssets.lua`, and drop that in as a ModuleScript:

```lua
local PixelAssets = require(ReplicatedStorage.PixelAssets)

PixelAssets.Apply(someImageLabel, "gold_coin")   -- item icon
PixelAssets.Apply(slotButton, "blk_ruby_vein")   -- block, for the hotbar

for _, key in PixelAssets.List("blocks") do
    print(PixelAssets.Icons[key].Label)
end
```

`Apply` sets `ImageRectOffset`/`ImageRectSize` from the atlas and forces
`ResamplerMode.Pixelated` — without that last part Roblox smooths the art and
the pixels turn to mush.

For blocks **in the world**, use the individual PNG from `icons/32/blocks/` as a
`Texture` (not a `Decal`) with `StudsPerTileU`/`StudsPerTileV` set to your block
size, so one tile maps to one block. `manifest.json` flags these with
`"tileable": true`.

Prefer separate uploads over the atlas? Every sprite is also in
`icons/32/<category>/<key>.png`, with 512×512 nearest-neighbour versions in
`icons/512/` for store art, thumbnails and marketing.

## Originality

All artwork is original, authored as code in this repository. It takes
*inspiration* from the readability and charm of games like Growtopia, Terraria,
Stardew Valley and Forager — chunky silhouettes, saturated colour, friendly
shapes — without reproducing any of their assets, sprites or specific designs.
Safe to ship commercially.
