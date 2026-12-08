# Custodian (Level 0, legendary)

A night janitor far too tall for the building, pushing a yellow mop bucket down the halls on a round of its own. You
hear it before you see it: the bucket's caster squeaking somewhere a long way off, a slosh now and then. One idea: it
cleans, and blood is a mess. A clean player can walk right past it; a bleeding one is followed, by their own trail.

Files: `model.py` (parts and animations), `paint.py` (skin and spawn egg), `key_ring.py` (the drop's sprite),
`build.sh` (model, skin, Java export). Sounds: `tools/creaturesounds/custodian.py`. Code: `entity/Custodian.java`
(with the blood trail, `Custodian.Trail`), `client/entity/custodian/`, QA `CustodianQa` (`BACKROOMS_QA=custodian`).

## Model
- Hitbox 0.9 x 2.9, eyes 2.5. Straight it would stand about 3.3; the back is bent 30 degrees so the head (a long pale
  face under a dark peaked cap) hangs forward under the ceiling. Faded grey-green coveralls with a pocket and a name
  patch nobody can read, work boots, long pale hands on the bucket's push bar, a brass key ring on the belt. The
  bucket (14 x 11 x 13 px, casters, a grey wringer, a steel push bar) rolls about a block ahead of it; its right
  hand also holds the mop, whose head sits in the wringer.
- Animations: `idle` (resting on the bar, a slow breath, head turning a little), `walk` (long slow strides, keys
  swinging), `notice` (1.2 s, holds: straightens a little, head up and turning), `mop` (loop: the mop out of the
  bucket swabbing the floor beside it, side to side), `windup` (1.0 s, holds: mop up and back over the shoulder),
  `strike` (0.6 s, from the windup pose: down in front of it, then back to the bar).
- No glow: in the dark you only hear it.

## In the game
- Route: it pushes the bucket along straight runs of floor (up to 14 cells, needs three clear blocks over the
  floor), mostly carrying on the way it was going, turning at the ends of halls or now and then at a side way, at
  0.62 x 0.34 speed (about 1.4 blocks a second; a mob's pace goes with the square of its speed). Wheels squeak every 18-27 ticks while it moves (played at volume 3,
  so they carry about 48 blocks, into the fog); the bucket sloshes every 4-8 s.
- Cleaning: dropped items it rolls over (its box and the bucket's block ahead) go into the bucket, saved with it and
  spilled when it dies. Soaked carpet and puddled carpet under it and the bucket dry to plain carpet, so a flooded
  region shows its round as a dry stripe.
- Blood: `Custodian.Trail` keeps a spot of blood where a bleeding player's feet are (external bleeding above
  0.004 L/min, the same line Afflictions drips at) every 2 blocks they move, or every 3 s standing still; spots last
  3 minutes. Nothing new is drawn: the drips are what the player sees. A spot within 20 blocks turns it off its
  route: it stops and lifts its head (24 ticks, a wringer creak and a long breath out), then follows the nearest
  spot, swabbing each one it reaches for 8 ticks, at full speed (about 3.7 blocks a second between spots, slower
  over the whole trail). A bleeder it can see within 10 blocks: it leaves the trail and comes straight on. Within 2.6
  blocks it raises the mop (20 ticks, a dripping lift and a groan) and brings it down (8, blunt, to the head, torso
  or an arm, which can break or concuss but bleeds only a little); stepping out of reach during the wind-up makes
  it miss; 1.8 s between swings.
- Escape: a walking player slowly pulls away from it, a sprinting one easily, but the trail still leads to you. Stop
  the bleeding (dress the wound; the health system's dressing cuts bleeding by 85%) and you are clean: it mops up
  what is left of the trail and goes back to its route, and will pass right by you.
- Hitting it makes you a mess to it for 30 s whether you bleed or not. 120 health, 6 armour, no knockback: killing
  it is a real fight.
- Drops: when a player kills it, its **Key Ring** (legendary, new item) and 2-4 cloth scraps; always, everything in
  its bucket.
- Key Ring: used on any of Level 0's locked doors (exit sign or not) it works like a keycard (the door stands open
  30 s, anyone who steps in goes down) and is never used up. Why this and not more: leaving always goes one level
  down, so a Level 0 key can't break the rest of the run; it is a sure way out of Level 0 from any of its locked
  doors (5% of one-wide doorways, against the 3.5% with a sign a keycard needs), for a whole group, at once or one
  by one.
- It stays put out to 96 blocks from players (vanilla would let a monster wander off at 32), so turning back for
  the squeak you just heard finds it.

## How rare (the arithmetic)
`Level0Spawner` rule: a try every 1200 ticks (1 minute) per player, chance 1 in 200 (`Custodian.PERIOD`,
`CHANCE`), only if the player is at least 200 blocks (horizontally) from Level 0's spawn column and no Custodian is
alive anywhere in the level. Expected: one per 200 minutes of play spent out past 200 blocks. A placement needs open
floor 26-40 blocks off, out of the player's sight, with a run of hall to push along toward them; it finds one about
9 tries in 10. So about one per 3.5-4 hours of play away from the spawn, and none near it. It is placed on a route
heading roughly the player's way so its squeak reaches them.

## Sounds (tools/creaturesounds/custodian.py, levelled against vanilla)
squeak (4 variants, a dry caster catching and slipping), slosh (3), notice (wringer creak, water squeezed out, a long
breath out), swab (3, a wet mop on carpet), gulp (something dropped into the bucket), windup (1.0 s, the mop lifted
dripping, a strained groan), strike (a heavy wet thwack), hurt (3, a grunt and the handle rattling), death (it goes
down, the bucket goes over and spills, one last squeak of a wheel).

## QA
`BACKROOMS_QA=custodian` (`CustodianQa`, also in `BACKROOMS_QA=creatures`) checks in the running game: natural
spawning refuses near the spawn, places one out of sight 26-40 blocks off out past 200 blocks, and never a second;
in a test hall it pushes its bucket along, squeaking; a clean player close by is ignored; a dropped item goes into
the bucket and soaked carpet dries; a bleeding player's trail turns it, it follows it swabbing the spots up, raises
the mop and strikes without killing; stepping back during the wind-up makes it miss; when the bleeding stops it
mops up the rest and goes back to its route and leaves the clean player beside it alone; hitting it makes it come
for you; killed, it drops the key ring and spills the item it swallowed; the key ring opens a locked door without
a sign and isn't used up, where a keycard can't; its Codex page. DropsQa: 100 killed by a player drop 100 key rings.
