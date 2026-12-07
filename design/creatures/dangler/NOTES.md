# Dangler (backrooms:dangler)

**Idea.** Something lies on top of the drop ceiling. Where a tile is missing, its two very long, thin, pale arms
hang down to just above the carpet and sway slowly. Most of the time that is all you see. If you look straight up
into the hole there is a dark, hunched shape and a pale face with no mouth looking down.

## Files

- Model + animations: `src/main/resources/assets/backrooms/cube/entity/dangler.json`
- Texture: `src/main/resources/assets/backrooms/textures/entity/dangler/dangler.png` (64x32, no glow layer)
- Scripts in this folder: `build.sh` (does `make_model.py | entity set`, `uvpack`, `paint.py`; always rebuild with
  it), `stage.sh OUT` (stage views), `anim.sh OUT` (tick sheets + gifs), `check_seams.py` (checks that every
  allowed sequence below meets without a jump). `uv-map.png` is the texture layout.

## Size

- Arms hang from the tile line (model y -24, 3 blocks up) to y 16, half a block above the carpet. The body sits
  in the 10 px recess of the missing tile (y -24..-34), so the model is 3.56 blocks tall overall. The top 0.56
  blocks are inside the ceiling block. In the room it takes 3 blocks.
- At rest it is 1.07 x 0.62 blocks. Hitbox `[0.75, 2.9]`; it stays under the ceiling so it never collides with it.
  Shadow 0, because a blob shadow under hanging arms gives the trap away.
- **Eye height must stay below the ceiling** (default 0.85 x 2.9 = 2.47 is fine). The game lights the whole model
  by the light at its eyes, and an eye inside the ceiling block would render the arms black.

## Parts

| Part | Size (px) | Notes |
| --- | --- | --- |
| `body` | 12x6x9 | Hunched back in the recess, near-black, one step lighter than the plenum. Pivot (0, -26, 1). |
| `head` (child of body) | 6x4x6 | The face is on its underside: tall black sockets and no mouth. |
| `right/left_arm_upper`, `_arm_mid`, `_arm_lower` | 2x12x2, 2x12x2, 2x9x2 | Shoulders at x ±5, y -26. The rest pose is a slack hang (a few degrees of bend at each joint). |
| `_hand` | 5x3x1 palm | Palm faces the front (-z); the wrist is bent back 10°. |
| `_fingers` | three 1x6 / 1x7 / 1x6 | Pivot at the knuckles, spread with 1 px gaps, dark tips. |
| `_thumb` | 1x4x1 | Splayed 25° toward the middle. |

The left side mirrors the right and shares its texture region. Palette: one pale grey-cream skin ramp of 6
shades and one near-black brown ramp of 5. The skin is cooler than the ceiling tiles, so the arms stand out
against them.

## Animations

All of them meet on two shared poses. The **rest hang** is every animated channel at 0, the slack hang of the
model's rest rotations. **Hidden** is the model lifted 54 px (behind the plenum, nothing visible) with the arms
leaning in and the fingers half curled.

| Name | Length | Loop | Starts on | Ends on | What |
| --- | --- | --- | --- | --- | --- |
| `idle` | 4.0 s | yes | rest hang | rest hang | A slow pendulum sway. The upper arm swings 3° and each lower segment swings further and later (lag 0.35 / 0.7 / 1.0 s), so the hands trail. The left arm runs 1.3 s behind the right, and the fingers flex a little. Each channel is offset so that t 0 and 4 are exactly the rest hang; mid-cycle a channel is at most 8° from it. |
| `reach` | 1.0 s | no, holds its last pose | rest hang | reach end | Pulls back (0.25 s), then lurches toward the player with the upper arms at about -45° and the forearms hooking down. The fingers splay, then curl shut from 0.55 to 1.0 s, and the body drops 2 px toward the tile line. The claws close at chest height about 1.5 blocks in front of the hole. |
| `retract_grab` | 1.2 s | no, holds | reach end | hidden | After a grab: the arms snap back to vertical and lean inward so both hands fit through the middle of the hole. The `root` bone then hauls the whole model up 54 px, and from 0.8 s nothing shows. |
| `retract` | 1.2 s | no, holds | rest hang | hidden | Startled, with no grab: the fingers curl, the arms lean in, and the same 54 px haul takes it out of view by 0.8 s. |
| `lower` | 1.5 s | no, holds | hidden | rest hang | Slow and quiet. It stays hidden until about 0.5 s, then the arms come straight down through the middle of the hole with the fingers still curled. The fingers uncurl, the arms sag 1 px past the rest hang, and they settle on it at 1.5 s. |

**Allowed sequences** (each one checked by `check_seams.py`, max jump 0.00°):

- `lower` → `idle` → `reach` → `retract_grab` → (hidden) → `lower`
- `idle` → `retract` → (hidden) → `lower`
- `lower` → `reach` and `lower` → `retract` (something below it as it arrives)
- `idle` → `idle` (the loop)

`reach` is only ever followed by `retract_grab`, and only `lower` starts from hidden.

**For the implementer:** the export applies `idle` unconditionally in setupAnim (`idleAnimation.apply(ageInTicks)`).
Change that to run `idle` only while no other state is running; otherwise its sway is added on top of the others.
`idle` is the only one that can be cut part way. Starting `reach` or `retract` mid-cycle jumps by up to 8°,
which hardly shows at that size; restarting idle's clock when it begins keeps `lower` → `idle` seamless.

## Behaviour (for whoever implements it)

