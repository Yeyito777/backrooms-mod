# Level 1 build-out

Owner Dec 8 2026: record Level 0, write the foundation (`../FOUNDATION.md`), then build Level 1 out to it. The
feature list below is the plan the lanes build to. Lanes may rename, swap or cut a feature if a better one turns up,
as long as the counts in the foundation are still met; record the change here.

## Where Level 1 stands (Dec 8, before this round)

| Foundation part | Level 1 had | Short by |
|---|---|---|
| Regions | 0 (3 district kinds: open, racks, cages) | 5-6 |
| Sub-biome | 0 | 1 |
| Space shapes | 1 (flat floor, ceiling 9) | 6 |
| Landmarks / places | 0 / 0 (landing and freight lift are structure, not places) | 6 / 10 |
| Tiered features | ~12 untiered | ~25, plus a census |
| Creatures | 1 (Burnout, uncommon) | 6 |
| Level items | 0 (uses fuse) | 8 |
| Loot tables | 5 | 1 |
| Recipes | 0 | 8 |
| Exits | 1 (freight lift) | 3 |
| Notes | 3 | 7 |
| Ambience | hum loop | distant-sound layer, region loops |

Kept as they are: 48-block power districts, 4 x 4 sectors with a lit landing and a freight lift, breaker boxes and
fuses, sanity draining only in the dark, the Burnout.

## Identity

A dark warehouse that goes on forever. **Verb: power** (fuses into breakers, light the districts). **Pressure: the
dark** (sanity drains only there, creatures live there). The light you make is the safety you spend fuses on.

## Generation

**Regions** (jittered ~240-block cells, about 5 x 5 districts; the arrival sector's region is Loading):

| Region | Look | Plays as |
|---|---|---|
| Loading | today's Level 1: docks, roll-up doors, pallets, racks, cages | the baseline |
| Cold Storage | frosted concrete, strip curtains, freezer rooms, fog breath | cold: warmth drains (`Warmth.setAmbient`), food loot |
| Drainage | ankle water over sunk concrete, dripping pipes, floor drains | loud footsteps, slow, sumps (a rare exit) |
| Machine Hall | generators, conveyor runs, catwalks overhead | rich in fuses and parts, the most dangerous |
| Parking | low 4-high concrete decks, painted bays, ramps between decks | tight and wide at once, different heights |
| Mezzanine Offices | site offices up on steel mezzanines with stairs, windows over the floor | high ground, medical and notes loot |

**Sub-biome (epic): the container yard**: a high-bay patch where shipping containers stack two and three high in a
maze, some open, a few lit inside.

**Space shapes (6+)**: catwalks and mezzanines over the floor (stairs and ladders up), loading ramps down to a sunk
dock, sumps and pits, high bays (ceiling 16+), low service corridors (ceiling 4) between districts, container walls,
long racked aisles with one way through.

**As built (world lane, Dec 8)**: `world/Level1Layout` (regions, shapes, heights, yards), `world/Level1Regions`
(region and shape furnishing), `block/level1/Level1WorldBlocks` (18 shell blocks, `tools/level1world/gen.py`), map
`tools/level1map` (picture, or `stats` for region shares, shape counts and yard spacing).

- Regions: the six above. Loading takes ~28% of the area (it also rings every landing), the other five 10-18% each.
  Cold Storage runs to -4 C deep inside (`Level1Layout.warmth`, Loading 14 C), with frosted floor patches, strip
  curtains in its doorways and freezer rooms in place of cages. Drainage has ankle water in patches, channels and drip
  pipes. Machine Hall has machine casings with lit panels across its open floors.
- Space shapes (9, plus corridors): plain floor; high bay (ceiling 17); catwalks (steel decks at y 8 with stairs up,
  Machine Hall); mezzanine (a steel deck at y 5 along one side, site offices on it with doors and windows over the
  floor, Offices); sunk dock (ramp down to a well at -3 against a walled edge); parking deck (ceiling 5, split level:
  a lower deck at -4 with ramps, painted bays); wet floor (Drainage: water, a channel with bridges); racked aisles
  (rows of racks with one 3-wide gap each); container yard. Service corridors: 0.45 of walled edges in Parking and
  Machine Hall and 0.2 elsewhere become two walls with a 3-wide corridor between them, ceiling 5, doors into both
  districts.
- Container yard (epic): 2 x 2 districts, one per 7 x 7-district cell (85% try, never by a landing or a lift); rows
  of containers 1-3 high, some open, a few lit inside. Map census over 8 seeds at 2048 x 2048: 132 yards, one per
  512 blocks (seeds 440-582). The Shipment's slot (`shipmentSlot`) is an empty spot in a yard 450-1100 out.
- Changed from the plan: no ladders (stairs only, they walk better for mobs too); "sumps and pits" are the sunk dock's
  well and Drainage's channels (the sump exit is places'); Machine Hall's conveyors are things' sorting line, the hall
  has machines and catwalks instead.

