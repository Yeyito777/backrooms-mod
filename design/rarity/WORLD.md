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

## Level 1 (Dec 8 2026 census)

Measured by `tools/level1census` (8 seeds, 8192 x 8192 each; every prop kind as connected patches, plus places).
The warehouse's own fabric (lamps, racks, pallets, cages, doorways, breakers) is common to uncommon; each sector's
landing and freight lift are guaranteed (one per 192). Since the space shapes landed only about 29% of districts
are plain (one per 57 is not), and district-sized landmarks only go in plain ones: their chances were raised about
4x to keep the tiers (re-tuned Dec 8 with `Level1Census sites`).

**Rare**
- Sump 145 (Drainage districts, often in its ankle water): a 3x3 steel grate in a hazard-painted floor, puddles round it, water gurgling far
  down. A crowbar pries the grate off; drop in and the water takes you to Level 2. An exit.
- Lit district 149: a district whose lamps were on when the world was made (not a landing).

**Epic**
- Break room 484: a concrete room in a corner of a district with its own light on, windows glowing in the dark.
  Fridge (Level 0's), a table with a radio playing to nobody and a note, chairs, a box of empties. Clear floor before
  its door; it never faces the district's edge.
- Collapsed aisle 499: three pairs of rack rows gone over like dominoes against the next pair, goods spilled at their
  feet; the way through is underneath, two high.
- Overflow 572: a whole district stacked to near the ceiling with goods in a maze of two-wide paths (a few loops),
  a plaza round the breaker pillar.
- Trailer camp 487: a site trailer somebody lived in, windows boarded but the one by the door, a work light left on
  inside, a bedroll, a desk and two crates of camp supplies; a chalk cross by the door, a crate and a heap outside.
- Sorting line 538 (mostly the Machine hall): a 39-long conveyor that runs whatever the district's power. A crate feeds
  it every few seconds while someone is near (boxes and scrap, now and then tape, a battery or a fuse), the sorter at
  its far end takes what rides off it.
- Container yard, about one per 512: the world lane's sub-biome (2x2 districts of stacked containers).

**Legendary**
- Control room 1106 (one in a sector at most, about one sector in five): an office up on steel legs with a band of windows,
  steel stairs to its door. Inside, the master panel: with the district powered, one throw lights all sixteen
  districts of the sector. Under the deck, between the legs, the express lift: it runs once the panel is thrown, and
  only goes down (to Level 2). An exit.

**Mythical**
- Dispatch bay, once per world, 1000-1400 blocks from the origin: a loading dock with one door rolled up and a truck
  backed up to it, engine idling, daylight coming in at its side; the other doors shut. Climb deep into the trailer
  and you get out: the same ending as the Key to the Exit.

### How they generate (`world/Level1Landmarks`, blocks in `Level1LandmarkBlocks`)

- At most one landmark per district, only in plain districts, never in a landing or lift district or the four
  districts beside a landing. Each district rolls once against the kinds' chances; neighbours that both roll one
  keep the higher priority (the control room wins). Control rooms: one candidate district per sector.
- Sumps are their own layer: Drainage districts, 80%, in the first flat 7x7 pillar cell from a rolled start (any
  floor height, five clear above, not in a yard); they don't need a plain district.
- Dispatch bay: placed once, searching a ring 1000-1400 out for a plain district.
- Landmarks own their footprint from the floor to the ceiling (`landmarks().covers(x, z)`: other generators skip it).
- Exits: `world/LevelExits`, the compass (`Level1ExitFinder`), the Level tab (`KnownExits`: seen within 10-16 blocks).
- Tests: `Level1PlacesTests` (headless); pictures and the three exits walked: `scripts/qa level1places`.

## Level 2 (Dec 9 2026 census, with the space shapes and the manifold)

Measured by `tools/level2census` (`sites`, 4 seeds, 4096 x 4096 each). The tunnels' own fabric (pipes, valves,
gauge panels, bulbs, crates, gratings) is common to uncommon; each 128-block sector's boiler room and landing are
guaranteed (one per 128). Landmarks only take whole free nodes (8 x 8: plain, no line on or out of it, nothing of the
world lane's in the column or the runs out of it); with the shapes in, one node in 17 is free, a third of before, and
the odds at the top of `Level2Landmarks` were raised about 1.3-3x to keep the tiers (`Level2Census sites`). The
manifold is the world lane's sub-biome; its Place is here.

**Rare**
- Pump room 139 (Mains, Furnace works): a low concrete room, two rows of three pumps humming either side of a sump
  under grating. Now and then every pump in the room stops at once for half a minute and the level comes in.
- Flooded junction 155 (Flooded sumps): a crossing of three or more tunnels around a deep square pool, a dead grey
  line overhead.

**Epic**
- Storm drain outfall 246 (Flooded sumps, Old brick): a dead end whose floor slopes down into black water, lined with
  culvert. Under the wall a flooded passage, then a culvert running out to iron bars with daylight past them; the bars
  are rusted through low in the middle. Swim through and you are out (`Run.escape`). An exit. Only dead ends
  with two free nodes past them take one, so it stays epic however high its odds.
- Furnace 302 (Furnace works): a firebrick mass faced in riveted cast iron, two fire doors still glowing over their ash
  doors, a dial between them pinned high, its stack up into a taller roof, ash raked out before it and coal heaped in
  a corner and trodden out toward it. Nobody here; somebody keeps it lit.
- Collapsed tunnel 336: a tunnel run choked with rubble to the roof, a one-wide, two-high way wandering through it.
  Dust sifts down from the rubble over the way; now and then, out of sight, it settles.
- Cistern 338 (Old brick): a brick chamber 14 high with a rim walkway and four pillars standing in deep water. Now and
  then one heavy splash out over the water, behind you.
- Locker room 334 (Mains, Furnace works): tiled, lockers down both long walls (55% hold something), a bench, the
  showers. A locker you left shut is open when you look back, or the one you opened is shut.
- Gauge hall 373 (Cold mains): a long wall of dials, three of them live (one per line of the sector, needles on its
  pressure), the rest dead lines, a watchman's desk facing them. The dead dials don't read the same twice.

**Legendary**
- Overseer's office 861 (one in about seven sectors): a tiled office with windows either side of a narrow door, a
  desk with its lamp on, the chair pushed back, filing cabinets. On the back wall the master valve with the three
  lines going up from it: turned, it sets every line of the sector live, so its boiler room's door lifts and the key
  cage opens as if the plumbing were done. It won't turn back. An exit (the boiler room's).

