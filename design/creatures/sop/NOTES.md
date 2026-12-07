# Sop (backrooms:sop)

A patch of soaked carpet that gets up. Lying down it is a dark, damp 1.5 x 1.5 block patch 2 px high, browns
from `wet_carpet` in the middle fading to `moist_carpet` tans at the rim. When a player comes near, six thin
pale legs slide out from under its edges and lift it into a low hump with the carpet draped over it. A pale
chin with a slit of a mouth hangs under the front edge. It has no eyes.

## Size and hitbox
- Dormant: 1.50 x 0.13 x 1.44 blocks (24 x 2 x 23 px). Hitbox in the file: `[1.5, 0.25]`, shadow 0. A
  shadow would give it away.
- Risen (rise end, crawl): about 1 block to the top of the hump (15-16 px) and 2.6 blocks across the feet
  (±21 px), 1.3 blocks deep. Suggested risen hitbox: 1.4 wide x 1.0 tall (set in code per pose).
- While the legs slide out (rise 0.6-0.9 s, flatten 0.2-0.4 s) the feet reach ±30 px (3.75 blocks across),
  so in a 3-wide corridor they pass through the walls for a moment.

## Parts (29 parts, 22 cubes, 128x64 texture, box UV, 1 texel per pixel)
- `body` (pivot 0 23 0, no cubes) carries everything. Rest pose = dormant, all of it inside y 22..24.
- Rug: 9 panels 2 px thick. `mid` (12x8), with `mid_left` and `mid_right` flaps (6x8) hinged at x ±6;
  `front` and `back` (12 wide) hinged to mid at z ∓4, each with its own left/right flaps. The panels have
  different lengths (corner flaps 6-7 px) so the outline steps unevenly instead of being a square mat.
- `face`: a 6x1x5 plate lying flat under `front`. It hangs down when risen and shows a slit mouth.
- Six legs, `{left,right}_{front,middle,back}_hip` (yaw) → `_upper` (1x1x7, roll) → `_lower` (1x1x16,
  roll). At rest each lower leg is folded back beside its upper leg (rest yaw 180) like an insect's leg.
  The legs lie in separate 1 px lanes inside the rug slab, so none overlap and none show at the edges.
- Texture: `textures/entity/sop/sop.png`, opaque (no cutout). Rug top: one 24x24 picture split across the
  panels, 11 carpet browns and olives. Underside, legs and face: a 5-shade pale grey ramp with a few dark
  drips. The legs are darker at the knees and feet. There is no glow layer, because the Sop should be
  invisible in the dark.

## Animations
| name | length | loop | what |
| --- | --- | --- | --- |
| `dormant` | 4.0 s | yes | the middle swells 1 px and settles; the edges stay on the floor |
| `rise` | 1.5 s | no | 0-0.35 s the middle swells; 0.3-0.7 s the legs slide out flat; 0.7-1.2 s they bend and lift the body while the feet stay planted (lower-leg angles solved per keyframe); then the rug and chin settle |
| `crawl` | 0.5 s | yes | an alternating-tripod scuttle: legs swing and lift, the body bobs 0.5 px, the flaps sway, the rug leans forward. Its base pose is the end of `rise` |
| `flatten` | 0.6 s | no | `rise` run backwards at 2.5x speed (not in the brief; needed for "flattens again") |

None of these is named `idle` or `walk`, so the export wires none of them into setupAnim. All four are meant
for AnimationStates.

## In game (for whoever implements it)
It spawns lying flat in SOAKED floor (wet_carpet) and plays `dormant`. Snap its yaw to 0/90/180/270 so the
patch lines up with the block grid. When a player comes within about 4 blocks, play `rise` and switch the
hitbox to the risen size. Then it chases low and fast (`crawl` while moving; hold the last frame of `rise`
when it stops). It is a melee ambusher. After losing the player, or after a few seconds, it plays `flatten`
on the nearest wet carpet and becomes dormant again. Render it with entityCutoutNoCull (the rug has no
alpha, but the sides of the 1 px legs are visible from inside the drape). Its brightness is the light at
its position; there is no glow.

## cube check
`cube check backrooms`: 412 files, **0 errors**, 3 warnings. All three warnings are in the existing
`models/block/fluorescent_light.json` ("shade" is ignored), not in this creature's files.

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

## Files
- `src/main/resources/assets/backrooms/cube/entity/sop.json`
- `src/main/resources/assets/backrooms/textures/entity/sop/sop.png`
- Here: `gen_model.py` (model and animations, the source of truth), `paint.py` (texture), `build.sh`
  (regenerates both; needs a cube server on `$CUBE_SOCKET`), `sheet.png` (risen, with the spider and the
  warden), `sheet-dormant.png`, `stage-dormant-{lit,side,far,corridor}.png`,
  `stage-risen-{lit,dim,far,side,close}.png`, `anim-{dormant,rise,crawl,flatten}-ticks.png` and `.gif`.

## What in cube was missing, wrong or awkward
- `entity set` throws away the uv layout, and with it the painted texture (every cube goes back to
  `uv [0,0]`). A script-driven model needs `uvpack` and a repaint after every set. It would help if set
  kept the uvs of cubes that didn't change, or had a `--keep-uv` option.
- There is no way to ask for posed geometry: `entity info` and `render entity` report only the rest size
  ("0.13 tall" on the risen sheet), and nothing reports a part's world box at an animation time. I wrote a
  forward-kinematics script for the size, the foot-on-floor checks and the overlap checks. Something like
  `entity info ID --anim A --time S` (the bbox, the lowest point, parts below y 24) would replace it.
- There is no check for coplanar or overlapping cubes (z-fighting) in the rest pose; I found them by hand.
- Face orientation for box-UV side faces ("seen from outside, upright") was clear enough, but there is
  nothing to verify it except painting test pixels.
- `render ticks` and `render gif` frame the entity off centre (upper left), and `camera lookat` after
  `orbit` didn't seem to change that. Cells in a 16:9 ratio helped. Not fully understood.
- `render entity --lit` uses the current scene light (dark after `stage.py setup`), so it renders black
  until you turn `light off`.
- `lint texture` compares an entity sheet with 16 px block textures ("resize to 16x16"). There are no
  style numbers for mob textures.
