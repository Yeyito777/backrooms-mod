# Shelf crawler (Level 1, uncommon)

A long, blind, dusty-grey thing that lies flat along the tops of the warehouse racks: a 6 x 4 x 16 px body with a
ridge of spine, a small eyeless head with a mouth slit, and four long limbs (upper arm 12-14 px, forearm 17-18 px,
three 5 px fingers each) folded along the shelf edge. It never sees you; it hears you coming down the aisle, gets
ahead of you along the rack tops and waits over the aisle. When you are almost under it the top shelves rattle
hard and dust comes down over the spot; 1.5 s later it drops. The way out is the telegraph: stop and back off, go
round by the next aisle, run straight through, or put a light on it.

Files: `model.py` (parts and animations), `paint.py` (skin, spawn egg), `build.sh` (both plus the Java export).
Sounds: `tools/creaturesounds/shelf_crawler.py`. Code: `entity/ShelfCrawler.java`, `client/entity/shelf_crawler/`.
Tests: `ShelfCrawlerTests` (headless), `ShelfCrawlerQa` (pictures, Codex).

## Model
- Hitbox 1.0 x 0.9, eyes 0.7, shadow 0.6. Texture 64 x 64. The forearms carry `inflate` 0.02 at the elbow.
- Animations: `perch` (loop 5 s: flat on the top, limbs folded along the edge, the fingers now and then curling
  over it), `walk` (0.8 s, a slow four-limbed crawl), `rattle` (loop 0.2 s: gripping the shelf and shaking it),
  `drop` (held: limbs flung out), `swipe` (0.6 s rake with a forelimb), `recoil` (0.6 s jerk back from light).

## In the game
- States: perched, rattling, dropping, on the ground, climbing. Perched and rattling it has no gravity and stays
  on the rack-top cells (a shelf below, two clear cells above).
- Perched in a district without power, with a survival player within 24 blocks, it plans every 1.5-2.5 s: the
  rack-top cell whose drop spot (the aisle floor beside it) is nearest where the player will be (their position
  plus their heading times 7 blocks), but at least 6.5 blocks from them, so it is ahead and never on top of you.
  It creeps there along the tops (0.12 blocks/tick) and leaps aisles up to 5 wide, creaking as it goes.
- In place over the aisle, it waits (no re-planning while the player is within 12 of the spot). When the player
  is within 5.5 blocks of the spot and coming toward it (or within 2.5), the rattle starts: 30 ticks of hard
  shaking, a loud rattle sound and dust falling over the spot.
- At the end of the rattle it drops only if the player is within 2.5 blocks of the spot (flat). Otherwise it
  stays up, and tries again elsewhere after 5 s. The drop aims where the player will be when it lands (their
  motion times the fall time, about 10 ticks from a 4-shelf rack), kept within 2.5 blocks of the spot. It swings
  out over the aisle and falls.
- Landing within 1.4 blocks of a player: 5 damage, blunt, on the head, torso or an arm. From full health that is
  a quarter of the bar; never a one-shot. Then 14 ticks sprawled (time to get away), then on its feet it chases
  slowly (speed 0.3) and rakes with a 8-tick wind-up (3 damage, cut, torso or an arm). After 3.5 s, or with the
  player 10+ blocks off, or under light, it climbs the nearest dark rack top within 6 blocks and goes back to
  waiting, 15 s before it tries again.
- Light: 7 or more on it (its cell, the one above, the cells round it less 1, so a flashlight's pool counts)
  while perched or rattling and it recoils, abandons the drop and creeps off along the tops to the farthest dark
  (5 or less) top within reach; with none, it leaves (gone once nobody is near or looking). A hit while it is up
  does the same. It never targets a player standing in a powered district.
- Health 18. Killed by a player: 3 in 8 rope, 2 in 8 duct tape; a fuse 25% (more with looting).

## Spawning (Level1Spawner)
A try every 600 ticks (30 s) per player, 35% of the time, while none is within 64 blocks (cap 1). It looks 16-32
blocks off for a dark (5 or less) rack top in a RACKS district without power, 32+ blocks from the arrival point.
Headless: 29 of 30 tries from a dark racks district found a top. Racks are about a third of districts (`Level1Layout.kind`; the AISLES shape always racks).
A high bay's racks are 7 shelves: their tops are 8 over the aisle floor and it drops from there too (a fall of about
13 ticks; same 5 damage).
So in a dark racks district you have one somewhere near within about 30 / 0.35 = 86 s on average, and never more
than one; open floors, cages, lit districts and the arrival never have one. Uncommon: most rack walks meet one,
you rarely see two in a session's hour unless you live in the racks.

## Sounds (levelled against vanilla references, as the other creatures)
creak1-3 (shelving creaks under it as it creeps, quiet), tap1-3 (rare finger taps on steel while it waits),
rattle (1.55 s of shelving shaken hard, loud: the telegraph), drop (a scrape and rush), land (a heavy thud),
swipe (a rake), recoil (a hiss), hurt1-2, death.

## QA
Headless `scripts/test shelf_crawler`: natural tops only on dark racks tops; it creeps into place ahead of the
player; a walk on sets the rattle; it drops 30 ticks later and hits for 5, not more; it climbs back up; stopping
and backing off at the rattle keeps it up; sprinting through isn't caught; a light on it during the rattle makes
it recoil and creep 5+ blocks off with no drop; with the district's lamps on, no rattle and no drop.
`BACKROOMS_QA=shelf_crawler`: pictures perched in the dark and lit, the rattle, on the floor after the drop; the
Codex entry.
