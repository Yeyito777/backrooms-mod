# Level 0: what it has (Dec 8 2026)

A count of everything Level 0 ("The Lobby") holds, taken from the code on main (3b92592). It is the bar for every
other level; `FOUNDATION.md` turns it into a checklist. Rarity tiers are the items' six (Common .. Mythical); for world
features they come from spacing, one per N blocks (`design/rarity/WORLD.md`).

## 1. Generation

Everything is a pure function of the seed and the column (`world/Level0Layout`, `Level0Props`, `Level0Regions`,
`Level0Landmarks`), so it can be mapped (`tools/level0map`) and counted (`tools/level0census`) without the game.

**The shell.** Floor y=0, rooms 4 tall, drop ceiling with fluorescent lights at y=5; an irregular wall lattice with
doorways, pillared halls, wet carpet, dark patches. Shell blocks can't be broken in survival.

| Part | Count | What |
|---|---|---|
| Regions | 6 | ~192-block jittered cells: Plain, Office, Storage, Flooded, Dead, Old. Each biases blocks, props, lights and exits; they meet through a strip of plain Level 0. The spawn cell is Plain with an Old neighbour (nearest thin wall 50-150 out). |
| Sub-biome | 1 | Pillar field (epic): walls fall away to pillars over a 36-52 radius patch. |
| Room shapes | 8 | Raised floors (with pits and platforms), carpet steps between levels, tall halls 8-10 high, one-wide long corridors (32-100+ blocks), fake doorways, interior windows into sealed rooms, dark patches, pillared halls. |
| Room furnishings | 10 | Office corner, break room, cubicle farm, filing cabinet rows, workshop, rooms of boxes, of crates, chain-link fences, sawhorses, carpet (office) rooms. |
| Details | 15 | Fallen / leaking / missing ceiling tiles, vents, outlets, wet floor signs, standing water, peeling and worn wallpaper, barricaded doorways, locked doors, exit signs, lone lights in the dark, loose notes, mini fridges, stray windows. |
| Landmarks | 9 kinds | Audience (chairs), Lamp, Sunken office, Walled-up room, Stairwell, Camp, Stairs to nowhere, Hall of doors, Reception. At most one per 256-block cell; epic set pieces on their own 128 grid. |
| Codex places | 13 | `world/Place`: 2 rare, 8 epic, 2 legendary, 1 mythical, each with a picture. |
| Guaranteed | 3 | A note 2-3 blocks from where you wake, the starter workbench, a stairwell 400-700 out. |

**Tiered features (census, 8 seeds x 2048²): 40**

| Tier | One per N blocks | n | Features |
|---|---|---|---|
| Common | < 24 | 5 | fallen ceiling tile, air vent, outlet, leaking tile, office carpet room |
| Uncommon | 24-64 | 12 | boxes, crates, filing cabinets, office corner, barricaded doorway, missing ceiling tile, chain-link, fake doorway, cubicle farm, exit sign, wet floor sign, sawhorses |
| Rare | 64-160 | 12 | mini fridge, locked door, lone light, loose note, stray window, break room, exit door, tall hall, workshop, thin wall, long corridor, standing water |
| Epic | 160-640 | 8 | windowed room, camp, stairs to nowhere, pillar field, hall of doors, audience, sunken office, lamp |
| Legendary | 640-1280 | 2 | walled-up room, stairwell |
| Mythical | once per world | 1 | reception |

Blocks: 52 registered for Level 0 (shell, regions, props, landmarks), all made with cube.

## 2. Creatures: 7

Each hides in one of the level's own features. Spawns are rules in `entity/Level0Spawner` (try period, chance, cap
within 64 blocks); tiers in `Codex.CREATURE_RARITY`; the Codex words them as sightings, not loot.

