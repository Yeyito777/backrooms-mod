# Sop (backrooms:sop)

A patch of soaked carpet that gets up. Lying down it is a dark, damp 1.5 x 1.5 block patch 2 px high, browns
from `wet_carpet` in the middle fading to `moist_carpet` tans at the rim. When a player comes near, six thin
pale legs swing down from under it, stand it up, then spread at the knees and lower it into a low hump with
the carpet draped over it. A pale
chin with a slit of a mouth hangs under the front edge. It has no eyes.

## Size and hitbox
- Dormant: 1.50 x 0.13 x 1.44 blocks (24 x 2 x 23 px). The entity file holds only this hitbox:
  `[1.5, 0.25]`, shadow 0. A shadow would give it away.
- Risen pose, measured by `sweep.py` (model frame, px; x across, z front to back):
  - End of `rise` (= first frame of `crawl`, mid-stride): the whole model is x -20.5..18.3,
    z -13.0..11.3, top 15.7 (2.42 x 1.52 x 0.98 blocks). The body (rug and chin, no legs) is x -9.2..9.9,
    z -9.3..8.2, 3.7..15.7 px above the floor.
  - Over a whole `crawl` cycle the body stays inside x -9.6..10.2, z -9.3..8.2, and the top of the whole
    model is at most 17.3 px (1.08 blocks).
  - **Risen hitbox for code: `EntityDimensions.scalable(1.25f, 1.1f)`.** That is the body's widest
    footprint (19.8 px across x, rounded to 1.25) by the crawl's top (17.3 px). The legs stay outside it,
    as the spider's do.
  - **When to switch.** In `rise`, at **0.30 s** (tick 6), as the legs start to push: the top passes 4 px
    (0.25 blocks) between 0.30 and 0.35 s. On the stilts (0.55-0.95 s) the top peaks at 18.2 px (1.14
    blocks), above 1.1; use 1.15 tall if that has to be covered. In `flatten`, switch back to the dormant
    1.5 x 0.25 at **0.50 s** (tick 10): the top drops from 7.2 px to 3.2 px between 0.45 and 0.50 s.
- Corridor rule: at most 2.75 blocks (44 px) on x and on z at every tick. `sweep.py` samples every half
  tick of every animation, in the model's own frame (it walks along the corridor):

  | animation | max x | at | max z | at | lowest point | top |
  | --- | --- | --- | --- | --- | --- | --- |
  | `dormant` | 1.500 | rest | 1.438 | rest | 0.00 px | 0.195 blocks |
  | `rise` | 2.539 | 1.100 s | 1.624 | 1.100 s | -0.07 px | 1.135 blocks (0.80 s) |
  | `crawl` | 2.529 | 0.100 / 0.350 s | 1.519 | 0.000 s | 0.00 px | 1.084 blocks |
  | `flatten` | 2.529 | 0.150 s | 1.615 | 0.150 s | -0.07 px | 1.133 blocks (0.275 s) |

  x/z in blocks per tick. rise (every 2 ticks): 0: 1.50/1.44 · 2-6: 1.50-1.503/1.44 · 8: 1.56/1.44 ·
  10: 1.72/1.43 · 12: 1.89/1.42 · 14: 1.99/1.38 · 16: 1.99/1.30 · 18: 1.95/1.21 · 20: 2.41/1.50 ·
  22: 2.54/1.62 · 24-30: 2.42/1.52. crawl: 0: 2.42/1.52 · 1: 2.51/1.46 · 2: 2.53/1.35 · 3: 2.42/1.35 ·
  4: 2.38/1.46 · then it repeats. flatten: 0-2: 2.42/1.52 · 3: 2.53/1.62 · 4: 2.41/1.50 · 5: 1.96/1.23 ·
  6: 2.21/1.35 · 7: 1.92/1.41 · 8: 1.72/1.43 · 9: 1.53/1.44 · 10-12: 1.50/1.44.
  A foot never goes more than 0.07 px under the floor. (Before the crawl was re-phased, one foot corner
  went 0.32 px under.) The "lowest +0.50 px" moments early in `rise` and late in `flatten` are the slab
  lifted by the swell; the legs are folded inside it then. `stage-corridor-rise.png` and
  `stage-corridor-rise-top.png` show it at its widest point in `rise` (1.1 s) in the 3-wide corridor.
