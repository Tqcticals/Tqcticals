# Tqcticals Block Pack

94 original 32×32 world blocks for a Growtopia-flavoured Roblox sandbox — the
tiles you dig, place and build with.

Everything here is generated from source in [`tools/pixelart`](../../tools/pixelart).
The PNGs are build output — to change art, edit the Python and re-run the
builder, don't paint over the pixels.

```bash
pip install Pillow
python3 tools/pixelart/build.py
```

Open [`preview.html`](preview.html) to browse the set; every block is shown
tiled 2×2 so you can judge the seams.

---

## What makes these blocks and not icons

Each sprite fills its whole 32×32 cell and tiles edge-to-edge, and carries a
**chunky bevel plus a dark seam**: lit along the top-left, shaded along the
bottom-right, wrapped in a darker rim. That's the detail that lets a wall of
forty blocks still read as forty blocks instead of one noisy surface — and the
builder enforces it, rejecting any tile whose border doesn't read darker than
the surface just inside it.

Rendering uses seven tonal stops rather than the usual five, with deep crevice
darks (`DEEP`) and wet speculars (`SPEC`) either side of shadow/base/light.
That's where the glossy, moulded look comes from: mortar sinks into brick, ore
nuggets sit *in* their rock, and glass, ice, honey and slime catch a highlight.

## The set

| Category | Count | Blocks |
| --- | --- | --- |
| **Ground** | 16 | Dirt, Grass, Cave Rock, Bedrock, Sand, Gravel, Snow, Clay, Mud, Farmland, Red Sand, Ash, Limestone, Granite, Basalt, Permafrost |
| **Ore** | 11 | Coal, Iron, Gold, Diamond, Ruby, Emerald, Copper, Silver, Amethyst, Topaz, Crystal veins |
| **Built** | 26 | Brick Wall, Stone Brick, Sandstone Brick, Wood Plank, Log, Marble, Checker, Metal Plate, Glass, Neon, Cobblestone, Roof Shingle, Iron Bars, Wooden Fence, Ladder, Window, Mosaic, Concrete, Road, Steel Girder, Rusty Metal, Crate, Gold/Diamond/Emerald/Bone Block |
| **Nature** | 13 | Leaves, Bamboo, Cactus, Mushroom, Vine, Hay Bale, Tall Grass, Flower Bed, Pine Leaves, Coral, Kelp, Pumpkin, Sponge |
| **Liquid** | 9 | Lava, Water, Ice, Slime, Cloud, Acid, Honey, Quicksand, Magma Rock |
| **Special** | 11 | Obsidian, Crystal, Magic, Portal, Candy, Spikes, Void, Rainbow, Circuit, Web, Chocolate |
| **Background** | 8 | Cave, Wood, Brick, Sky, Stone, Dungeon, Night Sky, Sunset |

Backgrounds are deliberately darker and recessed — inverted bevel, muted tones
— so they sit *behind* the player instead of competing with solid blocks.

## How it stays consistent

Blocks are drawn against palette *ramps*, never raw RGB. Each ramp is generated
from one base colour by fixed maths, so across all 94 tiles:

- every shadow cools toward the same indigo `#1E1636`;
- every highlight warms toward the same cream `#FFF6DB`;
- one key light from the top-left, applied by the same code path;
- every seam is a darkened tint of its own material, never flat black.

Surface texture comes from a seeded LCG rather than `random`, so a rebuild is
byte-identical. See [`palette.png`](palette.png) for all 78 ramps × 7 stops.

The builder validates before shipping — off-palette colours, semi-transparent
pixels, full cell coverage, enough tones to read as a material, and a seam that
survives tiling. `validation: clean` means all 94 passed.

## Using it in Roblox

**Blocks in the world.** Use the PNG from `icons/32/<category>/` as a `Texture`
(not a `Decal`) with `StudsPerTileU`/`StudsPerTileV` set to your block size, so
one tile maps to one block and the pattern repeats correctly across a wall.

**Blocks in UI** (hotbar, build menu, shop). Upload `sheets/atlas.png`
(512×192, 16 columns), put the returned asset id in `PixelAssets.lua`, and drop
that in as a ModuleScript:

```lua
local PixelAssets = require(ReplicatedStorage.PixelAssets)

PixelAssets.Apply(slotButton, "blk_ruby_vein")

for _, key in PixelAssets.List("ground") do
    print(PixelAssets.Icons[key].Label)   -- "Dirt", "Grass Block", ...
end
```

`Apply` sets `ImageRectOffset`/`ImageRectSize` from the atlas and forces
`ResamplerMode.Pixelated` — without that last part Roblox smooths the art and
the pixels turn to mush.

512×512 nearest-neighbour versions of every block live in `icons/512/` for
store art, thumbnails and marketing. `manifest.json` lists every block with its
category and atlas rect.

## Originality

All artwork is original, authored as code in this repository. It takes
*inspiration* from the readability and charm of games like Growtopia, Terraria
and Starbound — chunky bevelled tiles, saturated colour, friendly shapes —
without reproducing any of their assets, sprites or specific designs. Safe to
ship commercially.
