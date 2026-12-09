# Level 1 play-through

The goal from the foundation: a careful first-timer gets from the arrival to the freight lift in 15-25 minutes and
finds the way without a wiki. This is how that is measured and what was tuned to get there.

## How it is played

`scripts/test playthrough` (any seed: `--seed N`) drops 12 first-timers into Level 1 from Level 0, each in its own
sector (arrivals 4000 blocks apart), with mobs, sanity, thirst, hunger, health and loot all running as in the game,
for at most 40 minutes each. The bot is `gametest/server/FirstTimer`; its javadoc lists exactly what it knows, sees
and does. In short: it knows nothing of the layout, reads the note by the arrival and every note it finds, sees
only what is in line of sight and lit (or within 7 blocks in the dark, the lift's amber beacons from 64), walks at a
player's pace (4.3 blocks/s, creeping in the dark, stopping to look around, 5 s per container, 8 s per note), holds a
light in the dark, runs to light when hurt, rests in light when sanity is low, bandages deep burns, drinks and eats,
and takes from containers only what it has a use for.

Per bot: `build/playthrough/seed-S-bot-N.txt` (timeline: every container and what was in it, notes read, fuses,
hits, rests, a status line every 2 minutes); one JSON line per bot in `build/playthrough/runs.jsonl`. Checks: at
least two thirds get out, few die (at most one in six), and the median over all bots (a bot that never left counts
as slowest) is 12-28 minutes.

`scripts/qa playthrough` plays one first-timer in a real client (tick sprint between milestones) and screenshots
each milestone (`build/qa/*playthrough-MMSS-<what>.png`: notes read, the first containers, hurt, resting, fuses
pulled, the lift seen, powered, the car, and a view every 2 minutes); its run log is copied to
`build/qa/playthrough-runlog.jsonl` for `tools/runlog/summary.py`.

The bot is faster than a person: it never gets lost, never doubles back by mistake, remembers every container it
saw and paths to it perfectly. So the bot's band is a little lower than the person's: a bot median of 12-18 minutes
is a careful person's 15-25.

## Results

Seeds 0-2, 36 bots (12 a seed), on the loot and notes as shipped:

| | |
|---|---|
| Out | 31 of 36 (86%); 5 died (14%), all of burns after 100-300 Burnout hits in a mostly dark run with no light found; none stuck |
| Time out | median 13.7 min (all 36, the dead counted as slowest), range 4.6-36 |
| Lift first seen | median 3.6 min: the FREIGHT arrows and the roof beacons find it |
| Containers opened | median 58 |
| Time in the dark | median 10%; lowest sanity median 0.94 |
| Pulled fuses from a lit breaker | 7 of 36 (after reading the spare-fuses note) |

The lift is found early; the fuses are what take the time, which is the level's verb (power). Runs that leave in
under 5 minutes are ones whose arrival is near the lift with two fuses close by (loot is fixed per world seed).
Light decides survival almost alone: a bot that never finds a glowstick or flashlight spends most of the run in
the dark and the Burnouts wear it down; one that carries light is rarely touched. A trial with a guaranteed
glowstick on the camp pallet gave 0 deaths but 0% time in the dark (the dark stopped mattering), so it was not kept.

## What was tuned and why

| Before | After | Why |
|---|---|---|
| Fuses in about one container in 7 (racks 1 in 2 in the Machine hall); bots held 3-34 fuses and left in 4 min | Own pool per table (`tools/level1loot/gen.py` FUSE): 1.2-1.5% in stores, 3-3.5% in racking, cages, tool cages, 2.5% office drawers, 9-10% in the Machine hall's parts and tool cages; the camp's first pallet still always has one | Fuses are the choice the level is about (light a district, or keep three for the lift); with plenty there is no choice and no search |
| Offices stores had no fuses | 1.5% | A landing deep in the Offices kept a bot there 40 minutes |
| Owner's playtest (Dec 9): out in 10.5 min unhurt, 4 fuses from 19 containers, fuses too close to the landing | Fuses by distance from the nearest landing (`world/Level1Loot` REACH and `Table` odds; `tools/level1loot/gen.py` writes a `_fuse` copy of each table): none in the landing's district or its 8 neighbours (the camp's first pallet still has one); 2 districts out 2% stores, 5% racking, cages, tool cages, 4% office drawers, 13-14% Machine hall parts and tool cages; 3+ out about 1.5x that. About 0.8x as many fuses overall | The lift's third fuse should come from out in the dark; `Level1ThingsTests.fusesAwayFromLandings` guards it |
| Batteries in about one container in 3, glowsticks common; bots found 9-33 batteries (12 min of flashlight each) in 10 minutes and spent 0-24% of the time in the dark | Batteries and glowsticks cut about 3x | The dark is the level's pressure (sanity drains only there, the creatures live there); endless light made it decoration |
| The breakers note: "Crates, shelves, the cages." | "Fuses are parts: the racking and the cages, hardly ever the food crates. The machine hall keeps the most." | Signposting: with fuses scarce the note says where to look |
| No note told the Burnout's tell | A crackle note (early in story order): the crackle turns to a hiss before it reaches; step back; light burns it out | It is the creature that kills on Level 1, and its tell was unwritten |

Not settled: spawn density and Burnout aggression (14% deaths is at the edge of "few"; road flares, which the bot
only learnt to use after the last measured run, should lower it), and the bot's realism: it is faster than a
person (perfect memory and paths), so a bot median of 12-18 min is read as a person's 15-25. Runs are long
(about 12 minutes a seed with 12 bots), so the play-through is a check to run after changing Level 1's loot,
light, spawning or layout, not a loop to tune against.

Bot faults found and fixed along the way (each made the level look harder than it is): its pack filled with tins
and dropped later fuses on the floor; its "empty hand" put the item straight back in the hand, so pulling fuses
never worked; it rested at the edge of lamplight where a Burnout still reaches; it searched the same emptied
corner near the lift for half an hour; it stopped drinking.
