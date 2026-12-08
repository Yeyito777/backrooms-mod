# Knocker (backrooms:knocker), Level 2

**Idea.** A long, scalded eel lives inside the live steam lines. You hear it before anything else: something heavy
knocking on the inside of the pipe overhead, keeping pace with you, dust shaken down at each knock. Where a joint is
cracked it can get out: a hiss, a blistered head with milky blind eyes and a gaping jaw of needle teeth, then a strike.

It is the level's verb turned against you. The lines you need live for the boiler are the lines it moves in; shutting
a valve stops it dead, and a pipe patch closes a joint to it for good.

## Files

- Model + animations: `src/main/resources/assets/backrooms/cube/entity/knocker.json`
- Texture: `src/main/resources/assets/backrooms/textures/entity/knocker/knocker.png` (64x64)
- Scripts here: `build.sh` (`make_model.py | entity set`, `uvpack`, `paint.py`; always rebuild with it). `uv-map.png` is the layout.
- Sounds: `tools/creaturesounds/knocker.py` (`check DIR` writes a sheet and a listen-through next to vanilla references).
- In the game: `entity/Knocker.java`, `client/entity/knocker/`, QA `gametest/KnockerQa.java`.

## Size and parts

The entity stands on the tunnel floor under a joint (hitbox 0.9 x 2.4, eyes 1.8 up, in the air under the pipe).
Model space: the joint is at y -16, the pipe runs along z there, 6 px across.

| Part | Size (px) | Notes |
| --- | --- | --- |
| `body` | none | The root of the chain. Its z position slides the eel along the pipe (out: +21, hidden: +50). |
| `seg1`..`seg6` | 4x4x7 each, a 1 px dorsal fin | 4 px across: it fits inside the 6 px pipe. seg1-3 stay in the pipe; seg4 pivots on the joint. |
| `head` | 5x3x6 | Milky eyes near the front of each side; the roof of the mouth is red with a row of teeth. |
| `jaw` | 5x2x5 | Hinged at the back; gums and teeth on its top face. |

Out of the pipe seg4 swells to 1.3x across and the head to 1.15x (scales compound down the chain).

## Animations

| Name | Length | Loop | What |
| --- | --- | --- | --- |
| `lunge` | 1.3 s | holds | Hidden in the pipe (0-0.3 s), slides up and the front bends down out of the crack (0.3-0.45), poised with the jaw open (0.45-0.75), rears back (0.9), strikes forward along the pipe at head height (1.0), jaw snaps shut at 1.05, holds. |
| `retract` | 0.6 s | holds | From the strike's end: straightens into the pipe (0.25) and slides back out of sight (0.6). |

`entity seam`: lunge -> retract and retract -> lunge both join with no jump.

## Behaviour (entity/Knocker.java)

- In the pipe it is invisible, has no hitbox and takes no damage (except /kill). It follows the nearest player within
  48 blocks along its line's route (node centres, inlet to valve) at 0.15 blocks a tick (3/s; walking outpaces it),
  and waits at the open joint nearest them (within 5 blocks of their spot along the pipe).
- Knocks: every 0.55-0.9 s while it travels, 1.4-2.6 s while it waits by someone, 3.5-5.5 s with nobody near. Each
  knock plays from the pipe and shakes a little dust down.
- A dead line (valve shut) holds it: it doesn't move or knock, and never comes out.
- At an unpatched joint, a survival player within 2.5 blocks (horizontally, on the floor) in sight of it brings it out:
  the hiss at once, the head out by 0.45 s, the strike at tick 21 (1.05 s). Anyone still within 2.3 blocks in front of
  the joint then is bitten: ordinary mob damage (6), aimed at the head or chest (Damage.aimed BITE). Then it retracts
  (0.6 s) and stays in at least 3.5 s.
- Struck before the bite, it flinches back in without biting. Killed, it slithers back in (no death tilt).
- Patched joints are shut to it; the steam jet and the eel share the same joints, so patching handles both.

## Spawning

One per player's stretch of tunnel (none within 128 blocks), after a player has been in Level 2 for 30 s. Every 5 s per
player: a live line in their sector with at least one open joint, starting at the end of the line farther from them
(at least 20 blocks along the pipe). Respects difficulty (not in peaceful) and the spawn gamerules. It discards itself
when nobody comes within 48 blocks for 20 s.
