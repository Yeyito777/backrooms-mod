# Undertow (Level 2, uncommon)

The flooded sumps' threat. Something drowned and grown long that lies face down on the floor under the waist-deep
water: a sodden grey-white torso, a heavy hairless head with swollen-shut eyes and a slack jaw, two long arms laid
out ahead of it with wide flat hands, the boiler-suit legs trailing like weed. Under 6 px tall, so it lies fully
under the water; from above it is a pale shape on the sump floor, if you look straight down at the right spot.

The one idea: the water itself is the tell. You wade in; after a while bubbles start breaking on the surface off in
the dark with a wet sucking gurgle, and the bubbles come toward you. Get out of the water and it is over. Stay, and
close in the bubbles stop for a beat, then the hands close on your shins and it pulls you flat under.

Files: `model.py` (parts and animations), `paint.py` (skin, spawn egg), `build.sh` (both plus the Java export).
Sounds: `tools/creaturesounds/undertow.py`. Code: `entity/Undertow.java`, `mixin/UndertowPoseMixin.java`,
`client/entity/undertow/`. Tests: `UndertowTests` (headless), `UndertowQa` (pictures, kicking free, Codex).
Pictures: `stage.png` (cube: lying, holding), `game-bubbles.png`, `game-held.png`, `game-free.png`.

## Model
- Hitbox 1.25 x 0.5, eyes 0.35. Torso 10x4x13, head 7x5x6 with a jaw, arms 9+9 long with 4x1x5 hands, legs 4x3x11.
  Skin 64x64.
- Animations: `lurk` (loop 5 s: barely there, fingers and legs drift), `walk` (1 s hand over hand; the renderer plays
  it in real time while it moves), `grab` (0.6 s: shoulders and head up, arms swing up, hands close), `hold` (loop
  1.2 s: the pull), `release` (0.6 s: back down flat).

## In the game
- It lies still in the water (no gravity games: it sinks to the floor and stays). Lurking, a lone bubble now and
  then (1 in 300 a tick) is all there is.
- A player wading (feet in water) within 16 blocks is noticed; 2-6 s later it comes: bubble pops on the surface over
  it and a gurgle every 0.8-1.25 s, moving at 1.2 blocks a second (a wading player makes ~2). It steers along a path
  to the player but never onto a cell without water; leave the water and it goes back to lying still.
- Within 1.8 blocks it stops and the bubbles stop for 12 ticks (the beat that says now); then, if the player is still
  within 2.3, it grabs (sound), and holds: the player's pose is forced to swimming on both sides (eyes under, air
  runs down), they are pulled to a hold point (into a deeper pit within 3 blocks if there is one), with a haul
  sound and bubbles.
- Ways out: leave the water when the bubbles come; outwade it; held, kick free (7 jump presses) or hit it twice. It
  lets go anyway after 20 s, then keeps off for 20 s.
- One life: air runs out at 15 s; the last ~5 s of a full hold are drowning hits on the lungs (Damage BREATH: x5).
  Headless: a whole player held the full time without kicking comes up alive with lungs 60; one with lungs at 30
  drowns. So it never kills from full health in one go, but a second hold on hurt lungs does.
- Health 30, knockback resistance 0.8, no drop, deals no direct damage. MONSTER category, not in peaceful.

## Spawning (Level2Spawner)
Every 30 s per player, after a 30 s grace on arriving, 40% chance, cap 1 within 64 blocks, only when the player is
in the FLOODED_SUMPS region: under water on the sump floor (lowest bed), 14-28 blocks off, out of their view.
Uncommon: 30 s / 0.4 = about one within 75 s of wading the sumps, never anywhere else. Headless: 20 of 20 tries in a
flooded sumps tunnel placed one; none for a player outside the sumps. (The rule reads real fluid, so it works as is
once the sumps hold water in the world.)

## Sounds (levelled against the drowned and liquid splashes)
gurgle1-3 (the coming tell: wet sucking, moving with it), grab1-2, haul1-2 (while holding), let_go1-2, hurt1-2,
death. Static drips and gurgles elsewhere in the sumps are fine; this one moves toward you.

## QA
Headless `scripts/test undertow`: it lies still at first; a wading player draws it within 15 s; it comes slower
than wading; standing still they are grabbed, held flat with eyes under and air falling; 7 jump presses break the
hold and they stand again; a second comes; out of the water it stops and never leaves the water; a whole player
survives a full hold with hurt lungs; weak lungs drown; spawning in and out of the sumps. `scripts/qa undertow`:
still water, bubbles coming, held under (client pose swimming, camera under water), kicked free with the jump key,
the Codex entry.
