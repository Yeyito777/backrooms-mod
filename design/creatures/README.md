# Level 0 creatures: round 1

Four original creatures, one for each part of Level 0 a player learns to trust: the walls, the carpet, the
ceiling and the lights. Each hides in its feature, so the level stays empty-looking until something in it moves.
Built with cube's entity support (`cube -h`, `cube brief`); every model is the game's own format and exports to
Java with `cube entity export`. Not in the game yet: these are designs.

Level 0 constraints every design follows: 3 blocks of room (floor top y 0, ceiling at 3 blocks), no sky light,
fluorescent fixtures at light 15, unlit patches, the dimension's yellow-brown fog from 12 to 72 blocks. The
Level 0 blocks are the mod's own (`src/main/resources/assets/backrooms`).

| Creature | Hides in | Role | Drops (loot_table/entities/; "player" = only when a player kills it) |
| --- | --- | --- | --- |
| Tenant | the wallpaper | stalker: moves only when unseen | 2-5 wallpaper scraps; a note 35% (player) |
| Sop | soaked carpet | ambusher: a wet patch that gets up | 1-3 cloth scraps; dirty water 40% |
| Dangler | the drop ceiling | trap: arms hang through a missing tile | 1-2 fallen ceiling tiles; rope 30%; keycard 12% (player) |
| Hummer | the fluorescent lights | ambient: harmless, a sign a light is near | moth jelly 30% (player) |
| Custodian (legendary) | the night shift: a janitor pushing a squeaking mop bucket on its own route | cleaner: ignores the clean, follows a bleeder's blood trail (`custodian/NOTES.md`) | its key ring (legendary: opens any locked door, never used up) and 2-4 cloth scraps (player); whatever it swept into its bucket |
| Vacancy (mythical) | a whole room | a room that is alive: seals you in, breathes, closes in a wall at a time; kill the heart in its wallpaper (`vacancy/NOTES.md`) | Vacancy Heart (player): opens a doorway through a Level 0 wall |
| Lookalike (epic) | your own skin, down a long hall | a reflection without glass: mirrors you while watched, steps out of sight if you walk at it, comes nearer if ignored, then follows in step behind you (`lookalike/NOTES.md`) | Noclip Compass (player) |
| Knocker (Level 2) | the live steam lines | ambusher: knocks along the pipe after you, bites out of cracked joints (`knocker/NOTES.md`) | none |
| Lagger (Level 2, common) | under the warm steam lines, passing for lagging | ambient: clings only to live lines, drops off when a line goes cold; harmless (`lagger/NOTES.md`) | none |
| Undertow (Level 2, uncommon) | on the floor of the flooded sumps, under the water | bubbles and a gurgle come toward a wading player; it grabs the shins and holds them under (pose forced flat, air runs out); leave the water, kick free or hit it; a full hold hurts the lungs, a second can drown (`undertow/NOTES.md`) | none |
| Stoker (Level 2, rare) | the lines you turned | tender: walks a line you changed, rapping the pipe, and turns its valve back; still and silent while watched; fights only when struck (`stoker/NOTES.md`) | the valve chain (player) |
| Bellows (Level 2, epic) | grown into the end of a long dead-end tunnel | stationary: its slow breath carries far; in its line it draws for 3 s, then blasts scalding steam down the run (burns, and a blow near it; never deadly from full); out of line is safe; a pipe patch in its mouth chokes it (`bellows/NOTES.md`) | the air bladder (player) |

Rarity (Dec 8): creatures have tiers like items (`Codex.CREATURE_RARITY`), set from how often each turns up:
Hummer common; Sop, Dangler, Burnout, Knocker uncommon; Tenant rare; Lookalike epic; Custodian legendary;
Vacancy mythical. The tiers drive spawn rates and rewards, but the Codex never shows loot names or colours for a
creature (owner: "legendary" reads as a good find). It shows a plain tan sightings line under the name instead:
Often seen, Sometimes seen, Seldom seen, Few accounts, Fewer still, One account. Creature slots get no tint.