| Tier | Creature | Hides in | Role | How often | Drops |
|---|---|---|---|---|---|
| Common | Hummer | the lights | harmless sign a light is near | a try every 4 s, up to 6 at a light | moth jelly 30% |
| Uncommon | Sop | soaked carpet | ambusher, a wet patch that rises | 50% every 20 s, cap 2 | cloth scraps, dirty water |
| Uncommon | Dangler | a missing ceiling tile | trap, arms reach down | only under missing tiles, cap 2 | ceiling tiles, rope, keycard 12% |
| Rare | Tenant | the wallpaper | stalker, moves only unseen | 35% a minute, cap 1 | wallpaper scraps, note |
| Epic | Lookalike | your own skin, down a long hall | mirror that follows if ignored | 5% a minute in Dead/Old regions | Noclip Compass |
| Legendary | Custodian | a night-shift route | follows a bleeder's blood trail | ~1 per 3-4 h past 200 blocks | Key Ring |
| Mythical | Vacancy | a whole room | the room seals and closes in | ~1 per 10 h past 400, once per world | Vacancy Heart |

One per tier, uncommon doubled. The rare tiers each hand out a matching-tier item.

## 3. Items and mechanics

**Items reachable on Level 0: 51 mod items** (loot, recipes, drops) plus vanilla paper, string, sticks, books, cobweb.
Most are general items any level can use; Level 0 has no items of its own beyond its blocks and the keycard.

| Tier | n | Items |
|---|---|---|
| Common | 26 | bottled/dirty water, empty bottle, empty can, canned food, energy bar, bandage, splint, tweezers, battery, glowstick, lighter, fluorescent tube, fuse, box cutter, duct tape, rope, pipe patch, cloth/wallpaper scrap, scrap metal, note, shiv, water filter, chalk, padded vest |
| Uncommon | 13 | almond water, energy drink, thermos, tourniquet, antiseptic, painkillers, suture kit, flashlight, crowbar, valve key, backpack, pipe club, peg leg |
| Rare | 8 | moth jelly, sedatives, adrenaline, blood bag, first aid kit, walkie-talkie, keycard, crafting backpack |
| Epic | 1 | noclip compass |
| Legendary | 2 | stopped clock, key ring |
| Mythical | 1 | vacancy heart |

Containers: 9 themed loot tables (cobwebs, junk, office, supplies, maintenance, medical, fridge, mini fridge,
workshop), some containers empty; 7 creature tables. Recipes: 19 in `recipe/level_0` + 6 general. Notes: 14.

**Mechanics (20)**

| Kind | Mechanic |
|---|---|
| Verb | Orient: map (Level tab, explored map), listen (ambience points at features). |
| Pressure | Sanity drains in 40 min in the light, 10 min in the dark; under half, sounds come closer and thin walls show. Thirst and hunger as everywhere. |
| Exits (5) | Thin wall (rare, walk through), keycard on an exit-signed locked door (rare), hall of doors' signed door (epic), stairwell down (legendary, one guaranteed 400-700 out), reception front doors (mythical, an ending). Key ring and Vacancy Heart open more. |
| Signposting | Thin walls warble and bleed at low sanity; exit signs; stairwell lamp; first note says THE WALLS GO SOFT; compass. |
| Light | Lights flicker, tubes die (more where decayed), spare tubes fix them; dead patches and Dead regions. |
| Fixtures | Office chairs seat you; outlets spark; vents breathe; wet carpet; standing water. |
| Tools | Crowbar pries barricades/crates, box cutter cardboard; both peel wallpaper. |
| Loot | Themed containers unpack on first open; scarce by design. |
| Crafting | Workbench (starter + craftable), makeshift weapons, barricades, can alarm, chalk marks, bedroll, water filter. |
| Ambience | Hum loop + one distant sound a minute (footsteps, doors, knocks, drips, vents) 16-40 blocks off, biased by area and sanity. |
| Codex | Items, creatures, places, notes found; progress across runs. |

## 4. Tests and tools

`scripts/qa level0, regions, shapes, landmarks, fixtures, ambience, places, creatures` and the headless
`WorldRarityTests`; map (`tools/level0map`), census (`tools/level0census`), loot generator (`tools/level0loot`),
sound generators (`tools/level0hum`, `tools/level0ambience`, `tools/fixturesounds`).
