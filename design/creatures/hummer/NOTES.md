# Hummer

**Idea.** A dusty beige-grey moth, a bit over half a block across, that lives at the fluorescent lights. Two or
three circle each working fixture at ceiling height, and others rest flat on the tiles beside it. If you see them,
a working light is near. When the lights die they settle and go still. They are harmless and don't glow. They make
the place feel alive and a little dirtier.

**Size.** It is 0.88 blocks wide (wingspan 14 px), 0.77 long and 0.36 tall. The hitbox is 0.5 x 0.3125 and the
shadow is 0.2. It fits anywhere in the 3-block room.

**Files.** The model is `src/main/resources/assets/backrooms/cube/entity/hummer.json` (`backrooms:hummer`) and the
texture is `textures/entity/hummer/hummer.png` (32x32). There is no glow layer. The scripts that regenerate
everything are in this folder: `model.py | cube entity set backrooms:hummer` writes the parts and keeps the packed
UVs, `anims.py` holds the keyframes, `paint.py` paints the texture, and `stage.sh` and `anims.sh` make the renders.

## Parts (model space: pixels, y down, front -z)
- `body`: the fuzzy thorax, 3x3x3, with its pivot at the thorax centre 3.5 px above the feet. Everything hangs off it.
  - `head`: 2x2x2 with dark eyes on its sides.
    - `left_antenna` / `right_antenna`: feathery 3x0x4 planes (a shaft with barbs on both sides). By default they
      point forward, 25° up and 25° out.
  - `abdomen`: 2x2x4 with segment bands, tilted 8° down.
  - `left_wing` / `right_wing`: 6x0x8 planes, mirrored, sharing one texture region. The forewing is a pale beige
    triangle with a dusty base, one discal spot and a dark outer margin. The hindwing is greyer. The underside is
    paler and plainer.

## Animations (keyframes are added to the default pose, as in the game)
| name | length | loop | what |
| --- | --- | --- | --- |
| `fly` | 0.2 s | yes | Fast flap from 55° up to 30° down with a quicker downstroke. The body quivers 1 px with each beat, nose slightly up. |
| `hover` | 1.2 s | yes | Two slower, wider beats (70° up, 38° down) and one ±1.5 px bob. The body is held more upright and the abdomen swings. The antennae drift. |
| `rest` | 8 s | yes | Upside down: `body` rolled 180°. The wings are swept back 30° and pressed toward the tile, and the antennae fold back along them. Each loop has one antenna twitch (3.0–3.5 s) and one wing shiver (6.5–6.95 s). |

**Resting placement.** In `rest`, the thorax's underside (5 px above the feet) becomes the top. So **put the entity
0.3125 blocks below the ceiling** (feet y = ceiling y - 0.3125) and its top sits exactly on the tile. Checked in a
side view (`anim-rest-*`, `stage-rest.png`). Any yaw works.

## Behaviour (for the implementer)
- Spawns in groups of 2–3 around a lit `fluorescent_light`. It flies with `fly` when travelling and `hover` while
  circling within about 1.5 blocks of the fixture, with its body 2.3–2.9 blocks above the floor (feet about
  2.1–2.7 above the floor). Now and then one lands on a ceiling tile next to the light and plays `rest`, then takes
  off again.
- When its light goes out (no lit fixture within about 4 blocks), every Hummer nearby lands on the nearest ceiling
  tile and plays `rest`; when the light comes back on, they take off again. Never hostile. One hit kills it. It
  makes no sound, or at most a faint flutter.
- Start each one's `rest` at a random offset so the twitches don't sync. Turn off the shadow while it rests: cube
  draws the shadow at the feet, but in the game it would fall on the floor 2.7 blocks below.

