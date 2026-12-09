# Backrooms

A Fabric mod for Minecraft 26.3 (Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, Java 25).

- `src/main` — common code (mod id `backrooms`, package `com.yeyito.backrooms`).
- `src/client` — client-only code (screens, HUD, rendering); Loom split source sets.
- `design/` — UI design: approved decisions in `design/README.md`, mockups, and the Python tools that render them.
  `design/research/` holds the earlier block and level modelling rounds.
- `docs/TESTING.md` — how to test: `scripts/qa` (in-game, `BACKROOMS_QA=` names below are its modes) and the headless tests.

## Levels

- Creative tabs: "Backrooms: General" (items for any level) and one per level ("Backrooms: Level 0", ...).
- **Level 0 ("The Lobby")** — dimension `backrooms:level_0`, where every new world starts (the world spawn is put
  there instead of the overworld; worlds created before this keep their old spawn). Generated column by column from
  the seed by `world/Level0Layout` (irregular wall lattice, doorways, pillared halls, wet carpet, dark patches with
  the lights out) and `world/Level0ChunkGenerator`; floor at y=0, 4 blocks of room, drop ceiling with fluorescent
  lights at y=5. Its blocks (design/research/agent-4's round-3 set) can't be broken in survival. Ambient loop: a
  synthesized fluorescent hum (`tools/level0hum/hum.py`).
  Distant sounds over it (client/sound/Level0Ambience, files from `tools/level0ambience/gen.py` with distance baked
  in): footsteps, a door shutting, a light dying, knocking, drips (likelier near wet carpet), creaks, vent rumble;
  one at a time, about one a minute, 16-40 blocks off behind walls; low sanity brings them sooner, closer, and more
  footsteps and knocking. `weights(level, pos)` is the hook for biasing kinds by area. QA: BACKROOMS_QA=ambience.
  Room shapes (heights per column: `Level0Layout.shape/floorY/ceilingY/topY/step`): raised floors (whole groups of
  rooms at y=1 from a slow field, some pits back at 0 inside them, the odd platform at 1 or 2), carpet steps (a carpet
  half slab) where floor levels meet, ceilings 4 above the floor around; rare tall halls 8-10 high (always pillared when
  10+ wide; doorways into them stay 4 high under wallpaper; storage most, offices least); long one-wide corridors that
  cut through everything for 32-100+ blocks; fake doorways with wall right behind them; interior windows (frame and
  glass, `backrooms:interior_window`) into sealed rooms (a room is only ever sealed if it has a window). Walls rise to
  the tallest open column beside them. `BACKROOMS_QA=shapes` finds and shoots each one near the spawn.
  Props (world/Level0Props, rare by design; blocks in block/level0, made with cube, scripts in tools/level0props/):
  office corners (filing cabinet, desk, CRT computer, chair, sometimes a mini fridge), break-room corners (office
  fridge, counter), crate piles, cardboard boxes, chain-link fences across
  rooms, sawhorses; doorways boarded up, with locked doors (exit sign over most) or a hanging exit sign; outlets, air
  vents, wet floor signs by soaked carpet, broken ceiling tiles with the pieces below, peeling wallpaper with crimson
  under it (bunched where a decay field is high). Containers get a themed loot table or none (world/Level0Loot: cobwebs,
  junk, office, supplies, maintenance spares, medical, fridge, mini fridge); tables are written by
  `tools/level0loot/gen.py` and unpack on first open. The Level 0 QA prints a loot census around the spawn.
  Landmarks (world/Level0Landmarks + Level0LandmarkBlocks; blocks in block/level0/Landmarks, art by
  `design/landmarks/src/art.py`): at most one per 256-block cell, none within 160 of the spawn. A room of office chairs
  all facing one wall; a dark hall (every light within 20 dead) with a table lamp on a desk; a stairwell that only goes
  down (the dimension reaches y -32 for it; six flights into the dark, the bottom takes you a level deeper; one is
  always 450-600 blocks out, others never nearer than 400); a flooded office sunk two blocks (murky water, drowned
  desks, floating papers); a walled-up room seen through a crack (a made bed, or a chair facing the crack, under the one
  light). Epic set pieces on a 128-block grid beside them: a boarded-up camp (lamp on a stocked crate, medical box,
  bedroll, note), stairs to nowhere (carpet steps into a hole in the ceiling), a hall of doors (a lit stretch of long
  corridor lined with locked doors, one a signed keycard exit). Pillar fields (`Level0Layout.pillarField`): patches
  where the walls fall away to pillars. The reception (mythical, once per world, 1000-1400 out): the front lobby,
  whose glass front doors are a way out of the Backrooms (FrontDoorBlock -> Run.escape). Tiers and rates:
  design/rarity/WORLD.md. `BACKROOMS_QA=landmarks` finds and shoots each and walks the stairwell down; headless
  checks in WorldRarityTests.
  Regions (`Level0Layout.region`, rules in world/Level0Regions, blocks in block/level0/Level0RegionBlocks, art by
  `tools/level0regions/gen.py`): jittered ~192-block cells, each PLAIN, OFFICE, STORAGE, FLOODED, DEAD or OLD; biases
  scale with `regionWeight` (0 on a border, 1 from ~18 blocks in), so regions meet through a strip of ordinary Level 0.
  The spawn's cell is PLAIN with its centre held near the origin; one of its four side neighbours is OLD, so the nearest
  thin wall is ~50-150 blocks out (checked over 22 seeds). OFFICE: grey office carpet, cubicle farms in big rooms
  (fabric `cubicle_partition`, 1.5 blocks tall, joins like a pane; desk, chair, often a computer per cubicle), filing
  cabinet rows, office corners. STORAGE: crates stacked 1-3 high along walls, chain-link cages with crates inside, box
  and crate heaps, crate stacks along corridors. FLOODED: nearly all floor soaked, ~40% under a film of standing water
  (`wet_carpet[standing=true]`), leaking ceiling tiles dripping, more wet floor signs, few props. DEAD: ~94% of lights
  out, the odd lone light (stutters constantly), more lit CRTs, few props. OLD: decay field lifted (peeling, one tile in
  seven broken, fallen pieces), `worn_wallpaper` with a rising-damp band above the baseboard, and most thin walls
  (elsewhere they are a quarter as likely). `BACKROOMS_QA=regions` shoots each region's nearest deep room and corridor
  plus close-ups.
  Top-down map of a seed without the game: `javac -d /tmp/l0
  src/main/java/com/yeyito/backrooms/world/{Level0Layout,Level0Props,Level0Regions,Level0Landmarks}.java
  tools/level0map/Level0Map.java && java -cp /tmp/l0 Level0Map SEED RADIUS SCALE out.png [CX CZ]` (regions tinted, thin
  walls red, landmarks outlined, heights shaded, tall halls violet, steps tan, lintels pink, windows cyan, fake doorways
  red); `Level0Map stats RADIUS SEED...` prints each seed's nearest thin wall and region shares.
  How often each feature generates (rooms, doorways, landmarks, patches; one per N blocks): `tools/level0census/Level0Census.java`
  (same javac line plus the jspecify jar; `java -cp /tmp/l0c Level0Census 1024 0 1 2 3 4 5 6 7`, about 3 minutes).
  Fixtures: office chairs seat you (an invisible `backrooms:seat` entity, sneak to stand); fluorescent lights flicker
  now and then (random tick starts a 1-in-80 flicker, 1-in-14 where the decay field is high or a dark patch is near, 1-in-4 in a
  dead region;
  the sequence runs on scheduled ticks and sometimes stays dark 1-4 s); outlets spark and vents breathe on rare client
  animate ticks. The crowbar is a tool for `backrooms:mineable/crowbar` (barricades, crates) and a weak weapon; the box
  cutter the same for `backrooms:mineable/box_cutter` (cardboard). Fixture sounds: `tools/fixturesounds/gen.py`.
  `BACKROOMS_QA=fixtures` sits, flickers and pries.
  Fixtures wear out (FluorescentLightBlock `tube`: worn / dead / new): about 1 in 60 natural flickers (1 in 25 where
  decayed) is a tube's last, ~5% of fixtures (20% where decayed, none within 24 blocks of the spawn) generate dead,
  decided per seed and column; a spare fluorescent tube used on a dead or flickering fixture fits a new, steady one.
- **Level 1 ("Habitable Zone")** — dimension `backrooms:level_1`, reached from Level 0's exits. A dark concrete
  warehouse: 48 x 48 districts (open floor, rack aisles or chain-link cages) split by loading-dock walls with roll-up
  doors, 2 x 2 pillars every 12 blocks, hanging industrial lamps at y=5 under a ceiling at y=9, puddles, yellow floor
  lines, fog. Pure layout in `world/Level1Layout` (props `Level1Props`, states `Level1PropStates`, generator
  `Level1ChunkGenerator`); blocks in `block/level1`, made with cube by `tools/level1blocks/gen.py`; sounds by
  `tools/level1sounds/gen.py`; loot (`chests/level_1/*`, camp/stores/cage/parts/empties) by `tools/level1loot/gen.py`.
  Every 4 x 4 districts is a sector with one landing (lit, with a camp of pallet crates, one holding a fuse) and one
  freight lift; FREIGHT signs with arrows on pillars near the lift. Power (`world/Level1Power`, saved per world): each
  district's breaker box on its middle pillar takes 1-3 fuses, then an empty hand throws the handle and the lamps
  come on outward from it; sneak-use throws it off, again pulls a fuse. Sanity drains only in Level 1's dark
  (`Vitals.darkOnly`) and recovers in its light. The freight lift (`FreightLiftBlockEntity`) needs 3 fuses in its own
  district's breaker; the call button opens the gate, riders step in, the gate closes and it goes down
  (`Levels.descend`); with no level below it stalls and reopens. Its beacons put it in the Level tab's exits.
  `BACKROOMS_QA=level1` descends, checks the landing, powers the lift's district and rides it.
  Regions and shapes (design/levels/level1/PLAN.md, "As built"): six ~240-block regions (Loading, Cold Storage, Drainage,
  Machine Hall, Parking, Mezzanine Offices) pick each district's shape: high bay, catwalks, mezzanine with site
  offices, sunk dock, split-level parking deck, wet floor, racked aisles, or the container yard (epic sub-biome);
  walled edges may be service corridors. Floors and ceilings vary per column (y -16..31). Furnishing in
  `world/Level1Regions`, blocks in `block/level1/Level1WorldBlocks` (`tools/level1world/gen.py`); Cold Storage's cold
  through `Warmth.setAmbient`. Map: `tools/level1map` (`stats` for the census). Spawns: `entity/Level1Spawner`.
  QA modes `level1shapes`, `level1regions`; headless `Level1WorldTests` (bounds, water, walking every landing to its
  lift and to every shape's decks).
  Details and furnishings by tier (`world/Level1Details`, design/levels/level1/THINGS.md): oil stains, drains,
  chains, cardboard, pallet jacks, dead forklifts, scissor lifts, conveyors, site trailers, security booths, vending
  machines and generator kits in each cell's bay; tool cages, extinguisher cabinets, first-aid stations on pillars.
  Items (`item/Level1Items`): wire spool, work gloves, road flare, work light, multimeter, jumper cables, bolt
  cutters, master fuse; some breakers are faulty and shock. Made by `tools/level1things/`. `BACKROOMS_QA=things`.
  Creature: the Burnout (`entity/Burnout`, design/creatures/burnout/), a cable-wound figure with a dead lamp for a head.
  It walks only where the light is 5 or less, stalks players through the dark, waits at the edge of light, and burns
  out in light of 7 or more, so throwing a breaker kills every one in the district. It spawns only in Level 1's dark.
  `BACKROOMS_QA=burnout`.
  Night Watchman (legendary, `entity/NightWatchman`, design/creatures/night_watchman/): walks a round of the breaker
  boxes with a bull's-eye lantern (real light, `Lights.carry`); when its beam finds you it whistles, Burnouts come to
  the whistle, and it comes at a walk; out of its beam it loses you. About one per 3.5 h of play 200+ blocks from the
  arrival. Drops the Watchman's Lantern (a light of 14 that never runs out, with a shutter). `scripts/qa night_watchman`,
  `scripts/test night_watchman`.
  Stowaways (`entity/Stowaway`, design/creatures/stowaway/): box-crabs nesting by pallets and crates in dark districts
  nobody has walked yet (`world/Level1Visits`); light of 6+ on one, a player within 3.5 blocks or a hit sends the
  whole nest scuttling to the dark; a district whose lamps come on empties. Harmless. Headless `scripts/test
  stowaway`, `BACKROOMS_QA=stowaway`.
  The Shipment (mythical, once per world, `entity/Shipment`, design/creatures/shipment/): sealed in a container in the
  container yard 450-1100 blocks out; it knocks when you walk past. Snap the seal and a figure wrapped in film and
  strapping tears itself free and comes for whoever opened it, slow, ignoring light; left far behind it is redelivered
  out of sight behind you. Drops the Waybill (delivers you and whoever stands with you to the dispatch bay).
  `scripts/qa shipment`, `scripts/test shipment`.
  Shelf crawler (uncommon, `entity/ShelfCrawler`, design/creatures/shelf_crawler/): lies flat on the rack tops of dark
  racks districts, gets ahead of you along them and waits over the aisle; the top shelves rattle 1.5 s before it drops
  (5 damage, never from full). Stop, go round, run through, or put a light of 7+ on it (it recoils and creeps off).
  Never in a powered district. `scripts/test shelf_crawler`, `BACKROOMS_QA=shelf_crawler`.

- **Level 2 ("Pipe Dreams")** — dimension `backrooms:level_2`: hot, dim maintenance tunnels 3 wide and 3 tall
  in Mains (subfloor y=0, floor y=1, ceiling y=5), concrete over a dark grey painted band, service pipes along most walls, grating over pipes, caged bulbs
  with many dead. Its verb is plumbing, its way out the boiler room (design/levels/level2/README.md). Generated by
  `world/Level2Layout` (pure: 128-block sectors, each a tree of long straight tunnels grown depth first around a
  boiler room, with three steam lines carved first from a valve deep in the sector to an inlet in the boiler
  room's wall) and `world/Level2ChunkGenerator`; the boiler room is `world/Level2Boiler`. Lines, cracked joints,
  pressure doors, gauges and the key cage run on `world/Level2Pressure` (saved per world). Thirst drains 2x there,
  air 34 C (Warmth). Blocks in block/level2 (made with cube; `python3 tools/level2blocks/gen.py`), sounds
  `tools/level2sounds/gen.py`, loot `tools/level2loot/gen.py`. Its details, fixtures (relief valves, gate valves,
  sump pumps, hatches, tool cribs, showers) and its own items (rag, plumber's tape, pressure gauge, heat suit, steam
  mask and more): design/levels/level2/THINGS.md, `world/Level2Details`, `tools/level2things/`. Map of a seed's sectors: `javac -d /tmp/l2
  src/main/java/com/yeyito/backrooms/world/Level2{Layout,Boiler,Loot}.java tools/level2map/Level2Map.java && java -cp
  /tmp/l2 Level2Map SEED SX SZ SECTORS SCALE out.png`. `BACKROOMS_QA=level2` arrives, burns, patches, turns every
  valve, opens the boiler and leaves with the key.
  Six regions on jittered 256-block cells (`Level2Layout.region`; the arrival always in Mains): Mains, Steam
  galleries (wide tall halls, haze, more joints), Old brick (arched brick, setts, gas lamps, crawlspaces), Flooded
  sumps (wading water, deep holes and channels, drips), Furnace works (soot, ember vents, ash) and Cold mains (rime, icicles, your breath showing,
  14 C instead of 34). Shapes (`world/Level2Shapes`, queried through `Level2Layout.shape/edgeShape/floorY/ceilingY/
  waterTop`): wide galleries, crawlspaces 1.5 high, pipe-hops, dead-end alcoves, pump pits with grating catwalks,
  ladder shafts down to a lower run 5 under the floor, and the manifold (a 3 x 3-node hall 16 high, a deck at y 6,
  pipes at every height). The world goes y -16..31. Blocks `block/level2/Level2WorldBlocks` from
  `python3 tools/level2world/gen.py`; haze/ash/drips `client/level/Level2Haze`. Map: add `Level2Shapes.java` to the
  javac line; `java -cp /tmp/l2 Level2Map stats SECTORS SEED...` prints region/shape counts. Tests
  `scripts/test level2world`; QA `BACKROOMS_QA=level2regions`, `level2shapes`. Creatures spawn through
  `entity/Level2Spawner` (rules with a cap, period, radius and grace after arrival).
  Distant sounds over the rumble (client/sound/Level2Ambience, files from `tools/level2ambience/gen.py` with the
  tunnels' flutter echo baked in): about one a minute 20-48 blocks off, out of sight, quick clusters of taps on a
  pipe, clanks, water hammer, steam bursts, a shovel and a firebox door, drips, groans, gurgles, and steps on a
  grating that pass by; low sanity brings them closer and oftener and makes the taps, the shovel and the steps
  likelier, thirst makes water likelier, regions lean the mix and five regions have a loop of their own under the
  rumble. Kept clear of the creatures' tells (no pairs of taps, no slow beat, no double thump, no inhale).
  QA: BACKROOMS_QA=level2ambience.

## Carried light

`item/Lights`: the flashlight's beam, glowsticks, the lighter, and torches/lanterns held or worn in the doll's Light
slot are real server-side block light. An invisible `backrooms:carried_light` block (LEVEL 0-15, replaceable, no
shape) is set in an air cell (where the look ray lands, at the holder's head, at a cracked glowstick on the floor) and
moved only when the cell changes; claims per cell take the brightest; cells go back to air on switch-off, drop,
logout, death, dimension change, chunk unload and server stop, and the block clears itself once nothing claims it.
`Lights.isShining(player)` is true while a player's beam is on. Sounds: `tools/lightsounds/gen.py`; sprites:
`design/items/src/lights/paint.py`. `BACKROOMS_QA=lights` checks it all in the game.

## Curios

`curio/` (client side `client/curio/`), sounds from `tools/curiosounds/gen.py`, `BACKROOMS_QA=curios` checks them all.
- **Noclip Compass**: the needle points at the nearest way out of the level you are in, through walls; with no known
  exit it spins. The server keeps the target on the stack as an untracked lodestone target and vanilla's compass
  needle does the pointing (`items/noclip_compass.json`, 32 frames by `design/items/src/curios/compass.py`). Exits come
  from `world/LevelExits`: a level registers a `LevelExits.Finder` for its dimension (`nearest(seed, from, radius)`,
  run off the server thread, so read the layout, not the world). Level 0's (`world/Level0ExitFinder`): thin walls and
  exit-signed locked doors, cached per 16 x 16 cell; Level 1's freight lift and Level 2's boiler rooms through
  `world/GridExitFinder` (one exit per grid cell). A new level registers its finder in `NoclipCompass.init`.
- **Stopped Clock**: use it and hostile creatures (anything `Enemy`) and other people's projectiles within 32 blocks
  freeze for 8 s (the field follows you; they skip the entity tick on both sides like /tick freeze); 10 min cooldown
  kept on the clock (`backrooms:ready_at`). Inside the field the screen drains of colour (`post_effect/stopped_N`) and
  every other sound sinks; the ticking stops, then picks up again.
- **Walkie-Talkie**: carried in the hotbar or offhand it hisses static that rises as a hostile comes within 24 blocks,
  breaking up close in (held in hand, people near you hear it too); now and then a garbled voice. Using it keys the
  radio: a chirp, and every other carried walkie on the level chirps.
- **Backpack** (Backpack slot): a 13 x 7 grid (91 slots) filling the Inventory tab's free space while worn, stored on
  the backpack (container component, dropped when emptied), so its contents go wherever it goes. Only your own
  inventory shows it; containers and workstations use that space. Bundles there stay vanilla.
- **Crafting Backpack** (Backpack slot): an empty backpack + anything in `#backrooms:workbenches`, crafted at a table
  (a backpack with things inside doesn't match: the recipe wants no container component). No storage; worn, the
  inventory key opens a crafting-table menu bound to you (`curio/CraftingPack`, valid while worn), so the Inventory
  tab shows the workbench (C1 v2) anywhere. Taking it off closes it and hands back the grid.
- **Charm slot**: a Totem of Undying there saves you like one in hand; any totem also catches the body's own deaths
  (bleeding out, organs, sepsis) and mends the body enough to live. Heart of the Sea: breath runs out half as fast.
  Echo Shard: sanity drains 35% slower.

## Codex

The paper doll's book tab: Items / Entities / Places / Levels / Notes. Found entries are keys `category/id`
(`items/almond_water`, `entities/tenant`, `places/lamp`, `levels/level_0`, `notes/the_hum`); the server finds them
(`codex/Codex`: the mod's items in the inventory, creatures seen in view and line of sight, lit or within 6 blocks, or
fought — a dormant Sop or a hidden Dangler doesn't count —, places (`world/Place`, with `Place.at` saying which
column is which) stood in or seen within 6 blocks in line of sight, the level you're in, notes held) and sends each new one to the client, which shows a toast. The Codex is progress
across runs: the client keeps it per game install in `backrooms/codex.txt` under the game directory
(`client/inventory/ClientCodex`) and tells the server on joining. Notes from loot get their text when first held, the
next unread one of the current level's set in story order (`Codex.NOTES_BY_LEVEL`; each level's set hints at its way
out; a level's loot only needs plain `backrooms:note`); using a note opens it in the Codex. Entry texts are `codex.backrooms.<category>.<id>` in the lang file (notes
also `.title`); danger skulls and portrait framing are in `client/inventory/CodexTab`. Items, Entities and Notes list
only what the current level holds, with one "?" per entry not yet found (Levels lists every level): items from its
`chests/level_N` loot tables, `recipe/level_N` and general recipes, what those leave behind, and `LevelCatalog.EXTRA`
(worked out on server start/reload by `codex/LevelCatalog`, sent to players); creatures from `Codex.CREATURES_BY_LEVEL`;
places from `Place.of(level)`; notes from `Codex.NOTES_BY_LEVEL`. A new level adds its id to `Codex.LEVEL_IDS` and its creatures and notes there. Places
show the sightings line of their tier like creatures (texts `codex.backrooms.place.<id>` and `.desc`) and a picture
of the place: `scripts/qa places` shoots every place that generates, `python3 tools/codex_places.py` bakes the shots
into `textures/gui/codex/places/`, preferring a few of `scripts/qa landmarks`' set-up shots (`LANDMARK` there; pass
both QA dirs); a place without one shows the wallpaper block. `BACKROOMS_QA=codex` checks it.

Design images and videos are stored with Git LFS (`git lfs install` before cloning).

MIT licensed (see `LICENSE`).

## Build

```
./gradlew build      # jar in build/libs/
./gradlew runClient  # dev client in run/client
scripts/qa :N        # screenshot walkthrough on a nested X display (BACKROOMS_QA=level0 for Level 0 only, =vitals for thirst/sanity/food, =codex for the Codex)
```
