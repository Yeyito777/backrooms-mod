# Hauler (Level 1, rare)

Level 1's verb is power, and the Hauler takes it back. A grey scavenger about 1.5 blocks tall, bent double under a
canvas sack, walking on its knuckles; long fingers for reaching into breaker boxes. In the dark all you see of it is
two pale pinpoints of eyeshine. Up to three of the fuses it carries poke out of the sack's mouth.

Files: `model.py` (parts and animations), `paint.py` (skin, eyeshine, spawn egg), `build.sh` (both plus the Java
export). Sounds: `tools/creaturesounds/hauler.py`. Code: `entity/Hauler.java`, `client/entity/hauler/`.

## Model
- Hitbox 0.8 x 1.6, eyes 1.3. Model 0.67 wide, 1.47 tall at rest.
- Animations: `idle` (head twitching round, the sack settling, fingers flexing), `walk` (a knuckle lope, the sack
  bouncing a beat late), `pull` (rears up at a box and works both hands in, yanking in turn), `shove` (1.0 s: rears
  back with both arms drawn for 0.55 s, then throws them forward).
- Glow: `hauler_eyes.png`, two eyeshine texels. Fuses `fuse_1..3` shown by the renderer by count.

## In the game
- It goes to a breaker box that has fuses in it (never a landing's or a lift's, never one with a player within 16
  blocks), throws the handle off (the district goes dark: the lamps sweep off, and a breaker clunk carries about 48
  blocks) and pulls one fuse every 1.5 s into its sack. Then it heads for the next box with fuses within 64 blocks.
  With 5 in the sack, or no box left near, it carries them off into the dark and is gone once 56 blocks from every
  player and out of sight.
- It never fights for them. A player in sight within 12 blocks (or 3 blocks out of sight, or a hit) makes it run to
  the darkest spot 14-22 blocks away. It runs at about 4.2 blocks/s with four fuses (a walk keeps up, a sprint
  catches it), a little faster as the sack empties.
- A player who keeps within 3.5 blocks of it for 2.5 s makes it drop a fuse; each hit knocks one out; killed it
  spills the lot plus a fuse of its own (loot_table/entities/hauler, killed by a player).
- Cornered (a player within 2.2 blocks it can't shake for 1.5 s, or it is stuck): it hisses and rears back for
  0.55 s, then shoves: a blunt blow to the torso (3, about a heart after armour of the body) with knockback, and runs.
- Health 14. Never in peaceful; the mob and monster spawning rules apply.

## Spawning (Level1Spawner rule, Hauler.RULE)
A try a minute per player at 1 in 20, while no Hauler is within 128 blocks. It is placed in front of a box with
fuses 24-96 blocks from the player, out of every player's sight. Boxes lit from the start (one district in eight)
put one in reach at 0.72 of spots (HaulerTests.odds): 60 / 20 x 0.72 = about 2 an hour, more once the player has
lit districts of their own (rare: "Seldom seen").

## Sounds (tools/creaturesounds/hauler.py)
chitter (ambient while working or leaving; a higher one when it bolts), jingle (fuses clinking in the sack while
it moves, louder the fuller; and the clink of one dropping), rummage (at a box), hiss (the 0.55 s before a shove),
shove, hurt, death (a rattling breath and the sack spilling). The box's own breaker clunk and fuse-out sounds play
when it works one.

## Tests
- Headless `HaulerTests.behaviour`: natural spawning (20/20 at a box 24-96 off, out of sight; never for creative;
  never a landing's or lift's box); it throws the handle (district dark) and pulls each fuse 1.5 s apart; runs when
  seen; runs 3-5.4 blocks/s with a full sack; kept on its heels it drops a fuse; a hit knocks one out; cornered it
  winds up 11 ticks and shoves the torso for under three hearts; killed it spills sack + 1. `HaulerTests.odds`: the
  rarity arithmetic.
- In game `scripts/qa hauler` (HaulerQa): at the box (picture), the district dark and only its eyes (picture), the
  fuse count reaching the client, the full sack (picture), the Codex, and it runs.