## In the game (Dec 7 2026)
`entity/Hummer.java`, sounds from `tools/creaturesounds/hummer.py`, QA in `HummerQa` (`BACKROOMS_QA=hummer`).
- Each one keeps a home light: a `fluorescent_light` that gives light. It circles it with `fly` (radius 0.8-1.5,
  feet 0.4-0.85 under the ceiling, a slow bob and a moth's jitter), now and then hovers right under the tube
  (`hover`) and taps its back on it (the tick sound), and now and then lands on a ceiling tile beside the light and
  rests flat (`rest`, back on the tile) for 15-45 s. Flight is Bat-like steering, with no gravity, but leashed to
  the light: it never wanders more than 2.5 blocks across from it.
- A player within 3 blocks of a resting or hovering one (2.25 for a circling one) or a hit startles it: it flutters
  about 5 blocks away from the player, then settles at a lit light with room, away from that player (its own light
  if the player has gone). 2 health: a punch startles it, a second hit or any weapon kills it. Never attacks.
  Killed by a player it drops Moth Jelly 30% of the time (40% with Looting I, +10% a level).
- **Changed from the design above:** when its light goes out or is removed it does not land in the dark; it leaves
  for the nearest lit light with room (owner's brief: it never sits in the dark). With no lit light within 16 blocks
  it wanders under the ceiling until it finds one.
- At most 3 live at one light. Natural spawning (Level0Spawner): every 4 s per player, a group of 1-3 at a lit
  light with none there yet, 12-34 blocks from the player; at most 6 within 64 blocks. They despawn when no player
  is within 64 blocks.
- Sounds (levels set against the Level 0 hum, A-weighted, from 3 blocks): `flutter` (3 takes, about 14 dB under the
  hum, every 1.5-3.5 s while flying), `tick` (3 takes), `hurt` (2), `death`.
- No shadow while resting (it would fall on the floor).

## Check
`cube check backrooms`: 412 files, **0 errors**, 3 warnings. All 3 warnings are in `fluorescent_light.json`, which
isn't mine: its `"shade"` keys are ignored in 26.x. That is probably why the fixtures look dull in the stage
renders. The check output has no line about entity files, so it can't confirm the hummer file was validated
(see the gaps below). `cube lint texture`: 0 off-style; it only notes "32x32, blocks are 16x16", which doesn't apply
to a mob sheet. 17 colours in 5 ramps.

## Renders
- `sheet.png`: the default (flight) pose beside the bat and the parrot, with the scale view. `sheet-rest.png`: the
  rest pose.
- Stage (Level 0 lighting and fog):
  - `stage-look.png`: eye height, looking toward the lights.
  - `stage-lit.png`, `stage-side.png`, `stage-dim.png`: the standard views. Moths at three phases around the
    right-hand fixture, two at the near-left one.
  - `stage-up.png`: close, looking up at a light with moths around it.
  - `stage-rest.png`: one resting on a tile beside a light.
  - `stage-far.png`: one resting in the unlit corridor. It is invisible, as it should be.
- Animations:
  - `anim-fly-ticks.png` + `anim-fly.gif`
  - `anim-hover-ticks.png` + `anim-hover.gif`
  - `anim-rest-ticks.png` (the antenna twitch) + `anim-rest-ticks-wings.png` (the wing shiver) + `anim-rest.gif`
    (the full 8 s, under a tile)

## Log of check passes
1. **First sheet.** The antennae hung down like legs: x+ rotation pitches down, so I changed it to -25. The wing
   pattern was speckled and read as holes.
2. **Sign tests** with throwaway poses: left_wing z+ = down, right_wing y+ = swept back, body x- = nose up.
   cube adds keyframes to the default pose (like the game), so I rewrote the antenna and abdomen keys as offsets.
3. **Rest on a tile, side view.** The thorax touched the tile, but the drooped wings looked like a clump from
   below. I flattened them (10° droop, moved 1.5 px toward the tile) so they read as a delta pressed to the tile.
4. **Scene coordinates.** cube's scene space centres block cells on integers. Entity `Y` places the feet at
   `Y - 0.5`, so Y 3.6875 puts the top on the ceiling's underside. I confirmed it under a fixture.
5. **Stage pass 1.** Moths around the fixtures read as small fluttering flecks from eye height, which is the
   intent. Up close, the dark antenna shafts read as sticks, so I lightened them.
6. **Looking straight up at a flier**, there was a checkerboard on the thorax and abdomen. The fur pattern I had
   painted was a deliberate checker, and it read as noise. A red test on the wing's top face proved both faces
   weren't showing at once. I repainted the body as flat fur with segment bands.
7. **Wing pattern simplified** to a dusty base, one discal spot, a dark outer margin and a grey hindwing. The
   resting moth now reads as a crisp delta from below.
8. **Animation sheets.** In the fly and hover cycles the downstroke and bob show clearly. Rest renders were first
   too close, then fine. Both twitches show (t 62–64 and t 132–136).

## What in cube was missing, wrong or awkward
- `render entity ... --anim A,B` applies all the animations to every row at once. You can't line up one entity's
  poses (fly, hover, rest) as rows in one sheet; I had to render separately and stitch the sheets together.
- The scene coordinate convention isn't documented. Block cells are centred on integers, entity `Y` means feet at
  `Y - 0.5`, and `scene list` prints the internal y (3.6875 shows as 3.1875). Camera positions are in internal
  space. Working this out cost several renders.
- `light on` with no scene renders entities black, because the light is sampled at the eyes and there are no
  blocks. You need `light off` for model-only views. `render entity` sheets also take the server's current
  `bg`, so a sheet rendered after a stage came out on black.
- `cube check` prints nothing about entity files, so you can't tell the entity was validated. `lint texture` judges
  a mob sheet against 16x16 block textures. There is no entity or mob texture reference set, such as the
  palette and ramp numbers of vanilla mob sheets.
- Shadows are always drawn at the feet. A ceiling-resting entity shows a shadow floating under it, and cube can't
  show the game's projection onto the floor.
- It would help to have a way to pin a camera to an entity (orbit around a placed scene entity) and a "player eye
  looking at entity N" helper. Most of my camera fiddling was aiming at small things near the ceiling.
