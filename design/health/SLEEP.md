# Sleep and fatigue (owner Dec 8 2026): in the game

Casualties: Unknown's sleep. Owner's asks: a Sleep button that shows sleep quality before you sleep; quality from
warmth and what you lie on (rock, carpet, wool ... the softer the better); you drop for a while, for longer the more
tired you are, with "n/m hours" on screen; creatures and the like can jolt you awake.

## Fatigue
- 0-1, saved with the player (`sleep/Rest`), shown as the Health tab's Fatigue bar and the TIRED moodle (50/65/80/92%).
- Awake it builds over ~40 min of play; x2.5 sprinting, x2 swimming, x4 sedated, x2 in an adrenaline crash, nothing
  during adrenaline. Passing out rests you a little (as quality 0.2 sleep).
- From 85% the lids nod shut now and then. At 100% you drop where you stand (a forced sleep: the eyes shut at once).

## Before sleeping
Health tab, bottom right: **Sleep**. It opens a window over the screen (like the minigames): the quality word and
bar, then one line per factor, "About N hours" (or why not: Not tired / Not in water / Not on the ground), Cancel /
Sleep (Enter works, Esc closes). Using a bed opens the same window for that bed (sneak-use does nothing special);
sleeping puts you on it. Vanilla bed sleeping (spawn point, night skip) is replaced.

Quality = surface x every other factor (`sleep/SleepQuality`, same code on both sides):
- Surface (the bed, a carpet at your feet, else the block under them): bed 1, straw bed .7, wool .85, carpet rug .75,
  Level 0 moist carpet .6 (puddled .4, soaked .25), hay/moss .6, ground (dirt, sand, grass, snow, gravel) .45,
  wood .4, stone and the rest .25, metal .2. Shown by the block's own name.
- Warmth (`sleep/Warmth.feelsLike`): 1 from 16 to 27 C, -5%/C colder (min .15), -4%/C hotter (min .3).
- Wet x.6, lights on (light 12+ at the eyes) x.85, pain x(1 - pain x .85), hungry x.75, thirsty x.75, uneasy (sanity
  under 50%) x(.55 + .9 x sanity), something hostile in sight within 12 blocks x.5, sedated x1.25.
- Words: Good 80%+, Fair 55%+, Poor 30%+, else Awful.

## Asleep
- Lasts until rested at that quality: rest per hour = 1/8 x (.4 + .6 x quality), 1-10 hours (1 hour = 1000 ticks).
  The quality is re-sampled every second and averaged, so a fire going out or a creature in view counts.
- While every player on the server is asleep, the server runs as a tick sprint (as fast as it can), so a night takes
  seconds; its chat report is muted (SleepSprintMixin). Otherwise hours pass in real time.
- Lying prone (the crawl pose), can't move or use anything. The screen is black with "n/m hours". Healing runs as
  asleep (x4), blood x3; hunger and thirst keep draining.
- Ends: rested (lids open slowly); jump gets up early; hunger or thirst at zero wakes you.
- **Jolts** (lids snap open, the view lurches, red flush, heartbeat): taking damage; any hostile mob within 16 blocks
  (chance per half second (1 - d/16)^2 x .06, x3 if it targets you, at least .35 within 3 blocks); a nightmare
  (sanity under 30%); freezing (feels under 2 C); running out of air. A jolt costs 2% sanity.

## Warmth
`Warmth.feelsLike`: a level's set temperature (`Warmth.setAmbient(level, C)`; Level 0 = 21 C), else 6 + 16 x biome
temperature, -6 at night under the sky, -4 in rain, underground drifts to 13; the Nether 40. Then heat within 4 blocks
(fire, campfire, lava, magma, lit furnace; nearest counts most, up to +16), wet -5, freezing -10, worn armour +1.2 a
piece (leather +2.5). The Health tab's Warmth row shows it (bar = sleep comfort). No body-temperature simulation yet.

QA: `BACKROOMS_QA=sleep scripts/qa` (SleepQa): tab button, preview, wool vs stone, sleeping a short sleep through,
the sprint requested and silent, a zombie jolt, a bed, exhaustion drop and jump to get up. The client gametest harness
ticks the server in lockstep with the client, so the sprint can't actually race there.
