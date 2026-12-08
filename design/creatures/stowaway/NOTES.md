# Stowaway (Level 1, common)

Was "Strays" in the Level 1 plan; renamed because vanilla already has a Stray. A small pale thing that lives in a
cardboard box like a hermit crab: a 10 x 7 x 10 px box in Level 1's own cardboard, the front flap pushed up, two
eye-beads in the gap, two small pincers under it and six jointed chitin legs. Nested, the box sits on the floor
with the legs folded in and only the knuckles showing; in the dark you see two dull points low among the pallets.
When it runs the legs lift the box 6 px and it scuttles. Harmless: it is the level's sign of new ground.

Files: `model.py` (parts and animations), `paint.py` (skin, eyeshine layer, spawn egg), `build.sh` (both plus the
Java export). Sounds: `tools/creaturesounds/stowaway.py`. Code: `entity/Stowaway.java`, `world/Level1Visits.java`,
`client/entity/stowaway/`. Tests: `StowawayTests` (headless), `StowawayQa` (pictures, Codex).

## Model
- Hitbox 0.625 x 0.5, eyes 0.3. 1.28 wide with the legs out, 0.96 tall running, 0.48 nested.
- Animations: `nest` (loop 4 s: box on the floor, legs folded; now and then the box lifts a hair and the flap
  breathes, the eyes draw back), `walk` (0.3 s scuttle, legs in alternating triples, box bobbing), `rise` (0.3 s),
  `settle` (0.4 s). The shins carry `inflate` 0.03 so the knee doesn't flicker.
- Glow: `stowaway_eyes.png`, the two bead fronts in a dim greenish eyeshine, always on.

## In the game
- Nested it keeps still. Every 4 ticks it checks: light on its box of 6 or more (its cell, the one above, and the
  cells round it less 1, so a flashlight's pool counts), or a player's eyes within 3.5 blocks (1.75 sneaking), or
  a hit. Then it bolts: the rise, the startle sound, and every nested one within 6 blocks bolts too, 2-10 ticks
  later (a nest scatters, not one box).
- It runs (0.36 speed, about 5.4 blocks/s: faster than a walk, a sprint catches one) 10-20 blocks away from the
  player or the light, to a floor cell of light 3 or less, by a heap if one is within 2 blocks. Arrived in the dark
  with nobody within 8 blocks, it folds down facing out from the heap. If three tries find nowhere dark (the
  district's lamps came on), it leaves: it keeps running and is gone once nobody sees it and nobody is within 12.
- Health 4. Never attacks. Killed by a player, 45% it drops what was in its box: duct tape, scrap metal, a
  battery or an empty can.
- Spawning (Level1Spawner): a try every 200 ticks per player while fewer than 10 are within 64 blocks. It looks
  20-40 blocks off for a dark floor cell against a heap (any block named pallet, crate or cardboard, so later
  heaps count too) in a district with no power that nobody has walked (`Level1Visits`: every district a player
  stands in is marked, saved with the level), out of the player's view, and places 2-4 round it.
  Headless: 40 of 40 tries from a landing's edge found a nest (123 placed). Common: every new dark district with
  pallets or cages has a nest or two by the time you reach it; walked or lit districts never do.
- AMBIENT category: spawns in peaceful too; despawns far away like other ambient mobs.

## Sounds (levelled against the silverfish)
rustle1-3 (ambient while nested, quiet), startle1-2 (flap slap, chitter, first scrabble), scuttle1-4 (feet patter,
every 5-7 ticks while running), hurt1-2 (cardboard crunch, thin squeak), death (box crumples, chitter runs down).

## QA
Headless `scripts/test stowaway`: nests by heaps, dark, out of view, 20-40 off, 2-4 each, only in unwalked dark
districts, none in walked or powered ones; a nest keeps still with a player 12 off; light on one makes it bolt and
the nest follows; they re-nest 7+ blocks off in the dark; a player within 3.5 sends one off; lamps coming on empty
the district; never hurts the player. `BACKROOMS_QA=stowaway`: pictures in the dark, under a light, scattering;
the Codex entry.
