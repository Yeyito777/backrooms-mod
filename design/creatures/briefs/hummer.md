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
Use your own socket: export CUBE_SOCKET=/tmp/cube-hummer.sock and run
`cube serve --headless --project /home/yeyito/Workspace/active-development/backrooms-creatures/src/main/resources`
in the background. The mod's Level 0 blocks are in that project. design/creatures/tools/stage.py builds the
Level 0 stage (read its docstring): `python3 stage.py setup "scene entity ..." | cube batch`, then
`python3 stage.py views PREFIX | cube batch`.

Your files (hummer is your creature's id, lower case):
- src/main/resources/assets/backrooms/cube/entity/hummer.json (backrooms:hummer), textures under
  src/main/resources/assets/backrooms/textures/entity/hummer/ (e.g. hummer.png, hummer_eyes.png)
- design/creatures/hummer/: your renders, your scripts (texture painting etc., so it can be regenerated), NOTES.md

Bar: it must look like it belongs in vanilla Minecraft next to the warden, the creaking and the enderman: box
model, 1 texel per model pixel, a vanilla-style mob texture (few flat ramps, readable shapes, no noise), and a
silhouette that reads at the distances it is met in Level 0's light and fog. Unsettling, not gory. Restraint:
one clear idea per creature; no extra gimmicks. It must fit in 3 blocks of room.

Deliver in design/creatures/hummer/:
- sheet.png: `cube render entity` of yours plus 1-2 vanilla references in the same sheet (scale view included)
- stage views from stage.py in the places this creature is met (lit, dim, far/dark, close as relevant)
- every animation as a `render ticks` sheet and a `render gif` (in a fitting view)
- NOTES.md, short: the idea in 2-4 lines, size in blocks and hitbox, parts, animations (name, length, loop),
  how it behaves in the game in 2-4 lines (for whoever implements it), the `cube check` result, a log of your
  check passes (what each render caught), and what in cube was missing, wrong or awkward for this work.
Run `cube check` (0 errors) before handing over. Report at the end: files, render paths, open questions, and
cube gaps. Aim for about an hour.
Your creature: the HUMMER (id hummer). Lives at the fluorescent lights; ambient and harmless.
A moth-like thing a bit bigger than a bat (wingspan about 0.7-0.9 blocks), dusty beige and grey: a fuzzy
thorax, a short body, broad flat wings (0-thick planes, like the warden's ribcage and the bat's wings) with a
faint pattern, feathery antennae. Drawn to the fixtures; it flutters around them in twos and threes at ceiling
height (2.3-2.9 blocks above the floor) and rests flat on ceiling tiles next to a light. Its presence tells the
player a working light is near; when lights fail they settle and go still. Not glowing, not scary: it should
make the place feel more alive and a little dirtier.
Animations: fly (loop: fast flap, about 0.15-0.25 s), hover (loop: slower flap with a bob, for circling), rest
(loop: wings flat, a rare twitch of wings or antennae; upside down on the ceiling; make sure the entity can be
placed so it sits on the tile).
Stage it: a few around the lights in the lit room at different phases (scene entity ... --time S), one
resting on the ceiling, and a close view looking up at a light.
