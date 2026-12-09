# Stoker (Level 2, rare)

Level 2's verb is plumbing, and the Stoker undoes it. Something soot-black, stooped under the ceiling pipes, in a
scorched leather apron to the shins and heavy gauntlets; for a head a riveted iron furnace mask with one narrow slit,
lit orange from inside. In a dark tunnel that line of orange is all you see of it. It carries a long T-handled valve
key and keeps the lines the way the sector started: a line you turned live, it turns dead again, and one you shut to
get past its jets, it opens.

Files: `model.py` (parts and animations), `paint.py` (skin, glow, spawn egg), `item.py` (the valve chain's sprite),
`build.sh` (model, paint and the Java export). Sounds: `tools/creaturesounds/stoker.py`. Code: `entity/Stoker.java`,
`client/entity/stoker/`, the chain in `block/level2/ValveWheelBlock` (`CHAINED`) and `tools/level2blocks/gen.py`
(`valve_chain` model, multipart blockstate).

## Model
- Hitbox 0.8 x 1.95 (vanilla pathfinding wants floor(height + 1) clear blocks: over 2.0 it can't path under the
  line pipes at y 4). Model 1.1 wide, 2.3 tall at rest, the masked head thrust forward under the pipes.
- Animations: `idle` (a slow heave of breath, the mask turning to listen), `walk` (a long heavy stride, the apron
  late), `tap` (0.6 s: the key up overhand, rapping the pipe at 0.3 s), `turn` (1.2 s loop: both gauntlets on the key
  at the wheel, cranking), `swing` (1.0 s: the key heaved up overhead by 0.65 s, down at 0.75 s).
- Glow: `stoker_glow.png`, the slit.

## In the game
- It comes to a line of the player's sector that is not as the sector started (the player turned it), and walks
  that line's pipe toward its wheel, node by node, at about 1.6 blocks/s, rapping the pipe overhead every 1.3 s. The
  raps carry about 40 blocks: the tell, heard from round corners long before it is seen.
- It walks and raps only unwatched. A survival player within 24 blocks who has it in view stops it: it stands silent
  in the dark, the slit turned their way, until they look away; then the raps start again, closer.
- At the wheel it fits the key and forces the valve round for 2.5 s (a long iron squeal in three heaves, heard about
  48 blocks off), then the line steps back to how it started through `Level2Pressure.setLive`: needles fall, jets
  stop (or start), stash doors drop (or lift), the boiler door shuts again if it was open. Then the next changed line
  of the sector, nearest first; with none left it walks back along its line and is gone once 40 blocks from everyone
  and out of sight.
- Ways to stop it: stand at the wheel (within 4 blocks) and it waits, facing you, and gives that line up after 15 s;
  chain the wheel (the valve chain) and it rattles it and leaves it be; kill it. It never turns a line dead while
  someone is at that line's stash door (the door must never shut on a player). It doesn't come once the sector's
  boiler is open (all three full), and never for a chained line.
- It never starts a fight. Struck, it turns on whoever hit it for 10 s (following up to 10 blocks): it heaves the key
  up overhead (0.75 s, a strained grunt in the mask: time to step back), then brings it down: blunt, 5, on the head,
  chest or an arm. 1.5 s before the next. Health 40, armour 4, slow.
- Drops the valve chain (rare) when a player kills it, and 12 experience. Never in peaceful.

## The valve chain
A chain and padlock: used on a valve wheel it locks round it (`ValveWheelBlock.CHAINED`, a chain crossed over the
wheel and round the standpipe, a padlock at the hub). Nothing turns a chained wheel: a valve key rattles it,
`Level2Pressure.turn` refuses it, the Stoker gives it up. Sneak-use with an empty hand takes the chain back. So it is
the plumbing answer to the Stoker: lock the lines you have set before you walk off to the next one, and take the
chains back when you need to turn them.

## Spawning (Level2Spawner rule, Stoker.RULE)
A try a minute per player at 1 in 20, one within 128 blocks, only while a line of the player's sector is not as it
started (and not chained, and the boiler not open). It is placed on that line's route, 20-64 blocks from the player
and out of every player's sight. A spot is found at 0.79 of tries (StokerTests.odds); lines stand changed for about
s = 0.6 of Level 2 play (from the first valve a player turns to the boiler opening): 60 / 20 x 0.6 x 0.79 = about
1.4 an hour, none before the first valve. Rare ("Seldom seen").

## Sounds (tools/creaturesounds/stoker.py)
tap (iron on a steel pipe: a hard tick and a short inharmonic ring), turn (the valve forced round: a grinding
stick-slip squeal in three heaves, a thump as the wheel catches each time), breath (a slow hollow breath inside the
mask, a short comb echo), heave (a strained grunt rising over 0.7 s), swing (a whoosh and a heavy iron thud), step
(heavy boots), hurt, death (a long breath out of the mask, the key dropping and ringing on the concrete). The chain
uses vanilla's chain sounds plus the wheel's stuck clunk.

## Tests
- Headless `StokerTests.behaviour`: natural spawning (on the turned line's route, 20-64 blocks off, out of sight; none
  with no line turned; never for creative); it walks the line rapping and turns the wheel back over 2.5 s, standing at
  the wheel, then leaves and the wheel shows shut; watched it stands silent, looked away from it walks on; a player at
  the wheel: it waits and gives the line up; a chained wheel: rattled, left; someone at the stash door: it waits; struck
  it heaves 15 ticks then the blow lands on the head, chest or an arm, not deadly from full; its blows can kill
  through the health model (12 from full); killed by a player it drops the valve chain. `StokerTests.chain`: a chained
  wheel doesn't turn, unchained it does. `StokerTests.odds`: the rarity arithmetic.
- In game `scripts/qa stoker` (StokerQa): it comes up behind the player, turned round on it stands still (picture),
  meeting it puts it in the Codex, the turn at the wheel (picture, the animation reaching the client, the line dead),
  the chained wheel (picture, the state reaching the client), the heave (picture).
