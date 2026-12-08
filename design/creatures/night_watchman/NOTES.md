# Night Watchman (Level 1, legendary)

A tall hooded watchman walking a round of the breaker boxes with a bull's-eye lantern held out in front of it. In
Level 1 the dark is the pressure and light is safety; the Watchman's light is the one light that hunts. One idea: its
light finding you is the danger.

Files: `model.py` (parts and animations), `paint.py` (skin, glow layer, spawn egg), `lantern.py` (the drop's sprites),
`build.sh` (model, skin, Java export). Sounds: `tools/creaturesounds/night_watchman.py`. Code: `entity/NightWatchman.java`,
`item/WatchmansLanternItem.java`, `client/entity/night_watchman/`. Tests: `NightWatchmanTests` (headless:
`scripts/test night_watchman`), `NightWatchmanQa` (`scripts/qa night_watchman`).

## Model
- Hitbox 0.7 x 2.6, eyes 2.3; about 2.7 tall drawn. A long dark-navy oilskin watch coat with a shoulder cape, two rows
  of dull brass buttons and a small badge; a deep hood whose opening is black all the way in (no face, even lit); dark
  gloves; black boots. The right arm is held out in front, a blackened-tin bull's-eye lantern hanging from the fist,
  its round lens forward; the left hand carries a short rubber truncheon.
- Glow layer: only the lens. In the dark you see a warm point of light and the pool it throws, and the figure only
  where its own light falls on it.
- Animations: `idle` (lantern settling on its bail, hood turning), `walk` (slow strides, lantern swinging), `sweep`
  (searching: the lantern arm swings left and right), `found` (1.6 s, holds: lantern lifted at you, the other arm
  pointing), `clock` (at a station: lantern up to the pillar, the left hand turns a key), `windup` (truncheon over the
  shoulder, holds), `strike`. The renderer turns the lantern arm with the head, so the lantern points where the beam does.

## In the game
- Light: real light through `Lights.carry` (a small hook added for non-player carriers): a glow of 12 round the
  lantern and a beam pool of 13 where it looks (22 blocks), moved only when the cell changes. Burnouts burn in it and
  sanity reads it like any other light.
- Round: the breaker pillars of a 2 x 2 block of districts, walked in order at about 1.5-2 blocks a second; at each it
  stops, lifts the lantern to the box and turns a key (a ratchet and a clunk). The beam swings slowly about 25 degrees
  either side, tipped at the floor ahead, so it sweeps across aisles as it goes. Long legs it can't path in one go it
  takes a leg at a time; a station it can't reach at all it skips.
- Finding you: down the beam's cone (about 18 degrees either side, 22 blocks) with a clear line, or anyone within 3
  blocks. It stops, lifts the lantern at you, points, and blows its whistle (played at volume 6: heard about 100
  blocks off) unless it whistled in the last minute.
- The whistle calls the dark's things: every Burnout within 48 blocks heads for where you stand, and while fewer than
  three are about one or two more come out of the dark round you (respecting the spawn rules). They can't step into its
  light, so they gather at its edge; the moment you leave the beam for the dark, they are there.
- Then it comes at a walk (about 3.3 blocks a second: a walking player slowly pulls away, a sprinting one easily),
  keeping the beam on you. In reach (2.5) it raises the truncheon (16 ticks) and brings it down: blunt, 6, to the
  head, torso or an arm; stepping back during the wind-up makes it miss; 2 s between swings. Never kills from full.
- Escape: get out of its light. Out of its beam for 2.5 s (behind a rack, a pillar, a wall, a closed door) it has lost
  you: it walks to where it last saw you, sweeps the lantern round for 12 s, and goes back to its round. Found again
  within the minute it comes without whistling.
- 90 health, 4 armour, mostly no knockback; hitting it makes it come for you.
- It stays loaded out to 128 blocks from players, so turning back toward the light you saw finds it.

## Drop: the Watchman's Lantern (legendary)
Killed by a player it drops its lantern, open. Held in either hand or worn in the Light slot it lights round you at
14 (`Lights.WATCHMANS_LEVEL`, brighter than any lantern) and never runs out; use slides the shutter shut or open (no
light when shut). Why this and not more: light is Level 1's currency (fuses buy it, the Burnout dies in it, sanity
drains without it); a lamp that never runs out is the best thing the level can give, but it doesn't power a district,
open a lift or keep anything else away, and the shutter lets you choose to hide.

## How rare (the arithmetic)
`Level1Spawner` rule: a try every 1200 ticks (1 minute) per player at 1 in 200 (`NightWatchman.PERIOD`, `CHANCE`), only
while the player is 200+ blocks from where they came down into Level 1 (`Level1Spawner.fromArrival`) and none is in
the level. Placement (open floor 36-56 blocks off, out of sight, on a round of the 2 x 2 districts round the player's
own, so its round passes them) found a spot 30 of 30 tries in an open district (`NightWatchmanTests.spawning`); racks
and cages leave fewer open cells but still most. So one per ~200-220 minutes of Level 1 play away from the arrival:
about 3.3-3.7 hours, none near it.

## Sounds (tools/creaturesounds/night_watchman.py, levelled against vanilla)
step (4, heavy boots on concrete), creak (3, the lantern on its wire bail: heard ~40 blocks, the first thing you hear),
whistle (a pea whistle: two short blasts and a long one), clock (a key into a watchman's clock, ratchet, clunk), windup
(coat cloth and leather), strike (a rubber truncheon thud), hurt (3), death (it slumps, the lantern lands and rolls).
The item: shutter open / close (a tin shutter sliding round the lens and catching).

## Tests
Headless (`NightWatchmanTests`, 29 checks): spawning refuses within 200 blocks of the arrival, the rule's gates, one
at a time, placements 36-56 blocks off and out of sight on a round that takes in the player's district, the whistle
brings Burnouts out of the dark; in a dark district its lantern and beam are real block light (12, 13), it walks its
round slowly to the breaker pillar and clocks in, its beam finds a player 14 blocks ahead, it stops and whistles, a
Burnout 36-46 blocks off turns toward the player, it comes and strikes the head/torso/arms without killing, a step back
in the wind-up makes it miss, shut away out of its light it loses the player, searches and goes back to its round.
`DropsTests`: 100 killed by a player drop 100 lanterns. In game (`NightWatchmanQa`): its light reaching the client,
seen down the dark; the lantern lifted at you; close up; killed it drops the lantern; held, the lantern lights at 14,
shut it gives none; its Codex page.
