# Tenant (backrooms:tenant)

**Idea.** It is wallpaper that stood up. A tall, flat, stooped figure whose skin is the Level 0 wallpaper: the
same five yellows, the same faint dark-and-light vertical stripe, and the baseboard's damp brown rising up its
shins. It stands with its face to the wall, so under the lights it is almost part of the wall. In the dark you
see only its two dim eyes.

**Size.** 2.74 blocks tall at rest, about 2.72 with the stoop (the head clears the 3-block ceiling by about
0.25), 0.77 wide, 0.40 deep. Hitbox `[0.6, 2.75]`, shadow 0.4. 64x32 texture, 1 texel per model pixel, no
scaling.

**Parts** (`assets/backrooms/cube/entity/tenant.json`; `model.py` generates it):
- `body` (pivot at the hip): torso 7x16x2. It is as flat as a sheet, so from the side it nearly disappears.
  It leans 9° forward (the stoop).
  - `head`: a 2x2x2 neck and a small, smooth 5x7x4 head. The head is turned back 6° so it looks level.
  - `right_arm` / `left_arm`: 2x20x2, hanging straight down and reaching past the knees. Each hand ends in
    `*_finger_outer` (8 px), `*_finger_inner` (7 px) and `*_finger_back` (5 px), splayed a little.
- `right_leg` / `left_leg`: 3x19x2 with a 1 px gap. The legs have no knees.
- There is no `root` part. Animations drive the built-in `root` bone to move the whole model.

Textures: `textures/entity/tenant/tenant.png` and `tenant_eyes.png`. The eyes are a glow layer with two single
pixels of warm white at alpha 112. The game's 26.3 eyes pipeline uses alpha (TRANSLUCENT) blending, which I
checked in `RenderPipelines` in the 26.3 jar. So the pixels stay faint: under the lights they are two slightly
paler specks, and in the dark they are two points. `paint.py` paints both textures.

**Animations**

| name | length | loop | what |
| --- | --- | --- | --- |
| idle | 8.0 s | yes | Almost still. The head tilts about 9° and holds it too long. The whole body sways by under 1°. |
| walk | 1.6 s | yes | Long stiff strides from the hip (±24°, linear). Arms swing ±4°. The hips drop 1.7 px at full stride so the feet stay on the floor. Small counter-twist in the torso. |
| turn_head | 3.0 s | no (hold the last frame) | The body stays still. The head turns over its right shoulder in stiff steps (70°, pause, 160°, 170°) and ends at 200°: 20° past facing straight back, with a 9° roll. Head yaw is positive (to its right; checked in a render). |
| turn_head_left | 3.0 s | no (hold the last frame) | The exact mirror of `turn_head`, over its left shoulder: same keyframes and timing, with head yaw and roll negated. Only the head moves, so there is no body counter-twist to mirror. `model.py`'s `mirror()` builds it, so the two cannot drift apart. |

**In the game (for whoever implements it).** It moves only on ticks when no player is looking at it (view-cone
plus line-of-sight test). Otherwise it freezes in place, idle at most. It walks to a wall near the player's path
and stands flush against it, facing the wall. When the player is behind it, close and looking at it, play
one turn once and hold the final pose until it is unseen. Pick the turn from the side the player is on relative to
the Tenant's facing: the player on its right plays `turn_head`, on its left `turn_head_left`. For example, the
sign of the cross product of its facing with the direction to the player, or the player's yaw offset in
(0°, 180°) versus (-180°, 0°). It never moves while watched, and it should never
be heard. `idle` and `walk` are wired into the exported `setupAnim`. The turns need AnimationStates.
Exported head-look should be off while a turn plays, or the turn loses its overshoot.

**cube check.** `cube check backrooms`: 468 files (4 entities), **0 errors, 0 warnings, 0 notes**, after adding
`turn_head_left`. `entity info` gives no warnings for the Tenant.