It never walks: no gravity and no pathing. It spawns under a `backrooms:missing_ceiling_tile` (see below) and
starts with `lower` (or straight in `idle` if it spawns out of sight). It plays `idle` until a player comes
within about 1.5 blocks horizontally of the hole or walks under it. It then plays `reach`, hits (or grabs and
holds) the player around 0.75 s in, and plays `retract_grab`. If it is hurt or startled before a grab, it plays
`retract`. While hidden it is inactive (invisible, no hitbox). After a cooldown it plays `lower`, best while no
player is looking at the hole, or it despawns.

**Ceiling block:** the Dangler spawns under `backrooms:missing_ceiling_tile`. That block always uses
`backrooms:block/broken_ceiling_tile_missing`, unlike the random `broken_ceiling_tile`, which also has solid
variants and a `missing_wire` variant whose wire would run through the head. Spawning code should place it in
the ceiling above the Dangler. Its recess is 14x14 px wide and 10 px deep. The body (12 wide, 7 tall) fits
inside it. Arms at x ±5 pass through it, and `retract`, `retract_grab` and `lower` lean them inward so the 5 px
hands clear the 14 px opening.

## cube check

`cube check backrooms`: **468 files (4 entities), 0 errors, 0 warnings, 0 notes**. `entity set` has no
warnings for `dangler.json`.

## Renders

- `sheet.png`: Dangler, enderman and warden at the same scale (scale/front/three/side/below views).
  `sheet-reach.png` is the reach end pose beside the player.
- Stage (`stage.sh`): `stage-lit` (5 blocks ahead under the lights), `stage-lit-near` (walking toward it),
  `stage-dim` and `stage-dim-near` (back of the room by the pillar), `stage-side`, `stage-up` and `stage-up-dim`
  (standing in front of it, looking up into the hole), `stage-far` and `stage-far-near` (unlit corridor),
  `stage-grab` (the reach end pose from the grabbed player's view). Every stage uses `backrooms:missing_ceiling_tile`.
- Animations (`anim.sh`): `anim-{idle,reach,retract_grab,retract,lower}-ticks.png` and `.gif`. Idle is seen
  from the front at 3.5 blocks; the others from a three-quarter side view.

## Check log

1. **Sheet + first stage pass:** the arms were dead straight, like pipes, and a light band at each joint read as
   pipe fittings. Seen from below, the face (eyes plus a mouth line) looked like a friendly villager. Fix: a
   slack rest pose (bends of 3-10° at each joint), a single-pixel crease per joint instead of a band, and a face
   with no mouth and tall sockets.
2. **Stage pass 2:** the arms now read as limp limbs. The face in the hole looks vacant, and from 3.5 blocks
   ahead the two sockets just peek over the tile line. Kept.
3. **reach/retract ticks:** reach swung the arms almost horizontal across the ceiling (upper -62° plus bends),
   far past any player. In retract the arms were swung backward while rising, so the hands passed through
   the tiles beside the hole. Fix: the reach end pose is now upper -44° with the forearm hooking down, and
   retract keeps the arms vertical and leaning inward while `root` rises.
4. **Rebuild:** the texture came out scrambled. `entity set` resets every cube's uv and `uvpack` then packs onto
   unpainted regions. Fix: `build.sh` always repaints after uvpack.
5. **Far, in the unlit corridor:** nearly invisible, with only faint pale fingers at 7 blocks. Right for a trap,
   so I left out the glow layer. The one idea is the arms; the face is the payoff for looking up.
6. **Grab view at 1.7 blocks:** the claws filled the screen and the view was unreadable, so I moved the camera
   back to 3.4 blocks. This confirmed the claws close at chest height about 1.5 blocks out.
7. **Sheet after staging:** it rendered with the stage's black background, lighting and fog. Fix: reset them
   before `render entity`.
8. **Sequences (follow-up):** `idle` did not start on the rest hang: its lagged sines put each channel a few
   degrees off at t 0. That would have made `lower` → `idle` and `idle` → `reach` jump. Fix: offset each idle
   channel by its t 0 value, and add `check_seams.py` to assert every allowed seam. `retract` now starts from
   the rest hang; the old one is `retract_grab`. Both end on the shared hidden pose that `lower` starts from.
9. **lower / retract ticks:** both stay inside the hole: nothing pokes through the tiles beside it, and no frame
   shows anything while hidden. `lower` comes out curled and uncurls as it settles, with no pop into `idle`.
10. **Stage with `backrooms:missing_ceiling_tile`:** looks the same as the model placement it replaced.

## cube: missing, wrong or awkward

- `entity set` from a generator script discards uvs, so painted pixels survive `uvpack` only if the script
  also writes back the previous uvs. It would help if `entity set` kept the uvs of cubes that match by
  part and index, or if `uvpack` could repaint from a face-keyed cache.
- `root`: the brief says "a bone named root moves the whole model", but a part named `root` triggers "part name
  root used twice" (vanilla's creaking warns the same way). The docs could say plainly: don't make a `root`
  part, just animate `root`.
- `render entity` inherits the current bg, light and fog (the stage's black and fog), so sheets made after a
  stage come out black. It should use neutral defaults, or say in its reply what it used.
- The sheet's `below` view did not show the underside clearly enough to judge the face. I used a stage camera
  looking up instead (`stage-up`).
- `scene add ... block broken_ceiling_tile` picks a weighted variant by position, and there is no way to ask
  for a given variant. Moot now that `missing_ceiling_tile` exists.
- No check that animations meet each other: a `cube entity seams ID A>B ...` (end pose of A vs start of B)
  would replace `check_seams.py`.
- There is no way to preview the game's per-entity light probe (eye height). The scene lights the entity "at
  its eyes", but the reply doesn't say where that is. For a mob that reaches into a block this matters
  (see Size).
