# Showcase scene

Superflat creative world with the `backrooms` mod installed. Stand on the grass where you want the build,
**facing south (+Z)**, and run the commands below in order without moving (all coordinates are relative to your
feet; the grass surface is `~-1`). Nothing is placed on your own block.

Layout, relative to you: a comparison line-up of vanilla and backrooms blocks 3-4 blocks ahead of you; behind it the
Level 0 room (doorway in its north wall, facing you); on your left (+X) the L-shaped Level 2 concrete corridor
(doorway in its west wall, between an iron block and a stone brick block).

Optional, for steady light outside: `/time set noon` and `/gamerule advance_time false`.

Notes:
- Pipes need no blockstate properties: each pipe works out its own straight runs, elbows, tees, crosses, flanged
  joints (wherever a fitting, valve, gauge or leak is involved) and wall plates from its six neighbours, also when
  placed by hand. Plain straight sections join without flanges.
- Valves and gauges take `axis=` (the pipe they sit in) and `facing=` (where the wheel / dial points, across the
  pipe). Placed by hand they take the axis of the clicked face and face the player.
- `leaking=true` on a pipe section makes it drip (animated drop + vanilla water drip particles) from its joint.
- Fluorescent lights take `axis=x|z` (tube direction); three flicker schedules are picked at random per fixture so
  they never flicker in sync.
- Wallpaper, ceiling tiles, carpet and concrete pick one of several printings per block at random, like vanilla
  variants, so exact stains will differ from the preview images.

## Comparison line-up in daylight (2 high): vanilla next to backrooms blocks

```
/fill ~-6 ~0 ~4 ~-6 ~1 ~4 minecraft:smooth_sandstone
/fill ~-5 ~0 ~4 ~-5 ~1 ~4 backrooms:wallpaper
/fill ~-4 ~0 ~4 ~-4 ~1 ~4 minecraft:cut_sandstone
/fill ~-3 ~0 ~4 ~-3 ~1 ~4 minecraft:stone_bricks
/fill ~-2 ~0 ~4 ~-2 ~1 ~4 backrooms:level2_concrete
/fill ~-1 ~0 ~4 ~-1 ~1 ~4 minecraft:stone
/fill ~0 ~0 ~4 ~0 ~1 ~4 minecraft:iron_block
/fill ~1 ~0 ~4 ~1 ~1 ~4 backrooms:ceiling_tile
/fill ~2 ~0 ~4 ~2 ~1 ~4 minecraft:white_wool
/fill ~3 ~0 ~4 ~3 ~1 ~4 minecraft:yellow_wool
/fill ~4 ~0 ~4 ~4 ~1 ~4 backrooms:moist_carpet
/fill ~5 ~0 ~4 ~5 ~1 ~4 minecraft:packed_mud
/setblock ~-5 ~0 ~4 backrooms:wallpaper_baseboard
/setblock ~4 ~0 ~3 backrooms:moist_carpet_puddle
/setblock ~5 ~0 ~3 backrooms:wet_carpet
/setblock ~3 ~0 ~3 minecraft:yellow_wool
```

## Level 0 room: carpet floor, baseboard + wallpaper walls, tiled ceiling with fluorescent troffers