**Renders.** `sheet.png` lines the Tenant up with the enderman and the creaking, with a scale view.
- `stage-lit.png`: under the lights, 5 blocks ahead.
- `stage-wall.png` and `stage-wall-near.png`: flush against the west wall at -6.2 1 -5, yaw 90, facing it.
- `stage-wall-turned.png`: the same spot after `turn_head`, seen from behind its right (north-east).
- `stage-wall-turned-left.png`: the same spot after `turn_head_left`, seen from behind its left (south-east).
- `stage-dim.png`: the back of the room.
- `stage-far.png`: the unlit corridor.
- `stage-close.png`: 2.5 blocks away, back turned, head turned round at you.

Every animation has an `anim-NAME-ticks.png` and an `anim-NAME.gif`, plus `anim-turn_head-back-ticks.png` and
`anim-turn_head_left-back-ticks.png` seen from behind. `turn_head` and `turn_head_left` are rendered in the same view. To regenerate everything: `sh build.sh` with a cube server on `$CUBE_SOCKET`.

## Check passes
1. First turnaround: the head was 8 px wide like the enderman's and the figure stood 2.81 tall, too close to
   the ceiling. I made the head smaller and taller (5x7x4), cut the neck to 2 and the legs to 19, which gives
   2.74.
2. Close views: the 3-deep torso read as a plain mannequin. I flattened the torso to 2 deep ("a sheet"). The
   fingers did not read, so I made them longer and splayed them more.
3. First stage pass: with 2-wide legs it was four identical sticks, the enderman problem. With 3-wide legs
   touching, it read as a robe. 3-wide legs with a 1 px gap under a 7-wide torso fixed it: the arms now read
   thinner than the legs.
4. Eyes: an opaque glow pixel was two bright white squares under the lights. I made the glow alpha 112 after
   confirming the eyes pipeline alpha-blends. The eyes are now faint specks in the light and still show as two
   points at 20 blocks in the corridor (crop of `stage-far.png`).
5. Wall pass: a top-down yaw test showed that `--yaw 90` faces it into the west wall. I kept that pose (face to
   the wall, back to the room). I moved it to x -6.2 so the stooped head almost touches the wallpaper, and
   rewrote `turn_head` from a 112° side glance to a 200° look back over its shoulder.
6. A render showed broken texture patches. I had re-set the model without `entity uvpack`, which reset every
   uv to [0, 0]. `build.sh` now always runs set, uvpack, then paint.
7. Walk: the three-quarter view hid the strides, so it now renders from the side. The feet stay on the grid,
   with no gaps at the hips.

8. Added `turn_head_left`. A front and side test render confirmed that positive head yaw is the creature's right.
   The old `stage-wall-turned` camera stood behind its left, so I moved it behind its right and gave the left turn
   its own view. Both views show the eyes finding the camera from the correct shoulder.

## cube: missing, wrong or awkward
- `entity set` with placeholder uvs silently resets a packed layout. I only caught it in a render (I did not run
  `check` on the broken state). An `entity set --keep-uv` option, or a check
  warning when unrelated cubes overlap on the sheet, would catch this.
- The yaw convention for `scene entity` is only stated as "yaw 0 faces south". I needed a test render to learn
  which way 90 faces. Saying "90 = faces west (-x), like the game" in `-h` would save the test.
- The `info` line says "it faces +z" while the model's front is -z (world versus model space). That is
  confusing next to each other.
- `render ticks`/`gif` have no per-call camera, so the script re-shows the entity and re-aims the camera before
  each animation. That is fine but verbose.
- No way to preview the turns combined with code-driven head look, or "moves only when unseen". Both are code.
- Nice: `entity faces` plus a PIL script made the painting fully reproducible. `stage.py` made the lighting
  checks quick.
- No built-in way to mirror an animation. A mirrored copy that negates yaw and roll and swaps left_/right_ bones
  (`entity anim mirror ID A NEW`) would make two-sided animations like this one quick. I did it in `model.py`.
