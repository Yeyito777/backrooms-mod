# Level 2, "Pipe Dreams"

Long, narrow, hot maintenance tunnels. One verb, plumbing; one way out, the boiler room and its Key to the Exit.

## How it plays
1. You step off Level 1's freight lift at a landing at the edge of a sector. The crate there always holds a valve key,
   two pipe patches, water and a note. The rumble ahead comes from the boiler room's direction.
2. Following the rumble brings you to the boiler room's door: a heavy plate with a red / yellow / blue band, two gauge
   panels beside it. Some needles are down. The door lifts only when all three are full.
3. Three coloured pipes leave the boiler room's other walls, thick at first. Each runs along the ceilings, through
   long tunnels and turns, back to its own valve wheel in a small room deep in the sector. Following a pipe is the
   puzzle: other tunnels carry grey dead pipe or none.
4. A live line is dangerous: its cracked joints hiss for a second, then a curtain of steam fills the tunnel for three
   (burns, never a one-shot), then rest for two. Time it, turn the line dead at its wheel, or patch the joint for good.
   A live line also lifts the pressure door of its stash room (patches, water, medicine).
5. Turning the dead lines live means walking back past their now-jetting joints. With all three full, the boiler
   room's door lifts and the key cage's latch blows. Take the key; the iron door with the exit sign in the far wall
   is right there.
6. The tunnels change around you. Past the Mains at the landing the sector may be Steam galleries (wide, tall,
   hazy, more cracked joints and the hottest air), Old brick (arched brick sewers, setts, gas lamps, low crawlspaces
   you crouch through), Flooded sumps (wading water with deep holes and channels; slow, cool, dripping), Furnace works
   (soot, ember vents, falling ash) or Cold mains (rime on the walls, icicles, your breath showing; 14 C, the place to rest from the heat). Regions
   blend over ~24 blocks, so one bleeds into the next.
7. Shapes break the long straight tunnels: pump pits crossed on grating catwalks over black water, pipe-hops,
   dead-end alcoves, ladder shafts down to a lower run under the floor (another way round, and a hiding place), and
   now and then the manifold: a hall 16 high where pipes cross at every height, with a deck and ladders.
8. Something lives in the live lines: the Knocker, a scalded eel. It knocks along the pipe overhead after you and
   bites out of open cracked joints (a hiss and its head out first, then the strike). Shut its line and it can't move;
   patch a joint and it can't get out there (`design/creatures/knocker/NOTES.md`).

## Pieces
- Layout: `world/Level2Layout` (sectors, the tree of tunnels, lines carved first so they never share a tunnel,
  leaks, stash rooms, bulbs, crates), `world/Level2Boiler` (the room, built in a frame with the door west and turned
  to the sector's door side), `world/Level2ChunkGenerator`.
- Regions and shapes: `Level2Layout.region/warmth/shape/edgeShape/floorY/ceilingY/waterTop/manifold/freeNode` (pure,
  both sides), decided per sector in `world/Level2Shapes`; blocks `block/level2/Level2WorldBlocks` from
  `tools/level2world/gen.py`; haze, ash and drips `client/level/Level2Haze`. Lines stay at y 4 everywhere, so every
  shape keeps the puzzle: a pipe never goes into a crawlspace, pit or lower run. Headless `Level2WorldTests`
  (every valve, door, manifold and pit reachable from the arrival on foot with doors shut; heights, water kept in)
  and QA `level2regions` / `level2shapes`. Map tool `tools/level2map` draws regions and shapes and prints counts.
- Spawns: `entity/Level2Spawner` (a rule per creature: cap, period, radius, grace after arrival, region by position).
- Steam: `world/Level2Pressure` (line state per sector saved with the world; pressure steps every 0.5 s; joints, doors,
  gauges, valves and the cage follow near players; the directional rumble).
- Dressing: service pipes on most tunnel walls, mid wall and under the ceiling (`Level2Layout.service`,
  `WallPipesBlock`): iron pairs, canvas-lagged mains, copper conduit bundles and rusted mains with brackets, end caps,
  small dials and a weeping joint here and there. Never painted, so the three coloured lines still stand out.
- Blocks: `block/level2` (shell, steam pipes in four paints and two sizes joined like chorus plants, cracked joint,
  valve wheel, gauge panel, pressure door cells, caged bulb, red lamp, boiler shell, firebox, key cage, lift gate).
- Assets by script: `tools/level2blocks/gen.py` (cube-checked), `tools/level2sounds/gen.py`, `tools/level2loot/gen.py`.
- Things (details, furnishings, fixtures, Level 2's items, the trade-offs they carry, the census): `THINGS.md`.
- QA: `BACKROOMS_QA=level2` (gametest `Level2Qa`, ending with `KnockerQa`); `BACKROOMS_QA=knocker` runs only the Knocker.
- Sound: distant sounds and region loops `client/sound/Level2Ambience` + `tools/level2ambience/gen.py` (QA
  `BACKROOMS_QA=level2ambience`). The ambient taps are quick clusters only, so the creatures that tap keep their own
  rhythm: the Knocker's knocks come on along the pipe, the Plumber taps in pairs, the Stoker in a slow even beat, the
  Boilerman's heartbeat is a double thump; nothing ambient inhales (the Bellows) or comes at you gurgling (the Undertow).
- Notes: 15 (`Codex.NOTES_BY_LEVEL` level_2), handed out in story order; the first lies on the landing's floor
  (`Level2ChunkGenerator.arrivalNote`), the landing crate holds the second.