**Mythical**
- Surface hatch, once per world, 1000-1400 blocks out (1015-1183 in the census seeds): a node with a culvert-lined shaft going up 25 blocks, a steel
  ladder to the top, daylight falling down it and wind far up. Climb to the top and you're out.

### How they generate (`world/Level2Landmarks`, blocks in `Level2LandmarkBlocks`)

- Per sector, by kind (rarest first), a number of attempts from its odds; each picks a rectangle of whole free inner
  nodes (no landmark touching another, three nodes clear of the landing) passing its region's weight. Pump rooms,
  cisterns and furnaces are 2x2 nodes, locker rooms and offices 2x1, gauge halls 3x1, collapsed tunnels 2-3x1,
  junctions and the hatch 1x1. Junctions need three tunnels in, collapsed tunnels two, the rest one.
- Outfalls start from a dead end (one tunnel in) and run on two nodes past it, rebuilt only below the subfloor.
- A landmark owns its full column; every tunnel reaching its edge gets a three-wide doorway, so connectivity only grows.
- Things that change unseen (lockers, dead dials) only change with no player within 3 or facing them (`Level2Places`).
- Exits: `world/LevelExits`, the compass (`Level2ExitFinder`), the Level tab (`KnownExits`: the culvert seen within 10,
  the master valve 12, the hatch's ladder 14).
- Tests: `Level2PlacesTests` (headless); pictures and the three exits walked: `scripts/qa level2places`.
