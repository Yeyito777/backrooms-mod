# World rarity

Owner Dec 8 2026: OK on the scheme below; "give epic more care", add what's needed (new sub-biomes too) and a mythical.

## Words

- **Feature**: anything the generator places, at four scales: **regions** (biome-sized: Plain, Office, Storage, Flooded,
  Dead, Old), **landmarks** (one-off set pieces, `world/Level0Landmarks`), **rooms** (how a room is furnished or shaped)
  and **details** (single fixtures). A sub-biome patch (the pillar field) counts as a landmark-scale feature.
- **Tiers**: the six item tiers (Common .. Mythical, `item/LootRarity`), set by how far apart a feature generates:
  one per N blocks, N = sqrt(area / count), measured by `tools/level0census` (8 seeds, 2048 x 2048 each).

| Tier | One per N blocks |
|---|---|
| Common | under 24 |
| Uncommon | 24-64 |
| Rare | 64-160 |
| Epic | 160-640 |
| Legendary | 640-1280 |
| Mythical | over 1280, or once per world |

- In code and talk: "a rare room", "a legendary landmark". To players (the Codex), places get the creatures' sightings
  words (Often seen .. One account), never loot names or colours (owner: those read as "a good find").
- Untiered: regions (areas, not finds) and guaranteed features (the starter workbench, the note by the spawn, the
  stairwell always placed 400-700 out).
- Codex-worthy places and their tiers: `world/Place.java`.

## Level 0 (Dec 8 2026 census)

**Common**: fallen ceiling tile 8, air vent 10, wall outlet 13, leaking tile 20 (flooded), office carpet room 21.

**Uncommon**: room of boxes 25, of crates 25, filing cabinets 28, office corner 33, barricaded doorway 35, missing
ceiling tile (Dangler) 40, chain-link 45, fake doorway 49, cubicle farm 51, exit sign over a doorway 51, wet floor
sign 54, sawhorses 55.

**Rare**: mini fridge 70, locked door 77, lone light in the dark 80, loose note 81, stray window 86, break room 90,
exit door (locked, signed) 91, tall hall 92, workshop 123, thin wall 130, long corridor 140, standing water 140.

**Epic**
- Windowed room 175: a room with no way in, seen through interior windows.
- Camp 326 (new): a small room someone holed up in. Every way in is boarded but one, the lights are out but a table lamp
  on a crate in the far corner, a box of medical supplies, a bedroll, a note, chalk crosses. Crate (supplies) and box
  (medical) are never empty.
- Stairs to nowhere 376 (new): a two-wide carpeted staircase standing free in a room, four steps up into the
  ceiling, the tile over the top step gone to the dark.
- Pillar field 455 (new sub-biome): a patch 36-52 blocks in radius where the walls between rooms fall away: level
  open carpet, a pillar at every old wall corner, the lights on (unless the region is Dead), now and then a lone chair.
- Hall of doors 579 (new): a stretch of long corridor, lit end to end, lined both sides with locked doors every four
  blocks; one has an exit sign over it (a keycard exit, listed with the level's exits).
- Audience (Chairs) 604, Sunken office (Flooded) 607, Lamp 625. The lamp was legendary (1159: it rarely found a hall
  big enough); it now looks further for one and takes raised halls.

**Legendary**: Walled-up room (Sealed) 697, Stairwell 928.

**Mythical**
- Reception (new), once per world, 1000-1400 blocks from the origin: the building's real front lobby, built whole
  over the maze. Polished tile under a ceiling 9 high with its lights on, the same yellow walls, pillars, a reception
  desk (lit computer, lamp, chair), waiting chairs, dead potted plants, closed lift doors; at the front a glass wall
  with double doors under an exit sign and nothing but daylight beyond. Through the front doors you get out: the
  same ending as the Key to the Exit (`block/level0/FrontDoorBlock`).

## How they generate

- Landmarks: one per 256-block cell (95% of cells try). Epic set pieces (camp, stairs, hall of doors): one per
  128-block cell (62% try), never touching a landmark or the reception. Reception: placed once, before anything else.
- Pillar fields: one per 384-block cell (60%), well inside it, none within 220 of the origin (`Level0Layout.pillarField`).
- Tests: `WorldRarityTests` (headless); pictures: `scripts/qa landmarks`. Map: `tools/level0map` (new kinds outlined,
  fields mint).
