# The Plumber (Level 2, legendary)

A long, stooped figure in a sweat-dark canvas boiler suit and a leather apron that walks one of a sector's three steam
lines by touch, its left hand flat on the pipe overhead, a pipe wrench in its right. It has no face: under the peak of
its cap sits a round pressure dial with a red needle. One idea: it hears you through its line, and when the tapping
stops it has heard you.

Files: `model.py` (parts and animations), `paint.py` (skin, spawn egg), `wrench.py` (the drop's sprite and item
JSON), `build.sh` (model, skin, sprite, Java export). Sounds: `tools/creaturesounds/plumber.py`. Code:
`entity/Plumber.java`, `item/PlumbersWrenchItem.java`, `client/entity/plumber/`, hooks `Level2Pressure.turnLine` and
`Level2Pressure.patch`. Tests: `PlumberTests` (headless: `scripts/test plumber`), `PlumberQa` (`scripts/qa plumber`).

## Model
- Hitbox 0.8 x 1.95, eyes 1.75 (under a line's pipe, which hangs about 2.25 over the floor: creatures taller than 2
  can't path under it); drawn 2.3 to the raised palm, which rests on the pipe. Long legs, a stoop of 14 degrees, the
  head pushed forward on a long neck, the cap's peak over the dial. Wrench: red-painted handle, black tape grip, steel
  hook and heel jaws, the knurled nut.
- Animations (keyframes add to the rest pose): `idle` (breath, the head tipping to the iron, the needle trembling at
  its stop), `walk` (long slow strides, the palm sliding along the pipe), `tap` (the wrench up to the pipe, two knocks),
  `listen` (still, the side of the head to the pipe, the needle climbing into the red; holds), `found` (one hard blow
  on the pipe, the head coming round), `windup` (the wrench drawn back low across its right side: the ceiling is too
  low to raise it), `strike` (swept across), `patch` (both hands up, winding a wrap round a joint).

## In the game
- It walks its line (the layout's route of the line, inlet to valve and back) under the pipe at about 1.5 blocks a
  second, knocking twice on the pipe every 5 blocks (heard about 35 blocks off). Movement is steering along the route,
  not pathfinding, so it never leaves the line's centre (measured: 0.0-0.1 blocks off).
- An unpatched cracked joint on its line it stops at and wraps for good (`Level2Pressure.patch`): its line is safer
  after it has passed. Players see freshly wrapped joints.
- Hearing (it is blind): anyone within 3 blocks; a player under its line (within 2.7 of the pipe's run) within 20
  blocks walking, 28 sprinting, who isn't sneaking and has moved a step since 4-8 ticks ago. Sneaking or standing still
  you are not heard beyond 3.
- Heard: the tapping stops, it goes still with its head to the pipe (1.5 s, the needle climbs), then one hard clang on
  the pipe heard ~80 blocks (not again within a minute: found again soon after it just comes), then it comes along the
  line to where it last heard you at about 3 blocks a second (a walking player pulls away).
- In reach (2.4) the wrench is drawn back (18 ticks, the time to step back) and swept: blunt, 7, to the head, torso or
  an arm; 2 s between. One blow never kills from full; standing and taking them kills in about 9 (headless).
- Ways out: step off its line into a tunnel without its pipe (it never leaves the line: it stands at the junction and
  after 5 s unheard goes back to its walk), sneak away, outwalk it, or turn and fight (80 health, 4 armour).
- Hitting it makes it listen for 6 ticks and come.

## Drop: the Plumber's Wrench (legendary)
Killed by a player it drops its wrench. Used on any pipe of one of a sector's three lines (a red, yellow or blue
painted pipe or a cracked joint), it turns that line live or dead from where you stand, exactly as a valve key would at
the line's wheel (`Level2Pressure.turnLine`); the clang rings down the pipe, the wheel and needles follow. Grey pipe
carries nothing. One turn a second, never wears out. Why this: the boiler puzzle is walking each line out to its valve
and back past its jets; the wrench lets you set a line from under any stretch of it. It does not open the boiler room
by itself (the lines still have to be full, and their joints still jet), and the overseer's master valve (legendary
exit) and things lane's gate-valve handle stay their own things.
The price (the owner's Level 0 bar: help that costs you comfort): every knock rings the whole line, and a Plumber
walking that line within 96 blocks hears it as plainly as a footstep under it and comes (`Plumber.ring`). Another one
turns up every few hours, so turning a line from afar is also telling its line where you are.

## How rare (the arithmetic)
`Level2Spawner` rule: a try every 1200 ticks (1 minute) per player at 1 in 200 (`Plumber.PERIOD`, `CHANCE`), only while
the player is 200+ blocks from where they came down into Level 2 and none is in the level. Placement (under one of the
player's sector's three lines, 32-60 blocks off, out of sight, walking toward them) found a spot 30 of 30 tries
(`PlumberTests.spawning`). So one per ~200 minutes of Level 2 play away from the arrival: about 3.3 hours, none near it.

## Sounds (tools/creaturesounds/plumber.py, levelled against vanilla)
tap (3, one knock of the jaw on an iron pipe with the pipe's ring and the tunnel's echo; played twice a beat apart),
clang (one hard blow on the pipe, long ring), step (4, heavy wet boot), scrape (2, the jaw dragging on concrete),
wrap (tape torn off a roll and wound round, pulled tight), windup, strike, hurt (3, a hiss of steam from its collar and
a metal groan), death (a long hiss running out, the wrench landing, the dial's glass cracking).

## Tests
Headless (`PlumberTests`, 31 checks): spawning refuses within 200 blocks of the arrival, the rule's gates, one at a
time, placements 32-60 off, out of sight, under a line; it knocks on the pipe walking its line slowly, wraps the open
joint, keeps under its pipe; a sneaking player 10 blocks off under its line isn't heard, a walking one is (still,
clang, comes); it strikes the head/torso/arms without killing from full; a step back during the wind-up makes it miss;
a player in a side tunnel is given up and it never leaves its line; its blows kill in about 9; the wrench turns a line
from its pipe and back, a Plumber down the same line hears the knock (one on another line doesn't), and grey pipe
turns nothing. `DropsTests`: 100 killed drop 100 wrenches. In game
(`PlumberQa`): walking its line toward you, listening, close up as it comes, its Codex entry, the wrench dropped and
knocked on the pipe in first person turning the line, its Codex page.
