# Backrooms

A Fabric mod for Minecraft 26.3 (Fabric Loader 0.20.1, Fabric API 0.169.0+26.3, Java 25).

- `src/main` — common code (mod id `backrooms`, package `com.yeyito.backrooms`).
- `src/client` — client-only code (screens, HUD, rendering); Loom split source sets.
- `design/` — UI design: approved decisions in `design/README.md`, mockups, and the Python tools that render them.
  `design/research/` holds the earlier block and level modelling rounds.

## Levels

- Creative tabs: "Backrooms: General" (items for any level) and one per level ("Backrooms: Level 0", ...).
- **Level 0 ("The Lobby")** — dimension `backrooms:level_0`, where every new world starts (the world spawn is put
  there instead of the overworld; worlds created before this keep their old spawn). Generated column by column from
  the seed by `world/Level0Layout` (irregular wall lattice, doorways, pillared halls, wet carpet, dark patches with
  the lights out) and `world/Level0ChunkGenerator`; floor at y=0, 4 blocks of room, drop ceiling with fluorescent
  lights at y=5. Its blocks (design/research/agent-4's round-3 set) can't be broken in survival. Ambient loop: a
  synthesized fluorescent hum (`tools/level0hum/hum.py`).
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
  light). `BACKROOMS_QA=landmarks` finds and shoots each and walks the stairwell down.
  Top-down map of a seed without the game: `javac -d /tmp/l0 src/main/java/com/yeyito/backrooms/world/Level0Layout.java
  src/main/java/com/yeyito/backrooms/world/Level0Props.java src/main/java/com/yeyito/backrooms/world/Level0Landmarks.java
  tools/level0map/Level0Map.java && java -cp /tmp/l0 Level0Map SEED RADIUS SCALE out.png` (landmarks outlined).
  Fixtures: office chairs seat you (an invisible `backrooms:seat` entity, sneak to stand); fluorescent lights flicker
  now and then (random tick starts a 1-in-80 flicker, 1-in-14 where the decay field is high or a dark patch is near;
  the sequence runs on scheduled ticks and sometimes stays dark 1-4 s); outlets spark and vents breathe on rare client
  animate ticks. The crowbar is a tool for `backrooms:mineable/crowbar` (barricades, crates) and a weak weapon; the box
  cutter the same for `backrooms:mineable/box_cutter` (cardboard). Fixture sounds: `tools/fixturesounds/gen.py`.
  `BACKROOMS_QA=fixtures` sits, flickers and pries.

## Codex

The paper doll's book tab. Found entries are keys `category/id` (`items/almond_water`, `entities/tenant`,
`levels/level_0`, `notes/the_hum`); the server finds them (`codex/Codex`: the mod's items in the inventory, creatures
seen in view and line of sight, lit or within 6 blocks, or fought — a dormant Sop or a hidden Dangler doesn't count —,
the level you're in, notes held) and sends each new one to the client, which shows a toast. The Codex is progress
across runs: the client keeps it per game install in `backrooms/codex.txt` under the game directory
(`client/inventory/ClientCodex`) and tells the server on joining. Notes from loot get their text when first held, the
next unread one of the current level's set in story order (`Codex.NOTES_BY_LEVEL`; each level's set hints at its way
out; a level's loot only needs plain `backrooms:note`); using a note opens it in the Codex. Entry texts are `codex.backrooms.<category>.<id>` in the lang file (notes
also `.title`); danger skulls and portrait framing are in `client/inventory/CodexTab`. `BACKROOMS_QA=codex` checks it.

Design images and videos are stored with Git LFS (`git lfs install` before cloning).

MIT licensed (see `LICENSE`).

## Build

```
./gradlew build      # jar in build/libs/
./gradlew runClient  # dev client in run/client
scripts/qa :N        # screenshot walkthrough on a nested X display (BACKROOMS_QA=level0 for Level 0 only, =vitals for thirst/sanity/food, =codex for the Codex)
```
