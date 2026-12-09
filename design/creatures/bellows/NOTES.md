# Bellows (Level 2, epic)

A great pleated sack of grey-pink hide grown into the end of a long dead-end tunnel, filling it wall to wall and nearly
floor to ceiling, a snout of off-white gristle rings at chest height pointing down the run. It doesn't move. It
breathes. Level 2 is pressure in pipes; the Bellows is pressure with a body.

Files: `model.py` (parts and animations), `paint.py` (skin, spawn egg), `item.py` (the air bladder's sprite),
`build.sh` (model, paint and the Java export). Sounds: `tools/creaturesounds/bellows.py`. Code: `entity/Bellows.java`,
`client/entity/bellows/`, `item/AirBladderItem.java`.

## Model
- Hitbox 2.6 x 2.25; model 2.75 wide, 2.25 tall, 2.3 long: six folds (three big, three set back in shadow), a front
  board of hide, three cartilage rings narrowing to a puckered lip. No glow: in the dark you hear it, you don't see it.
- Animations: `idle` (6 s loop: the folds easing a pixel in and out, the lip twitching), `draw` (3 s, holds: every
  fold opens, the sack lengthens, the big folds swell, the mouth gapes), `blast` (1.4 s: the folds slam shut, the snout
  kicks and shudders), `choke` (2 s: heaving against the patch), `death` (1.6 s: it sags shut, the snout droops to
  the floor). It doesn't tip over when it dies.

## In the game
- It sits at a dead end: a plain node with one way out whose tunnel runs straight at least 22 blocks, no line
  overhead. Its blast runs the length of that straight run, up to 40 blocks (`reach`).
- The tell: a slow, huge, leathery breath every 6.5 s or so, carried about 56 blocks: heard down the tunnels long
  before it is seen, a puff of steam drifting from the snout.
- A survival player in its line (down the run, within reach, in clear view of its mouth) for 0.4 s gets the draw:
  3 s of a rising inhale, the tunnel's dust streaming toward it, a pull on the player (walking away still wins). Then
  it holds its breath (0.7 s) and blasts: a front of scalding steam runs down the run at 28 blocks/s and burns
  (head, chest, arms; the scalded damage type the heat suit and steam mask read) and throws whoever it meets: 9 at its
  mouth down to 1.5 at the far end. Not deadly from full health even at its mouth; deadly if you keep taking it.
- After a blast it hangs slack for 8.5 s, wheezing: the window to walk up to it.
- Ways past it: stay out of its line (a side tunnel, round the corner, out of reach); stop its mouth with a pipe patch
  (any time but mid-blast: walk up while it is slack, or run at it while it draws), and it heaves against the patch
  for 2 s and dies; or beat it down (health 60, armour 2) between breaths: struck at rest, it wakes and draws at once.
- It goes away once no survival player has been within 64 blocks for 2 minutes.
- Killed (choked or beaten) by a player: the air bladder (epic) and 30 experience. Never in peaceful.

## The air bladder
Its lung, full of its warm, stale breath. Out of air (under water: the flooded sumps, the storm-drain outfall), a
squeeze fills the lungs again; six squeezes. The trade-off: it is the inside of that thing you're breathing, and every
breath of it costs 0.12 sanity (as much as 72 s in the dark).

## Spawning
A try a minute per player in Level 2 at 1 in `CHANCE`, after their first 5 minutes down, while no Bellows is within
160 blocks of them. It seats itself in a dead end 24-80 blocks off, out of everyone's sight and not with anyone
already in its line. See `Codex.CREATURE_RARITY` and `BellowsTests.odds` for the rate arithmetic.

## Sounds
`breath` (the tell), `draw`, `blast`, `slack`, `choke`, `hurt`, `death`, `bladder` (the item); all made from scratch
by `tools/creaturesounds/bellows.py`, levelled against vanilla mob sounds.

## Tests
`BellowsTests` (headless): spawning, out of line/out of reach/creative left alone, the draw and blast and slack, burns
on the allowed parts and not deadly from full, enough blasts kill, struck at rest it draws, the pipe patch chokes it
and it drops the bladder, the bladder's breath, the odds. `BellowsQa` (client): the breath, the draw and blast
reaching the client, the choke, screenshots.
