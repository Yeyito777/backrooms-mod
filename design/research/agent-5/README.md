# Backrooms: Level 1 ("Habitable Zone") block set

Fabric 26.3 mod, namespace `backrooms_l1`. `./gradlew build` builds the jar and runs the asset/logic tests.

| Block | What it is |
|---|---|
| `concrete_floor` | Warehouse slab. 4 textures (2 plain, cracked, oil/damp stain at 1 in 14 each) x random y rotation. |
| `concrete_wall` | Board-formed cast concrete. 4 textures (2 plain, form-tie holes, water streak at 1 in 14 each) x random y rotation. |
| `supply_crate` | Full-block pine crate (frame, boards, diagonal brace); `facing` puts the stencilled "this way up" front toward the placer. Stacks as separate crates. |
| `caged_lamp` | Hangs under any block that holds a lantern. Enamelled shade, bulb in a wire guard. Bulb texture flickers on 3 irregular schedules picked per position; the block also dips its real light (`lit`: 14 -> 6) for 2-8 ticks every 6-60 s, sometimes twice in a row. |
| `metal_shelf` | Wall-mounted steel shelf (placed like a ladder, needs a full face behind it). `crates` 0-2: use a Supply Crate on it to shelve one, empty hand to take one back; shelved crates drop with it. |

- Textures: `tools/gen_textures.py`; models, blockstates, items, lang, loot tables, tags: `tools/gen_assets.py`.
- Java: `src/main/java/com/yeyito/backroomsl1/`. Test: `src/test/java/.../BackroomsL1AssetsTest.java`.
- Scenes (cube): `scenes/*.txt`; `scenes/warehouse.setblock.txt` is the warehouse scene as `/setblock ~X ~Y ~Z` lines.
- Renders: `renders/`.

## Check log

1. Textures vs `cube texture stats` (references: stone, smooth_stone, andesite, tuff, spruce_planks, iron_block, lantern). First concrete/steel/enamel were flat ("same" 0.53-0.75, contrast ~6) -> per-pixel shades + neighbour copying gives 1-3 px clumps; all 0 off-style.
2. Single-block renders: lamp shade read as a pagoda (2 px steps) -> 1 px steps; shelf brace pointed the wrong way -> angle sign; stencil arrows read as daggers/crosses -> classic 5 px pixel arrow.
3. `cube lint project`: shelf's second small crate had 13.3 px/block faces (uv 5 wide on a 6 deep face) -> made it a 5 px cube. Now 0/361 faces off 16 px/block, 0/20 textures off-style. The wire guard texture shows "same high" (thin wire on transparency, like iron bars): deliberate.
4. Lamp-lit warehouse (sky 0): two brackets per shelf made a run of shelves look like a ladder -> one centred 2 px bracket; emissive shade underside glowed like a white plate -> emission removed (block light still lights it).
5. Tiling: cube shows only the first random variant, so `scenes/tiling_variants.txt` places the variants by weight and rotation the way the game would. Floor still looked like gravel camo -> narrower shade distribution. No grid visible after that; stains/cracks/streaks scattered.
6. Flicker: `renders/10_lamp_flicker_frames.png` (ticks 50/98/103 + the `lit=false` dip model).
7. Game-side test (no game launch): bootstraps Minecraft, registers the blocks in the real registry, decodes every blockstate with `BlockStateModelDispatcher.CODEC` and instantiates it against each block's state definition (every state has a model), parses every model with `CuboidModel.fromStream`, resolves every parent/texture, checks animation frame indices, runs lamp ceiling support and shelf wall support on a fake world (incl. the unstable-bottom-centre tag), the shelf outline per facing, and the flicker schedule.

Not checkable without the game: inventory icons, sounds, particles, which random variant the game picks per position, the light-update cost of the flicker (one block update per change, a few per minute per lamp).
