# Level 2 build-out

Owner Dec 8 2026: after Level 1, "fully build out level 2" to the foundation (`../FOUNDATION.md`). The feature list
below is the plan the lanes build to; lanes may swap a feature for a better one if the foundation's counts still hold.

## Where Level 2 stands (Dec 8, before this round)

| Foundation part | Level 2 had | Short by |
|---|---|---|
| Regions | 0 (one tunnel style, 128-block sectors around a boiler room) | 5-6 |
| Sub-biome | 0 | 1 |
| Space shapes | 2 (3x3 tunnels, the boiler room) | 5 |
| Landmarks / places | 0 / 0 (boiler room and stash rooms are structure) | 6 / 10 |
| Tiered features | ~8 untiered | ~30, plus a census |
| Creatures | 1 (Knocker, uncommon) | 6 |
| Level items | 2 (valve key, pipe patch) | 6 |
| Loot tables | 4 | 2 |
| Recipes | 2 | 6 |
| Exits | 1 (boiler key, an ending) | 3 |
| Notes | 4 | 6 |
| Ambience | rumble, hum | distant-sound layer, region loops |

Kept as they are: sectors with a boiler room, three steam lines, valve wheels, cracked joints, pressure doors, the
key cage, the Knocker, 34 C air and double thirst.

## Identity

Hot, narrow maintenance tunnels. **Verb: plumbing** (route steam with valves, seal leaks). **Pressure: heat**
(thirst, burns). Level 2 is the last level for now, so every exit on its ladder leaves the Backrooms; the rarer ones
skip more of the boiler puzzle.

## Generation

**Regions** (jittered ~256-block cells, about 2 x 2 sectors; the arrival's region is Mains):

| Region | Look | Plays as |
|---|---|---|
| Mains | today's Level 2 | the baseline |
| Steam galleries | wider, taller tunnels, many live joints, white haze | hottest, most steam |
| Old brick | arched Victorian brick sewers, gas lamps | darker, damp, older pipes |
| Flooded sumps | tunnels in waist-deep water, pumps, drains | cool but slow, breath, drowning |
| Furnace works | coal bunkers, red firelight, soot | hot, lit, loud |
| Cold mains | condensation, chilled water pipes, frost on valves | relief from heat, a place to rest |

**Sub-biome (epic): the manifold**: a tall hall where hundreds of pipes cross at every height, walked by catwalks.

**Space shapes (6+)**: crawlspaces 2 high (crouch), vertical shafts with ladders between two tunnel levels, catwalks
over pump pits, pipe-hops over a gap, wide galleries, arched brick runs, dead-end alcoves.

**Details** (the census sets the tiers): Common: weeping joints, drain grates, gauges, puddles, soot, rags. Uncommon:
pump, junction box, ladder hatch, workers' lockers, coal heap, fallen pipe section. Rare: tool crib, pressure
relief valve venting, flooded junction, shower block, lift-out manhole. (As built, with the census: `THINGS.md`;
furnishings sit in dead ends and junction bays since the layout has no plain rooms.)

**Places (10+)**: Rare: pump room, flooded junction. Epic: the manifold, workers' locker room, gauge hall (a wall of
dials, one per line in the sector), cistern, collapsed tunnel, the furnace. Legendary: overseer's office (its master
valve sets every line in the sector live and opens the boiler room: a legendary exit). Mythical: the surface hatch,
once per world: a ladder up a shaft into daylight, out (an ending).

**As built (world lane, Dec 9).** All six regions and the manifold, and seven shapes: galleries (5 wide, 7 high),
crawlspaces (1.5 high, mostly Old brick and Cold mains), pipe-hops, alcoves, pump pits with catwalks (mostly Sumps
and Furnace), ladder shafts to lower runs (y -6, one per ~130 blocks of tunnel), brick arches. Measured on 12 x 12
sectors, seeds 0-2: regions take ~10-37% each; one manifold per ~300 blocks (an epic's band); ~9% of tunnels
flooded. Changed: Old brick is arched but not round (an arch over a 3-wide tunnel reads better as raised centre and
stepped sides); sumps are 1 deep with 3-deep holes and channels, not waist-deep everywhere (wading everywhere was a
slog, the holes are where breath matters); the manifold's catwalks are one deck plus ladders, not a lattice (it keeps
the long sight line down the hall). Cut: pumps/drains as blocks (left to the places and things lanes).

## Exits (4)

Boiler room key (common, per sector; exists), storm-drain outfall at the end of a flooded tunnel (rare: swim through,
breath matters), overseer's master valve (legendary), surface hatch (mythical). All endings; all in
`world/LevelExits`, the compass and the Level tab.

## Creatures (7 with the Knocker)

| Tier | Creature | Role |
|---|---|---|
| Common | pipe snails (working name) | cling to warm pipes; harmless; their trails show which lines are live |
| Uncommon | Knocker (exists) | live lines |
| Uncommon | something in the flooded sumps | pulls you under; ties to breath |
| Rare | Stoker | tends the lines and turns valves back, undoing your routing |
| Epic | lane's design, about one per hour | tied to steam or pressure |
| Legendary | the Plumber (built: design/creatures/plumber/) | walks one line by touch, tapping; hears you under its line and comes along it; drops the Plumber's Wrench (turns a line from any of its pipe; the knock rings the line) |
| Mythical | the Boilerman (built: design/creatures/boilerman/), once per world | rooted in one boiler's firebox 450-900 out, a heartbeat under that boiler's rumble; breathes steam across its room; drops the Boilerman's Heart (rides a live line to its far end, leaving it dead) |

## Items (8+ of its own)

Common: pipe wrench (opens hatches, bolted panels), rag (wet, cools you), plumber's tape. Uncommon: pressure gauge
(reads a line from anywhere along it), heat suit. Rare: steam mask (walk through steam), portable valve handle.
Epic: master valve key. Legendary/mythical: creature drops.

## Mechanics

Fixtures (pumps that drain a flooded tunnel, ladders and hatches, lockers, relief valves), distant-sound layer
(knocks, clanks, water hammer, steam bursts, a far shovel), region loops, notes 10+ in story order hinting at every
exit, a play-through tuned to 15-25 min.

## Lanes

| Lane | Owns |
|---|---|
| world | regions, sub-biome, space shapes, `Level2Layout` heights, map tool; groundwork first: `Region`, per-column floor/ceiling, `Level2Spawner`, Place stubs |
| places | landmarks and every block they need, `Place` entries for level_2, `tools/level2census`, the three new exits, `WORLD.md` Level 2 section |
| things | details and furnishings, Level 2's items and their behaviour, loot tables, recipes, fixtures |
| sound | distant-sound layer, region loops, notes (10+), one time-boxed play-through check |
| creatures A | the common pipe creature, the sumps' uncommon |
| creatures B | Stoker (rare), the epic |
| creatures C | the legendary (Plumber), the mythical |

## Lessons from Level 1

- The world lane's groundwork push in its first ~45 minutes let everyone else build on it; do the same.
- A place owns the blocks it needs (Level 1's trailer camp and sorting line waited on another lane's blocks).
- Re-run the census once shapes land: shapes took plain districts away and dropped landmarks a tier.
- The play-through bot (`FirstTimer`, `scripts/test playthrough`) exists; Level 2 extends it, but tuning is capped
  at two short measurement runs. Level 1's lane spent 7 hours tuning its bot.
- Check that a creature's hit can actually kill through the health model (Level 1's Burnout couldn't until burns wept).
- Low ceilings: Level 2's tunnels are 3 high; size creatures for them.
