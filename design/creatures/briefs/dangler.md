You are designing one creature for the owner's Minecraft Backrooms mod (Fabric, Minecraft 26.3), Level 0
("the Lobby": yellow wallpaper, damp carpet, drop ceiling with fluorescent lights). This round produces DESIGNS:
a finished model, texture and animations in the game's format with renders, not the in-game entity (no Java
entity/renderer/AI code).

Where: the git worktree /home/yeyito/Workspace/active-development/backrooms-creatures (branch creatures).
Read design/creatures/README.md (the set of four creatures; three other agents are building the others in
parallel in the same worktree: touch only your own files). Do not commit, do not edit Java or other existing
files, do not launch Minecraft (client, server or headless).

Tool: you are doing this with cube, at /home/yeyito/Workspace/exocortex/helper-tools/cube/cube (put its dir on
PATH). Read `cube brief` first (the standing modelling brief, with an Entities section) and `cube -h`.
Use your own socket: export CUBE_SOCKET=/tmp/cube-dangler.sock and run
`cube serve --headless --project /home/yeyito/Workspace/active-development/backrooms-creatures/src/main/resources`
in the background. The mod's Level 0 blocks are in that project. design/creatures/tools/stage.py builds the
Level 0 stage (read its docstring): `python3 stage.py setup "scene entity ..." | cube batch`, then
`python3 stage.py views PREFIX | cube batch`.

Your files (dangler is your creature's id, lower case):
- src/main/resources/assets/backrooms/cube/entity/dangler.json (backrooms:dangler), textures under
  src/main/resources/assets/backrooms/textures/entity/dangler/ (e.g. dangler.png, dangler_eyes.png)
- design/creatures/dangler/: your renders, your scripts (texture painting etc., so it can be regenerated), NOTES.md

Bar: it must look like it belongs in vanilla Minecraft next to the warden, the creaking and the enderman: box
model, 1 texel per model pixel, a vanilla-style mob texture (few flat ramps, readable shapes, no noise), and a
silhouette that reads at the distances it is met in Level 0's light and fog. Unsettling, not gory. Restraint:
one clear idea per creature; no extra gimmicks. It must fit in 3 blocks of room.

Deliver in design/creatures/dangler/:
- sheet.png: `cube render entity` of yours plus 1-2 vanilla references in the same sheet (scale view included)
- stage views from stage.py in the places this creature is met (lit, dim, far/dark, close as relevant)
- every animation as a `render ticks` sheet and a `render gif` (in a fitting view)
- NOTES.md, short: the idea in 2-4 lines, size in blocks and hitbox, parts, animations (name, length, loop),
  how it behaves in the game in 2-4 lines (for whoever implements it), the `cube check` result, a log of your
  check passes (what each render caught), and what in cube was missing, wrong or awkward for this work.
Run `cube check` (0 errors) before handing over. Report at the end: files, render paths, open questions, and
cube gaps. Aim for about an hour.
Your creature: the DANGLER (id dangler). Lives above the drop ceiling; a trap.
What the player sees: two very long, thin, pale arms hanging down through a gap where a ceiling tile is
missing, from the ceiling (3 blocks above the floor) to about half a block above the carpet, swaying slowly.
Each arm is a chain of 3-4 segments ending in a long-fingered hand. At the top, only a dark shape just above
the tile line (the body stays out of sight above the ceiling; model just enough of it to read as something
up there when you look straight up into the hole). The entity stands on the floor like any mob, so its parts
reach up to the ceiling: in model space the ground is y 24 and the ceiling 48 px above it, y -24. In scenes,
replace the ceiling tile above it with backrooms:broken_ceiling_tile (look at that block; use the gap it
leaves, or note what the block would need) e.g. scene add X 4 Z block backrooms:broken_ceiling_tile.
Behaviour (for notes): stays still until a player walks under or near, then the arms swing out and grab.
Animations: idle (loop: slow pendulum sway, lower segments lagging the upper ones), reach (non-looping: the
arms lurch forward and the fingers curl), retract (non-looping: pulls back up into the hole and out of view).
Stage it in the lit room and in the dim back, seen from eye height walking toward it, and looking up into the
hole from below.
