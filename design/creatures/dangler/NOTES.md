# Dangler (backrooms:dangler)

**Idea.** Something lies on top of the drop ceiling. Where a tile is missing, its two very long, thin, pale arms
hang down to just above the carpet and sway slowly. Most of the time that is all you see. If you look straight up
into the hole there is a dark, hunched shape and a pale face with no mouth looking down.

## Files

- Model + animations: `src/main/resources/assets/backrooms/cube/entity/dangler.json`
- Texture: `src/main/resources/assets/backrooms/textures/entity/dangler/dangler.png` (64x32, no glow layer)
- Scripts in this folder: `build.sh` (does `make_model.py | entity set`, `uvpack`, `paint.py`; always rebuild with
  it), `stage.sh OUT` (stage views), `anim.sh OUT` (tick sheets + gifs). `uv-map.png` is the texture layout.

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

| Name | Length | Loop | What |
| --- | --- | --- | --- |
| `idle` | 4.0 s | yes | A slow pendulum sway. The upper arm swings 3° and each lower segment swings further and later (lag 0.35 / 0.7 / 1.0 s), so the hands trail. The left arm runs 1.3 s behind the right, and the fingers flex a little. |
| `reach` | 1.0 s | no, holds its last pose | Pulls back (0.25 s), then lurches toward the player with the upper arms at about -45° and the forearms hooking down. The fingers splay, then curl shut from 0.55 to 1.0 s, and the body drops 2 px toward the tile line. The claws close at chest height about 1.5 blocks in front of the hole. |
| `retract` | 1.2 s | no | **Starts from reach's end pose.** The arms snap back to vertical and lean inward so both hands fit through the middle of the hole. The `root` bone then hauls the whole model up 54 px, behind the plenum, and from 0.8 s nothing shows. |

`idle` is wired into the export's setupAnim. `reach` and `retract` need AnimationStates.

## Behaviour (for whoever implements it)

It never walks: no gravity, no pathing, and it sits under a missing ceiling tile it is spawned with. It plays
`idle` until a player comes within about 1.5 blocks horizontally of the hole or walks under it. It then plays
`reach` and hits (or grabs and holds) the player around 0.75 s in. After that it plays `retract` and goes
inactive (invisible, no hitbox) until a cooldown runs out, then lowers again (no lowering animation: play
`retract` backwards) or despawns. Lowering only while no player is looking at the hole keeps it scary.

**Ceiling block:** the Dangler needs `backrooms:block/broken_ceiling_tile_missing` above it. The
`broken_ceiling_tile` blockstate picks among 5 weighted variants at random. Three of them are solid tiles, and
`missing_wire`'s dangling wire runs through the head. Spawning code therefore needs a way to place exactly the
`missing` model: a `variant` property, or a separate block that uses that model. Its recess is 14x14 px wide
and 10 px deep. The body (12 wide, 7 tall) fits inside it. Arms at x ±5 pass through it, and retract leans them inward so the 5 px hands clear the 14 px opening.

## cube check

`cube check backrooms`: **412 files, 0 errors**, 3 warnings, none of them in Dangler files (`fluorescent_light.json`
elements 8-10 use `"shade"`, which is already in the project). `entity set` has no warnings for `dangler.json`.

## Renders

- `sheet.png`: Dangler, enderman and warden at the same scale (scale/front/three/side/below views).
  `sheet-reach.png` is the reach end pose beside the player.
- Stage (`stage.sh`): `stage-lit` (5 blocks ahead under the lights), `stage-lit-near` (walking toward it),
  `stage-dim` and `stage-dim-near` (back of the room by the pillar), `stage-side`, `stage-up` and `stage-up-dim`
  (standing in front of it, looking up into the hole), `stage-far` and `stage-far-near` (unlit corridor),
  `stage-grab` (the reach end pose from the grabbed player's view).
- Animations (`anim.sh`): `anim-{idle,reach,retract}-ticks.png` and `anim-{idle,reach,retract}.gif`. Idle is seen
  from the front at 3.5 blocks; reach and retract from a three-quarter side view.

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
  for a given variant. `scene add ... model` works around it but skips the blockstate. Not a big problem.
- There is no way to preview the game's per-entity light probe (eye height). The scene lights the entity "at
  its eyes", but the reply doesn't say where that is. For a mob that reaches into a block this matters
  (see Size).