Files per creature: `assets/backrooms/cube/entity/NAME.json`, `textures/entity/NAME/`, renders and notes in
`design/creatures/NAME/`. Stage for renders: `tools/stage.py` (the lit room, the dim back and an unlit corridor
with Level 0 lighting and fog).

## Results

`overview.png`: each creature in Level 0. The first column shows where it hides, the next two show it revealed. Full renders, animation sheets and gifs, and the implementation notes are in each folder's `NOTES.md`.

| Creature | Size | Animations |
| --- | --- | --- |
| Tenant | 2.7 tall, thin; wallpaper skin; two faint glow-layer eyes | idle, walk, turn_head |
| Sop | dormant: a 1.5-block carpet slab; risen: about 1 tall, 2.6 across the feet | dormant, rise, crawl, flatten |
| Dangler | two pale arms hanging nearly to the floor through a missing ceiling tile (hitbox 0.75 × 3.9, for the 4-block rooms) | idle, reach, retract |
| Hummer | a moth just under a block across that rests on and circles the fluorescent fixtures (in the game: see its NOTES.md) | rest, hover, fly |

## For the implementation

- Dangler: it spawns under `backrooms:missing_ceiling_tile`, which always shows the missing-tile recess. The
  animations join in these orders: lower → idle → reach → retract_grab, and idle → retract (both retracts
  end hidden, and lower starts there). `cube entity seam` checks any pair.
  In the game (Dangler.java): world generation leaves rare missing tiles in dim spots and a Level0Spawner rule
  hangs one, hidden, under a hole; behaviour, sounds and QA in dangler/NOTES.md.
- Tenant: `turn_head` looks back over its right shoulder and `turn_head_left` over its left. Code picks by
  the side the player is on. In the game since Dec 7: it moves only unwatched, hops wall to wall, strikes after a
  0.7 s wind-up, and spawns against walls out of sight (`tenant/NOTES.md`, "In the game").
- Sop: in the game since Dec 7 (behaviour, spawning, sounds: `sop/NOTES.md`, "In the game"). It stays under 2.55 blocks wide at every tick facing along a corridor, and fits a 3-wide corridor at
  any facing. Its hitbox switches in code from 1.5 × 0.25 (dormant) to 1.25 × 1.1 (risen), at 0.30 s into
  `rise` and 0.50 s into `flatten`.
- `cube entity export` writes a model, its animations and a render state with one AnimationState per
  animation. The entity starts and stops them, and the renderer copies them over, as vanilla's warden does.
- Nothing here has been checked in the game. Brightness was matched against cube's lighting.

## Level 1

| Creature | Hides in | Role |
| --- | --- | --- |
| Burnout | the dark between lit districts | stalker beaten by light: walks only the dark, burns out in light (`burnout/NOTES.md`) |
| Night Watchman (legendary) | a round of the breaker boxes, lantern held out | its light finding you is the danger: a whistle calls the dark's things, and it comes; get out of its beam (`night_watchman/NOTES.md`). Drops the Watchman's Lantern (legendary: a light that never runs out) |
| Stowaway (common) | pallet stacks and crates in dark, unwalked districts | ambient: a box-crab nest that scatters from light and footsteps; harmless; a sign of new ground (`stowaway/NOTES.md`) |
| Hauler (rare) | the breaker boxes | thief: throws a lit district's breaker and carries its fuses off; runs, drops fuses when chased or hit (`hauler/NOTES.md`) |
| Linesman (epic) | the power cables in the ceiling of a lit district | the lamps pop row by row toward you and the breaker trips; it hunts the dark from above and lowers itself to discharge: keep moving, or throw the breaker back on to fry it (`linesman/NOTES.md`). Drops the master fuse (epic) |
| The Shipment (mythical) | a sealed container in the container yard, once per world | knocks when you pass; opened, it tears free and comes for whoever opened it, slow and endless, redelivered behind you when left far behind (`shipment/NOTES.md`). Drops the Waybill (mythical: delivers you to the dispatch bay) |
| Shelf crawler (uncommon) | flat on the rack tops of dark racks districts | ambusher with a telegraph: the top shelves rattle and dust falls before it drops into the aisle; stop, go round, run through or light it (`shelf_crawler/NOTES.md`) |
