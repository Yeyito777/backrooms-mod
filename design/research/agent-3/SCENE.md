# Showcase scene (superflat creative world)

Stand on the superflat ground at the spot you want as the origin, face south, and run the commands
below **without moving** (every `~` is relative to where you stand; `~0 ~0 ~0` is the block your feet
are in, so `y=0` is the first layer above the ground). If you'd rather not stand still, put them in
command blocks or prefix each with `/execute positioned X Y Z run`.

Order matters a little: the rooms are built before the pipes, so every pipe sees its walls when it is
placed. Pipes need no connection properties: each pipe works out its own joints when placed (and again
whenever a neighbour changes), including from `/setblock` and `/fill`. Only the valve/gauge `facing`
(where the wheel stem / dial points) and `leaking=true` are given by hand.

Night vision (`/effect give @s night_vision infinite 0 true`) is not needed in Level 0 (nine fixtures),
but the Level 2 corridor is meant to be dim.

## Level 0 room (x 0..10, z 0..10)

Walls: baseboard course + wallpaper, a partition with a doorway, a wide opening on the north side
(facing you). Moist carpet floor with puddles and a soaked corner (SE), drop ceiling with nine
recessed fluorescent fixtures. Vanilla comparison blocks stand 2 blocks north of the north wall:
smooth sandstone, sandstone, yellow wool at x=1..3 and stone bricks, iron block, white concrete at
x=7..9, either side of the opening.

```
/fill ~0 ~0 ~0 ~10 ~0 ~10 backrooms:moist_carpet
/fill ~0 ~1 ~0 ~10 ~1 ~10 backrooms:wallpaper_baseboard
/fill ~0 ~2 ~0 ~10 ~4 ~10 backrooms:wallpaper
/fill ~1 ~1 ~1 ~9 ~4 ~9 minecraft:air
/fill ~0 ~5 ~0 ~10 ~5 ~10 backrooms:ceiling_tile
/fill ~4 ~1 ~0 ~6 ~3 ~0 minecraft:air
/fill ~6 ~1 ~4 ~6 ~1 ~9 backrooms:wallpaper_baseboard
/fill ~6 ~2 ~4 ~6 ~4 ~9 backrooms:wallpaper
/fill ~6 ~1 ~6 ~6 ~3 ~6 minecraft:air
/setblock ~2 ~0 ~3 backrooms:moist_carpet_puddle
/setblock ~3 ~0 ~7 backrooms:moist_carpet_puddle
/setblock ~8 ~0 ~2 backrooms:moist_carpet_puddle
/setblock ~4 ~0 ~5 backrooms:moist_carpet_puddle
/fill ~7 ~0 ~7 ~9 ~0 ~9 backrooms:soaked_carpet
/setblock ~7 ~0 ~6 backrooms:moist_carpet_puddle
/setblock ~2 ~5 ~2 backrooms:fluorescent_light
/setblock ~2 ~5 ~5 backrooms:fluorescent_light
/setblock ~2 ~5 ~8 backrooms:fluorescent_light
/setblock ~5 ~5 ~2 backrooms:fluorescent_light
/setblock ~5 ~5 ~5 backrooms:fluorescent_light
/setblock ~5 ~5 ~8 backrooms:fluorescent_light
/setblock ~8 ~5 ~2 backrooms:fluorescent_light
/setblock ~8 ~5 ~5 backrooms:fluorescent_light
/setblock ~8 ~5 ~8 backrooms:fluorescent_light
/setblock ~1 ~1 ~-2 minecraft:smooth_sandstone
/setblock ~2 ~1 ~-2 minecraft:sandstone
/setblock ~3 ~1 ~-2 minecraft:yellow_wool
/setblock ~7 ~1 ~-2 minecraft:stone_bricks
/setblock ~8 ~1 ~-2 minecraft:iron_block
/setblock ~9 ~1 ~-2 minecraft:white_concrete
```

## Level 2 corridor (x 14..23, z 0..14)