- Cross-check with cube's `cube entity size backrooms:sop --anim A --step 0.025` (Dec 7, after the rebuild):
  width, length, height and lowest point agree with `sweep.py` to 0.01 block at every sampled time in all
  four animations. Max wide/long/tall: dormant 1.50/1.44/0.20, rise 2.54 (1.1 s)/1.62/1.14 (0.8 s),
  crawl 2.53 (0.35 s)/1.52/1.08, flatten 2.53 (0.15 s)/1.61/1.13. cube's lowest is -0.003 blocks (rise
  0.675 s, flatten 0.35 s), which is sweep's -0.07 px. Differences:
  - **reach**: cube says 1.40 (rise), 1.44 (crawl), 1.40 (flatten); sweep's farthest cube corner from the
    feet axis is 1.42 / 1.46 / 1.42. sweep takes the corners of each cube's axis-aligned box, which
    overestimate a rotated cube, so cube's figure is the tighter one. (The first cube build gave 1.47 /
    1.61, apparently from the corners of the overall box.) Either way, 2 × reach is about 2.8-2.9 blocks,
    so the 2.75 rule holds only with the Sop facing along the corridor (it walks that way); turned 45° in
    a 3-wide corridor it just fits, with about 0.1 block to spare.
  - cube's header now says the model faces +z; the brief and cube's own model-space notes say the front
    is -z. The numbers don't depend on it.
- Seams (`cube entity seam backrooms:sop A B`): dormant→rise, rise→crawl, crawl→flatten and
  flatten→dormant all **join (0.00 px, 0.00°)**. Switches in the middle of a loop still jump: `dormant`
  cut at 2 s jumps up to 1.12 px / 4.5° into `rise`, and `crawl` cut at 0.25 s jumps 44° (the hips) into
  `flatten`. Code should start `rise` at the end of a `dormant` cycle (the swell is slow; at most a 4 s
  wait, or accept the small jump), and start `flatten` at the end of a `crawl` cycle (at most 0.5 s).

## Parts (29 parts, 22 cubes, 128x64 texture, box UV, 1 texel per pixel)
- `body` (pivot 0 23 0, no cubes) carries everything. Rest pose = dormant, all of it inside y 22..24.
- Rug: 9 panels 2 px thick. `mid` (12x8), with `mid_left` and `mid_right` flaps (6x8) hinged at x ±6;
  `front` and `back` (12 wide) hinged to mid at z ∓4, each with its own left/right flaps. The panels have
  different lengths (corner flaps 6-7 px) so the outline steps unevenly instead of being a square mat.
- `face`: a 6x1x5 plate lying flat under `front`. It hangs down when risen and shows a slit mouth.
- Six legs, `{left,right}_{front,middle,back}_hip` (yaw) → `_upper` (1x1x7, roll) → `_lower` (1x1x16,
  roll). At rest each lower leg is folded back beside its upper leg (rest yaw 180) like an insect's leg.
  The legs lie in separate 1 px lanes inside the rug slab, so none overlap and none show at the edges.
  The folded legs and the face plate sit half a pixel up inside the 2 px rug (y 22.5..23.5, hip pivot
  y -0.5). The middle legs' lower lane is offset by 0.5 px instead of 1, so it straddles the rug's internal
  wall at x ±6 instead of ending on it. Nothing shares a plane with the rug at rest, so nothing flickers.
- Texture: `textures/entity/sop/sop.png`, opaque (no cutout). Rug top: one 24x24 picture split across the
  panels, 11 carpet browns and olives. Underside, legs and face: a 5-shade pale grey ramp with a few dark
  drips. The legs are darker at the knees and feet. There is no glow layer, because the Sop should be
  invisible in the dark.

