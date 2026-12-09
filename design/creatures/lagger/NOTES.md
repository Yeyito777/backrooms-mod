# Lagger (Level 2, common)

Level 2's sign of a live line. A fat pale slug, about a block long, that hangs upside down under the warm steam
lines with its sole flat on the pipe and two thin lappets cupping it. Its skin is the canvas lagging of the service
mains (the same five tans and the strap greys), banded every few pixels like lagging is bound, so a still one reads
as a patch of lagging until it moves. Two eye horns and two feelers hang from the head end; a dark pore on its right.
Harmless.

The one idea: it lives only on warm pipe. A line with laggers on it is live (its joints jet); shut a line and down
the tunnel they peel off and drop to the floor with a wet slap, then crawl off into the dark.

Files: `model.py` (parts and animations), `paint.py` (skin, spawn egg), `build.sh` (both plus the Java export).
Sounds: `tools/creaturesounds/lagger.py`. Code: `entity/Lagger.java`, `client/entity/lagger/`. Tests:
`LaggerTests` (headless), `LaggerQa` (pictures, Codex). Pictures: `stage.png` (cube), `game-hanging.png`,
`game-dropped.png`.

## Model
- Hitbox 0.5 x 0.3125, eyes 0.15. 1.16 long, 0.44 wide. The sole is at model y 19 (5 px over the origin); the body
  hangs 4 px under it. The entity's origin sits 5 px under the pipe's underside (`Lagger.hang`: y 4.0 under a small
  pipe, 3.875 under a large one).
- Animations: `cling` (loop 4 s: slow breathing, horns drift), `walk` (1.2 s creep: a wave of contraction tail to
  head; the renderer plays it in real time while it creeps, since it moves too slowly for the speed-driven cycle),
  `flinch` (1.6 s: horns pulled in, head drawn back, body bunched, then relaxing), `let_go` (0.8 s: the head end
  peels down, the lappets open).
- On the floor the renderer turns it over (sole down, horns up) about a point 2.5 px up.

## In the game
- Clinging it has no gravity and no collision; it creeps along its pipe at 0.0125 blocks a tick (a quarter block a
  second) in bouts of 2-8 s with 4-16 s rests, only onto joined pipe cells of the same colour that are warm. It never
  steps onto a cracked joint (not pipe), turns at bends, and turns back at ends.
- Warm: a red, yellow or blue line pipe whose line in that sector has pressure 2 or more (Level2Pressure, the same
  threshold at which joints leak). Grey pipe is never warm.
- Every half second it checks its pipe: gone cold, it lets go (the peel, 0.8 s), drops, lands with a plop, lies 1.5 s,
  then crawls 6-12 blocks away from the nearest player and is gone once nobody within 10 blocks can see it (2 minutes
  at most).
- A player's eyes within 1.8 blocks (walking under it) make it flinch with a squelch, and it keeps still a while.
- Hit, it drops off. Health 4, no drop, never attacks. AMBIENT category: spawns in peaceful too.
- Spawning (Level2Spawner): a try every 5 s per player while fewer than 12 are within 64 blocks: 1-3 along a live
  line's pipe in the player's sector, 12-40 blocks off, out of their view. Headless: 40 of 40 tries from the middle
  of a line found a spot (70 placed); with every line dead, none.
  Common: every live line near you carries a few within a minute; dead lines never do.

## Sounds (levelled against the small slime and the silverfish)
squelch1-3 (ambient while clinging, every ~20 s, and the flinch), peel1-2 (letting go), plop1-2 (landing),
hurt1-2, death.

## QA
Headless `scripts/test lagger`: natural ones only under a live line's warm pipe, 12-40 off, out of view, none with
every line dead; they stay under the warm pipe and creep along it; a player under one makes it flinch; shutting the
line makes every one let go and drop to the floor; dropped ones are gone once nobody is near; a hit knocks one off;
never hurts the player. `scripts/qa lagger`: pictures hanging, from under, peeling, on the floor; the Codex entry.
