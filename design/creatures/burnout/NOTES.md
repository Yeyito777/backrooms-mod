# Burnout (Level 1)

Level 1 is a dark warehouse you light district by district, so its creature lives in the dark and dies in the light.
A thin figure about 2.6 blocks tall, wound in black rubber cable, with frayed copper wire for hands. Its head is one
of the warehouse's own industrial lamps, dead: the green enamel shade tipped forward like a face, a grey bulb in it,
and its power cord hanging down its back to a plug at the knees. In the dark you see only the broken filament glowing
dim orange, and you hear the dead bulb crackling.

Files: `model.py` (parts and animations), `paint.py` (skin, glow layers, spawn egg), `build.sh` (both plus the
Java export). Sounds: `tools/creaturesounds/burnout.py`. Code: `entity/Burnout.java`, `client/entity/burnout/`.

## Model
- Hitbox 0.7 x 2.55, eyes 2.1. Model 0.81 wide, 2.64 tall at rest.
- Animations: `idle` (the lamp head swings like a pendant on its chain, the cord a beat behind), `walk` (stiff
  strides, arms trailing), `windup` (0.8 s, holds: rears up, arms overhead, the bulb tipped back), `strike` (0.6 s,
  starts where windup ends: arms whip down), `burn` (1.5 s, holds: jerks and flails, then sinks to its knees).
- Glow: `burnout_filament.png` always (three dim orange texels); `burnout_flare.png` (the whole bulb and the inside of
  the shade, white-hot) only while it winds up, in the first moment of a strike, and stuttering while it burns.

## In the game
- Light is measured the way the player's DARK moodle reads it (`getMaxLocalRawBrightness`). Its pathfinding treats any
  cell where its feet, middle or head would be brighter than `Vitals.DARK_LIGHT` (5) as a wall. So it walks only the
  dark and stops at the edge of a pool of light.
- It hunts the nearest survival player within 32 blocks at 0.28 speed: a walking player keeps level with it, a
  sprinting one gets away. If the player stands in light, it waits at the edge, watching. After 30 s it gives up,
  walks off into the dark away from them, and ignores players for a minute.
- Within 2.4 blocks it winds up: 16 ticks, the bulb flares and a rising whine plays. Then it strikes for 5 (a BURN to
  the torso or an arm) if the player is still in reach. Stepping back out of reach makes it miss. 2 s cooldown.
- Light of 7 or more on its body (feet, middle, head, or a neighbouring cell at chest height, less 1) burns it. It
  convulses for 1.5 s and dies. Standing at the very edge of light never burns it, because it only walks where light
  is 5 or less. Lamps coming on when a breaker is thrown, a flashlight's pool and a carried torch are all real block
  light, so all of them work.
- Spawning: in Level 1 only, every 400 ticks per player, 50% chance, while fewer than 2 are within 64 blocks. It spawns
  on a floor cell with light 2 or less, 18-34 blocks off, where the player can't see it. Never in peaceful, and it
  respects the mob and monster spawning game rules.
- Health 30. Weapons hurt it normally; light is the answer.
- Codex: Level 1's creature, danger 3.

## Sounds (tools/creaturesounds/burnout.py, levelled against vanilla)
crackle (ambient while calm, every ~5 s), step (cable dragging), windup (0.8 s rising whine with arcing), strike,
hurt, burn (1.5 s sizzle climbing to a shriek), death (the bulb pops, glass tinkles, the hum dies away).

## QA
`BACKROOMS_QA=burnout` (`BurnoutQa`), in a dark open district near the Level 1 landing, checks:
- natural spawning places it out of sight in the dark;
- it stalks through the dark, winds up and strikes, and one hit doesn't kill;
- it enters the Codex;
- backing off during the wind-up makes it miss;
- it waits at the edge of a pool of light (a light block, which is how carried lights work) and is still there 5 s later;
- light on its body burns it out;
- throwing the district's breaker burns out two at once.