```
/fill ~-6 ~-1 ~8 ~6 ~-1 ~20 backrooms:moist_carpet
/fill ~-6 ~0 ~8 ~6 ~0 ~20 backrooms:wallpaper_baseboard
/fill ~-6 ~1 ~8 ~6 ~2 ~20 backrooms:wallpaper
/fill ~-5 ~0 ~9 ~5 ~2 ~19 minecraft:air
/fill ~-6 ~3 ~8 ~6 ~3 ~20 backrooms:ceiling_tile
/fill ~-2 ~0 ~13 ~-2 ~0 ~15 backrooms:wallpaper_baseboard
/fill ~-2 ~1 ~13 ~-2 ~2 ~15 backrooms:wallpaper
/fill ~2 ~0 ~17 ~3 ~0 ~17 backrooms:wallpaper_baseboard
/fill ~2 ~1 ~17 ~3 ~2 ~17 backrooms:wallpaper
/setblock ~-3 ~3 ~11 backrooms:fluorescent_light[axis=x]
/setblock ~-3 ~3 ~14 backrooms:fluorescent_light[axis=x]
/setblock ~-3 ~3 ~17 backrooms:fluorescent_light[axis=x]
/setblock ~0 ~3 ~11 backrooms:fluorescent_light[axis=x]
/setblock ~0 ~3 ~14 backrooms:fluorescent_light[axis=x]
/setblock ~0 ~3 ~17 backrooms:fluorescent_light[axis=x]
/setblock ~3 ~3 ~11 backrooms:fluorescent_light[axis=x]
/setblock ~3 ~3 ~14 backrooms:fluorescent_light[axis=x]
/setblock ~3 ~3 ~17 backrooms:fluorescent_light[axis=z]
/setblock ~-4 ~-1 ~16 backrooms:moist_carpet_puddle
/setblock ~1 ~-1 ~10 backrooms:moist_carpet_puddle
/setblock ~0 ~-1 ~17 backrooms:moist_carpet_puddle
/fill ~3 ~-1 ~13 ~4 ~-1 ~15 backrooms:wet_carpet
/setblock ~5 ~-1 ~14 backrooms:wet_carpet
/fill ~-1 ~0 ~8 ~0 ~1 ~8 minecraft:air
/setblock ~1 ~0 ~9 minecraft:smooth_sandstone
/setblock ~1 ~0 ~10 minecraft:stone_bricks
```

## Level 2 corridor: concrete shell, L-shaped (south then east), pipes on walls and ceiling

```
/fill ~10 ~-1 ~3 ~25 ~4 ~19 backrooms:level2_concrete
/fill ~11 ~0 ~4 ~13 ~3 ~18 minecraft:air
/fill ~14 ~0 ~16 ~24 ~3 ~18 minecraft:air
/fill ~10 ~0 ~6 ~10 ~1 ~7 minecraft:air
/setblock ~10 ~0 ~5 minecraft:iron_block
/setblock ~10 ~0 ~8 minecraft:stone_bricks
/setblock ~12 ~4 ~7 backrooms:fluorescent_light[axis=z]
/setblock ~12 ~4 ~14 backrooms:fluorescent_light[axis=z]
/setblock ~16 ~4 ~17 backrooms:fluorescent_light[axis=x]
/setblock ~22 ~4 ~17 backrooms:fluorescent_light[axis=x]
```

## Pipe 1: high on the west wall out of the north wall, elbow east at the corner, into the far wall

```
/fill ~11 ~3 ~4 ~11 ~3 ~18 backrooms:pipe
/fill ~12 ~3 ~18 ~24 ~3 ~18 backrooms:pipe
```

## Pipe 2: low on the east wall, elbow east into corridor B, into the far wall

```
/fill ~13 ~1 ~4 ~13 ~1 ~16 backrooms:pipe
/fill ~14 ~1 ~16 ~24 ~1 ~16 backrooms:pipe
```

## Pipe 3: along the ceiling, then down into pipe 2 (elbow above, tee below)

```
/fill ~13 ~3 ~4 ~13 ~3 ~12 backrooms:pipe
/setblock ~13 ~2 ~12 backrooms:pipe
```

## Riser from the floor of corridor B up into pipe 1 (tee at the top, into the floor at the bottom)

```
/fill ~19 ~0 ~18 ~19 ~2 ~18 backrooms:pipe
```

## Valves, gauges and leaking joints

```
/setblock ~13 ~1 ~9 backrooms:pipe_valve[axis=z,facing=west]
/setblock ~11 ~3 ~14 backrooms:pipe_valve[axis=z,facing=east]
/setblock ~18 ~1 ~16 backrooms:pressure_gauge[axis=x,facing=south]
/setblock ~13 ~3 ~7 backrooms:pressure_gauge[axis=z,facing=down]
/setblock ~11 ~3 ~10 backrooms:pipe[leaking=true]
/setblock ~21 ~1 ~16 backrooms:pipe[leaking=true]
```