## Animations
| name | length | loop | what |
| --- | --- | --- | --- |
| `dormant` | 4.0 s | yes | the middle swells 1 px and settles; the edges stay on the floor |
| `rise` | 1.5 s | no | 0-0.35 s the middle swells. 0.3-0.75 s the folded lower legs swing down under the body and push it up on near-vertical legs (inside the rug's footprint) while the hips turn. 0.75-1.2 s the knees lift and the feet step out as the body settles to standing height. The body height is solved every 0.05 s so the feet stay on the floor. 1.2-1.5 s the rug and chin settle |
| `crawl` | 0.5 s | yes | an alternating-tripod scuttle: legs swing and lift, the body bobs 0.5 px, the flaps sway, the rug leans forward. Its first and last frame is exactly the end of `rise` and the start of `flatten` (mid-stride, sway and roll at zero) |
| `flatten` | 0.6 s | no | `rise` run backwards at 2.5x speed: the knees pull in, it stands on its stilts, then the legs fold up under it (not in the brief; needed for "flattens again") |

None of these is named `idle` or `walk`, so the export wires none of them into setupAnim. All four are meant
for AnimationStates.

## In game (for whoever implements it)
It spawns lying flat in SOAKED floor (wet_carpet) and plays `dormant`. Snap its yaw to 0/90/180/270 so the
patch lines up with the block grid. When a player comes within about 4 blocks, play `rise` and switch to the
risen hitbox at 0.30 s into it (see Size and hitbox). Then it chases low and fast (`crawl` while moving; hold the last frame of `rise`
when it stops). It is a melee ambusher. After losing the player, or after a few seconds, it plays `flatten`
on the nearest wet carpet, switches back to the dormant hitbox at 0.50 s into it, and is dormant
again. Render it with entityCutoutNoCull (the rug has no
alpha, but the sides of the 1 px legs are visible from inside the drape). Its brightness is the light at
its position; there is no glow.

## In the game (Dec 7)
`entity/Sop.java` runs one state machine on the server: dormant → rising → standing / crawling → flattening →
dormant. The state and the game time it began are synced, and the client starts the matching animation from them,
so both sides agree where in an animation it is.
- **Dormant**: lies still on the grid (yaw snapped to 0/90/180/270), cannot be pushed or knocked back, makes no
  sound. A survival player within 4 blocks in its line of sight (or one who hits it) wakes it; it then rises at the
  end of the current `dormant` cycle (up to 4 s later; the player stays "noticed" while within 10 blocks).
- **Rising**: 1.5 s, it cannot move or turn. Hitbox switches to 1.25 x 1.1 at tick 6. The rise sound plays here:
  this is the telegraph.
- **Up**: chases with a melee goal (`crawl` while moving, `rise`'s last frame held when it stops; it changes only at
  a crawl cycle end). Bites for 3 (Normal; the health system scales it) once a second, aimed at a leg as a bite wound (`Damage.aimed`). 14 health. Speed attribute 0.32, about
  4.5 blocks/s measured: faster than walking, slower than sprinting (5.6).
- **Losing the player**: farther than 16 blocks or out of sight for 4 s. It stops, turns to the nearest 90°, plays
  `flatten` from the standing pose (hitbox back at tick 10) and is dormant **where it stopped** (not on the nearest
  wet carpet as planned above; the owner's brief asked for this).
- **Floor look**: `sop_soaked.png` (`paint_soaked.py`) is the same sheet with wet_carpet's top texture on the rug
  and lifted side colours; the client uses it when it lies down with 3 of the 4 blocks under it wet carpet, and
  `sop.png` (the designed wet patch) elsewhere. On wet carpet only its 2 px rim gives it away.
- **Natural spawns**: one try every 20 s per player in Level 0, half the time, while fewer than 2 are within 64
  blocks: dormant on a 2 x 2 of wet carpet 14-44 blocks off, centred on the block corner.
- **Sounds** (`tools/creaturesounds/sop.py`, levelled against spider/slime): rise (squelch + rustle), step (soft
  wet patter, x4), bite (x2), hurt (x2), death.
- Saving mid-animation stores the end state (rising → up, flattening → dormant).
- QA: `BACKROOMS_QA=sop` (`gametest/SopQa.java`).

## cube check
`cube check backrooms` (rebuilt cube with the flicker check): 468 files (4 entities), **0 errors,
0 warnings, 0 notes** (Dec 7). Before the fix below it gave 31 flicker notes on sop.json.

## Check passes
1. First turnaround of the risen pose: the front and back panels pitched up into a V. In cube's model
   space, x rotation pitches a -z part down with + and a +z part down with -, so I flipped both.
2. `entity set` from the script reset every uv to [0,0], so the painted test colours vanished. Fix: the
   build is now set → `uvpack` → paint (`build.sh`).
3. Dormant up close: a 1 px rug on 1 px of legs left a dark empty gap at eye height, with legs showing.
   Fix: a 2 px rug with the folded legs inside it.
4. Ragged outline with cutout bites: through every bite you could see into the slab and the folded legs
   at grazing angles (box faces have no inner walls). Dropped the cutout; the outline is now stepped by
   panel sizes, with a wall on every edge.
5. Panel lanes: forward kinematics (my own script) caught a leg lane that overlapped another leg (z-fight)
   and a leg end that was flush with the rug wall. Moved the hips.
6. Top-view seed sheet: one blotch pattern read as a smiley face from above. Changed the seed and widened
   the palette to wet_carpet's olives.
7. Lit room: the patch was much darker than the floor, with a black edge, so it read as a doormat. A
   flat-colour test showed cube draws an entity at about 0.88 of the floor's brightness; my palette was the
   cause. Lightened the rim to moist_carpet tans and gave the wall the pile colour.
8. The face plate read cute (a robot smiley, then an electrical outlet). Now it is a plain pale chin with
   an uneven slit mouth at its bottom edge, and fewer drips on the legs (they had looked like birch bark).
9. Rise tick sheet: the legs swept through the floor while the body was still flat. Rebuilt the rise:
   the legs slide out flat first, then lift with planted feet (lower-leg angle solved). FK says the feet
   stay at 0 ± 0.4 px.
10. Size: the first risen pose was 2.3-2.9 blocks wide. Raised the knees (upper lift 50°) and lowered the
    body to 8 px, so it is now about 1 block tall and 2.6 wide, and `rise` ends in `crawl`'s pose (no pop
    when the animation switches).
11. Dormant breathing pushed the flap edges 0.3 px into the floor. Reduced the flap angles.
12. Stage: the dormant Sop on the corridor's wet_carpet patch can't be seen (`stage-dormant-corridor`).
    In the lit room at 5 blocks it reads as a wet patch, slightly raised (`stage-dormant-lit`,
    `stage-dormant-side`).
13. Corridor rule (manager's follow-up): the flat slide-out spread the legs to 3.75 blocks. Replaced it
    with a fold that swings the lower legs down under the body; the knees spread only once it stands.
    `sweep.py` now samples every half tick in the game's interpolation (Catmull-Rom by the later key).
    Max width was then 2.64 blocks (crawl) and 2.51 (rise); see pass 17 for the current figures.
14. The first try of the new leg angle used the lower leg's angle relative to the knee, not to the world,
    so the standing body could only reach 3.9 px. Fixed the angle mapping (lower roll = phi + knee lift
    - 180); the standing pose is back at body 8 px, knee 50°, foot 63.9° below horizontal.
15. Corridor stage at rise 1.1 s (the widest x): the legs clear both walls with room to spare
    (`stage-corridor-rise-top`). In the unlit corridor it can't be seen at all
    (`stage-corridor-rise-dark`); the lit versions have one extra fluorescent light added above the
    patch, at block 0 4 -19 (my render only, not in stage.py).
16. Flicker check (rebuilt cube): 31 pairs of coplanar overlapping faces between the folded legs and the
    rug. They are in the underside plane, y 24 (cube labels them "top", probably because model y points
    down). Close renders of `dormant` (t 0 and the 2 s peak) from above are clean; from below the
    speckle shows. In game that side faces the floor, so it would show only through the small gap the
    breathing opens. Fix: folded legs and face plate up 0.5 px inside the slab. Then 6 pairs remained:
    the middle lower legs' side face lay on the rug's internal wall at x ±6, so that lane moved 0.5 px.
    0 notes now; the look is unchanged (the legs are inside the slab).
17. Seams: rise→crawl and crawl→flatten jumped 22° (crawl began mid-stride with the hips ±22°, the rug
    leaning +4°, the flaps swayed 4°, the body rolled 1°). The standing pose is now crawl's first frame,
    and crawl's sway and roll start at zero. All four joins are 0.00. The new standing stance is 2.42
    blocks wide; the max width over everything is 2.54 (rise 1.1 s).

## Files
- `src/main/resources/assets/backrooms/cube/entity/sop.json`
- `src/main/resources/assets/backrooms/textures/entity/sop/sop.png`
- Here: `gen_model.py` (model and animations, the source of truth), `paint.py` (texture), `build.sh`
  (regenerates both; needs a cube server on `$CUBE_SOCKET`), `sheet.png` (risen, with the spider and the
  warden), `sheet-dormant.png`, `stage-dormant-{lit,side,far,corridor}.png`,
  `stage-risen-{lit,dim,far,side,close}.png`, `stage-corridor-rise{,-top,-dark}.png`,
  `anim-{dormant,rise,crawl,flatten}-ticks.png` and `.gif`, and `sweep.py` (poses every half tick and checks
  the 2.75-block rule; it exits non-zero if any tick is over).

## What in cube was missing, wrong or awkward
- `entity set` throws away the uv layout, and with it the painted texture (every cube goes back to
  `uv [0,0]`). A script-driven model needs `uvpack` and a repaint after every set. It would help if set
  kept the uvs of cubes that didn't change, or had a `--keep-uv` option.
- There is no way to ask for posed geometry: `entity info` and `render entity` report only the rest size
  ("0.13 tall" on the risen sheet), and nothing reports a part's world box at an animation time. I wrote a
  forward-kinematics script for the size, the foot-on-floor checks and the overlap checks. Something like
  `entity info ID --anim A --time S` (the bbox, the lowest point, parts below y 24) would replace it.
  `entity size ID --anim A --step S` now does the size and reach part and agrees with sweep.py (see Size and
  hitbox). Still missing: the lowest point / feet below the floor as its own column, and a per-part box at
  a given time.
- There is no check for coplanar or overlapping cubes (z-fighting) in the rest pose; I found them by hand.
- Face orientation for box-UV side faces ("seen from outside, upright") was clear enough, but there is
  nothing to verify it except painting test pixels.
- `render ticks` and `render gif` frame the entity off centre (upper left), and `camera lookat` after
  `orbit` didn't seem to change that. Cells in a 16:9 ratio helped. Not fully understood.
- `render entity --lit` uses the current scene light (dark after `stage.py setup`), so it renders black
  until you turn `light off`.
- `lint texture` compares an entity sheet with 16 px block textures ("resize to 16x16"). There are no
  style numbers for mob textures.
