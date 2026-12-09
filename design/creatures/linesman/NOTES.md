# Linesman (Level 1, epic)

The thing that lives on the warehouse's power cables. It hangs upside down from the ceiling by four long limbs of
black cable, each ending in a lineman's climbing gaff hooked over the line. From where they meet hangs a spine of
stacked brown porcelain insulators, and at its bottom, head down, a bell of old aqua glass with a dim arc burning in
it: in the dark that bell is all you see of it. Two leads hang from the bell with bare copper clamps on their ends.

Files: `model.py` (parts and animations), `paint.py` (skin, glow, arc, spawn egg), `build.sh` (both plus the Java
export). Sounds: `tools/creaturesounds/linesman.py`. Code: `entity/Linesman.java`, `client/entity/linesman/`.

## Model
- Hitbox 1.0 x 3.0 with its top at the ceiling (it hangs; it is placed, not moved: no physics or gravity on the
  line). Model 1.14 wide, 3.11 tall.
- Animations: `idle` (swaying, gaffs shifting), `walk` (hand over hand along the line, diagonal pairs of gaffs in
  turn), `lower` (1.0 s, holds: lets its body down, the bell tips toward you, the leads spread a block lower),
  `discharge` (0.5 s: the leads snap down and back), `fry` (1.5 s, holds: locked rigid and shaking).
- Glow: `linesman_glow.png` (the dim arc in the bell, always). `linesman_arc.png` (bell and clamps white-blue)
  flickers while it lowers, flashes at the discharge and stutters while it fries.

## In the game
- It comes to a player standing in a lit district (not a landing or a lift). A hum in the cables runs ahead of it,
  every 2.5 s, carrying about 48 blocks. It starts 12 blocks outside the far side of the district and crawls in
  along the lamp line nearest the player at 2 blocks/s.
- Every lamp row it crosses pops: the lamp under it first, then outward along the row a lamp every 2 ticks, each
  with a pop and sparks. So the dark comes across the district toward the player a row every 3 s (about 20 s for a
  district). Out the far side, the district's breaker clunks off (its fuses stay in).
- Then it hunts the dark district from the ceiling for 40 s (10 s once nobody is left in it), following the nearest
  player at 2.4 blocks/s, slower than a walk. Over a player (within 1.2 blocks) it buzzes and lowers itself for
  1.1 s, then discharges into anyone still within 1.8 blocks: a burn to the head or torso (6, not deadly from full).
  3 s before it can do it again. A player who keeps moving is never under it. Then it leaves along its line and is
  gone once 48 blocks from every player. Leaving its district ends the hunt (it doesn't follow you out).
- The way to beat it is the power verb: the district's power coming back on while it is on the district's lines
  (throw the breaker back on after it trips, or off and on while it is still popping) runs the current through it.
  It locks up and convulses for 1.5 s, lets go, falls and dies, and the kill is the player nearest the box's.
  Weapons reach it too (health 60, armour 6), mostly when it lowers itself.
- Drops the master fuse (epic: fills every socket of a box on its own) and 1-2 fuses
  (loot_table/entities/linesman), and 30 experience.
- Never in peaceful.

## Spawning (Level1Spawner rule, Linesman.RULE)
A try a minute per player at 1 in 6, only while they stand in a lit district away from the landings and lifts (light
draws it), one in the level at a time, and not again for that player for 30 minutes. One comes every 30 + 6 / s
minutes, s the share of play spent in such districts. Districts lit from the world's start are 10% of Level 1
(LinesmanTests.odds): s = 0.1 gives one every 90 minutes; a player who works the breakers and keeps to districts
they lit (s = 0.2-0.3) meets one every 50-60 minutes. About one an hour: epic.

## Sounds (tools/creaturesounds/linesman.py)
hum (the cables thrumming at mains pitch, a slow swell: its long-range tell), pop (a lamp blowing: a pop, a spit of
arcing, glass tinkling down), crawl (a gaff knocking and scraping along the cable tray), buzz (climbing for the 1.1 s
it lowers: time to step out), zap (a cracking arc and a thump), fry (a locked, rising arc-scream with crackle),
hurt (a porcelain knock, a buzz hiccup), death (the glass bell breaking on the concrete, the hum dying away).

## Tests
- Headless `LinesmanTests.behaviour`: natural spawning (outside the district, at the ceiling, on the player's lamp
  line; never for creative; never a landing's district); every lit lamp pops, row after row toward the player, over
  ~20 s; the breaker trips at the far side; over a still player it buzzes 22 ticks then burns the head or torso, not
  deadly; moving off during the buzz isn't hit; the breaker back on fries it, it falls, dies, drops the master fuse and the
  experience (the kill is the thrower's); the district has power again; with nobody in its district it leaves and
  is gone. `LinesmanTests.odds`: the rarity arithmetic.
- In game `scripts/qa linesman` (LinesmanQa): on the ceiling of a lit district with the dark behind it (picture), the
  crawl animating, the Codex, the trip, lowering over the player in the dark (picture, the mode reaching the client),
  the discharge missing a player who stepped out, the breaker back on frying it (picture), and it dies.