Concrete corridor, open at the north end, dead end at the south with a side passage east. Pipes:
a main run along the west wall (valve with a red handwheel at z=5, a leaking coupling at z=10 that
drips), turning east, north and down at the far end and leaving through the side passage; a lower run
with a pressure gauge (z=3) and a riser teeing into the main run (z=7); a ceiling run that drops into
the main run (tee at z=8) and branches into the east wall (wall flange). Pipe runs that end at a wall
go into it through a bolted wall plate. Vanilla comparison blocks are set into the east wall at eye
height: iron block, stone bricks, smooth stone, polished andesite.

```
/fill ~14 ~0 ~0 ~18 ~0 ~14 backrooms:level2_concrete
/fill ~14 ~1 ~0 ~14 ~5 ~14 backrooms:level2_concrete
/fill ~18 ~1 ~0 ~18 ~5 ~14 backrooms:level2_concrete
/fill ~14 ~6 ~0 ~18 ~6 ~14 backrooms:level2_concrete
/fill ~15 ~1 ~14 ~17 ~5 ~14 backrooms:level2_concrete
/setblock ~16 ~6 ~3 backrooms:fluorescent_light
/setblock ~16 ~6 ~10 backrooms:fluorescent_light
/fill ~18 ~1 ~11 ~18 ~3 ~12 minecraft:air
/fill ~19 ~0 ~10 ~22 ~0 ~13 backrooms:level2_concrete
/fill ~19 ~4 ~10 ~22 ~6 ~13 backrooms:level2_concrete
/fill ~19 ~1 ~10 ~22 ~3 ~10 backrooms:level2_concrete
/fill ~19 ~1 ~13 ~22 ~3 ~13 backrooms:level2_concrete
/fill ~23 ~0 ~10 ~23 ~6 ~13 backrooms:level2_concrete
/fill ~15 ~4 ~0 ~15 ~4 ~12 backrooms:pipe
/setblock ~15 ~4 ~5 backrooms:pipe_valve[facing=east]
/setblock ~15 ~4 ~10 backrooms:pipe[leaking=true]
/fill ~16 ~4 ~12 ~17 ~4 ~12 backrooms:pipe
/setblock ~17 ~4 ~11 backrooms:pipe
/setblock ~17 ~3 ~11 backrooms:pipe
/fill ~18 ~3 ~11 ~21 ~3 ~11 backrooms:pipe
/fill ~15 ~2 ~0 ~15 ~2 ~7 backrooms:pipe
/setblock ~15 ~3 ~7 backrooms:pipe
/setblock ~15 ~2 ~3 backrooms:pipe_gauge[facing=east]
/fill ~16 ~5 ~0 ~16 ~5 ~8 backrooms:pipe
/setblock ~16 ~4 ~8 backrooms:pipe
/setblock ~17 ~5 ~8 backrooms:pipe
/setblock ~18 ~2 ~2 minecraft:iron_block
/setblock ~18 ~2 ~4 minecraft:stone_bricks
/setblock ~18 ~2 ~6 minecraft:smooth_stone
/setblock ~18 ~2 ~8 minecraft:polished_andesite
```

Good viewpoints (run from the origin): Level 0 through the opening, `/tp @s ~5.5 ~1 ~1.5 facing ~5.5 ~2 ~8`;
Level 2 from its open end, `/tp @s ~16.5 ~1 ~0.5 facing ~16 ~3.5 ~12`.

## Blocks

| id | what | notes |
|---|---|---|
| `backrooms:wallpaper` | Level 0 wallpaper | random clean / faded / stained variants |
| `backrooms:wallpaper_baseboard` | wallpaper with baseboard | for the bottom course |
| `backrooms:moist_carpet` | damp carpet | random rotations + damp variants |
| `backrooms:moist_carpet_puddle` | carpet with a puddle | animated glints |
| `backrooms:soaked_carpet` | soaked "wet floor" | darker wet pile, shallow pools, animated glints |
| `backrooms:ceiling_tile` | drop ceiling tile | random plain / water-stained variants |
| `backrooms:fluorescent_light` | recessed troffer | light 15, three flicker schedules chosen by position |
| `backrooms:level2_concrete` | Level 2 concrete | random plain / form-tie / streaked variants |
| `backrooms:pipe` | connecting pipe | `leaking=true` makes a dripping wet joint |
| `backrooms:pipe_valve` | inline gate valve | `facing` = direction of the handwheel stem |
| `backrooms:pipe_gauge` | inline pressure gauge | `facing` = direction the dial faces |