**Details and furnishings** (aim at the tiers; the census decides): Common: oil stains, cardboard heaps, hanging
chains, pallets, floor drains, puddles. Uncommon: dead forklift, pallet jack, fire-extinguisher cabinet, swinging
lamp, conveyor segment, site trailer, scissor lift, locked tool cage. Rare: vending machine (powered: gives
drinks), first-aid station, security booth, portable generator, truck trailer at a dock, sorting line.
Built and measured: `THINGS.md` (the swinging lamp and dock trailers cut, the sorting line went to places).

**Landmarks and places (10+)**:

| Tier | Place | What |
|---|---|---|
| Rare | Floor drain sump | a grated sump in Drainage; pried open with a crowbar it drops you to Level 2 (rare exit) |
| Rare | Lit district | a district someone left powered |
| Epic | Container yard | the sub-biome |
| Epic | Break room | a lit room with a radio playing, a fridge, chairs, a note |
| Epic | Collapsed aisle | racks fallen like dominoes into a tunnel you crawl through |
| Epic | Camp in a trailer | a site trailer someone lived in, boarded, supplies |
| Epic | Sorting line | a conveyor still running in the dark, carrying things past |
| Epic | Overflow | a district stacked to the ceiling with pallets, paths cut through |
| Legendary | Control room | a raised office with the sector's master panel: one throw lights every district in the sector (legendary exit: the express lift under it) |
| Mythical | Dispatch bay | once per world: a loading dock with a truck backed in, engine idling, daylight under the trailer door; climb in and you get out (an ending) |

## Creatures (7 with the Burnout)

| Tier | Creature | Hides in | Role |
|---|---|---|---|
| Common | Stowaways (were "Strays": vanilla has a Stray) | pallet stacks and box heaps | small box-crab things that scatter from light; harmless; nest only in districts nobody has walked (`Level1Visits`) |
| Uncommon | Burnout (exists) | the dark | stalks the dark, burns out in light |
| Uncommon | Shelf crawler | the tops of racks | long-limbed, drops on you in aisles; the shelves rattle first |
| Rare | Hauler | the breaker boxes | pulls fuses and carries them off; districts you lit go dark behind you; kill it for the fuses |
| Epic | Linesman | the cables in the ceiling | walks the power lines; lamps pop row by row toward you as it passes, killing the district |
| Legendary | Night Watchman | a patrol route | carries a lantern; its light finds you and things come; drops the Watchman's Lantern |
| Mythical | the Shipment | a sealed container in the yard | once per world; the lane designs it; drops a mythical item |

Each lane may redesign its creature inside the role; keep the tie to light, power or the warehouse.

## Items (8+ of Level 1's own)

| Tier | Item | Does |
|---|---|---|
| Common | wire spool | crafting: jumper cables, alarms, repairs |
| Common | work gloves | handle sparking breakers without a shock |
| Common | road flare | a bright red light that burns 60 s, thrown or held; Burnouts back off |
| Uncommon | work light | a placeable battery lamp, a small lit circle for a few minutes |
| Uncommon | multimeter | held at a breaker: how many fuses it needs and whether it's sound |
| Rare | jumper cables | bridge a lit district's breaker to a dark neighbour's: powers it without fuses while connected |
| Rare | bolt cutters | open locked tool cages and chain-link |
| Epic | master fuse | fills any breaker on its own |
| Legendary | Watchman's Lantern | Night Watchman drop: a light that never runs out |
| Mythical | Shipment drop | the lane decides |

Loot: a sixth table (tool cage) and the rest re-themed per region. Recipes: `recipe/level_1`, 8+.

## Mechanics

- Exits: freight lift (common), floor drain sump (rare), control room's express lift (legendary), dispatch bay
  (mythical, an ending). All in `world/LevelExits` and the Level tab.
- Fixtures: vending machines, swinging lamps, forklift horn, conveyor you can ride, tool cages, site-office doors.
- Ambience: distant sounds a minute apart (shutters rattling, a forklift reversing far off, pallets falling, a
  breaker clunking, chains, drips, something on the racks), biased by region and sanity; region loops for Cold
  Storage, Drainage, Machine Hall.
- Notes: 10+, hinting at each exit, in story order.
- Play-through: arrival to lift in 15-25 min, measured by scripted first-timers (PLAYTHROUGH.md).

## Lanes

| Lane | Owns |
|---|---|
| world | regions, sub-biome, space shapes, `Level1Layout`/`Level1Regions`/generator heights, map tool, `Level1Spawner` groundwork |
| places | landmarks, `Place` entries for level_1, census tool, exits (sump, control room, dispatch bay), `WORLD.md` Level 1 section |
| things | details and furnishings, level items and their behaviour, loot tables, recipes, fixtures |
| sound | ambience layer, region loops, notes, the play-through: arrival to lift in 15-25 min, tuning |
| creatures A | Stowaways, Shelf crawler |
| creatures B | Hauler, Linesman |
| creatures C | Night Watchman, the Shipment |
