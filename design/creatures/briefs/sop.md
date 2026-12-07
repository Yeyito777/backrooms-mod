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
Use your own socket: export CUBE_SOCKET=/tmp/cube-sop.sock and run
`cube serve --headless --project /home/yeyito/Workspace/active-development/backrooms-creatures/src/main/resources`
in the background. The mod's Level 0 blocks are in that project. design/creatures/tools/stage.py builds the
Level 0 stage (read its docstring): `python3 stage.py setup "scene entity ..." | cube batch`, then
`python3 stage.py views PREFIX | cube batch`.

Your files (sop is your creature's id, lower case):
- src/main/resources/assets/backrooms/cube/entity/sop.json (backrooms:sop), textures under
  src/main/resources/assets/backrooms/textures/entity/sop/ (e.g. sop.png, sop_eyes.png)
- design/creatures/sop/: your renders, your scripts (texture painting etc., so it can be regenerated), NOTES.md

Bar: it must look like it belongs in vanilla Minecraft next to the warden, the creaking and the enderman: box
model, 1 texel per model pixel, a vanilla-style mob texture (few flat ramps, readable shapes, no noise), and a
silhouette that reads at the distances it is met in Level 0's light and fog. Unsettling, not gory. Restraint:
one clear idea per creature; no extra gimmicks. It must fit in 3 blocks of room.

Deliver in design/creatures/sop/:
- sheet.png: `cube render entity` of yours plus 1-2 vanilla references in the same sheet (scale view included)
- stage views from stage.py in the places this creature is met (lit, dim, far/dark, close as relevant)
- every animation as a `render ticks` sheet and a `render gif` (in a fitting view)
- NOTES.md, short: the idea in 2-4 lines, size in blocks and hitbox, parts, animations (name, length, loop),
  how it behaves in the game in 2-4 lines (for whoever implements it), the `cube check` result, a log of your
  check passes (what each render caught), and what in cube was missing, wrong or awkward for this work.
Run `cube check` (0 errors) before handing over. Report at the end: files, render paths, open questions, and
cube gaps. Aim for about an hour.
Your creature: the SOP (id sop). Hides in soaked carpet; an ambusher.
Dormant it is a flat sodden slab about 1.5 x 1.5 blocks and 1-2 px thick that looks like a soaked patch of
carpet (borrow the palettes of backrooms:block/soaked_carpet, wet_carpet and moist_carpet: look at them big);
lying on the carpet it should almost pass for one. Active, it rises into a low hunched shape about 1 block tall
on 4-6 thin jointed limbs from under its edges, the carpet draped over a body underneath; the underside and
limbs pale wet grey with a few dark drips. No eyes visible from above; if it has a face it is low, under the
rug's front edge. Behaviour (for notes): lies in soaked areas, rises when a player steps near, scuttles low and
fast, flattens again.
Animations: dormant (loop: a slow breathing swell), rise (non-looping, about 1.5 s, flat to standing; the whole
model must start flat so dormant and rise share one model), crawl (loop: low fast scuttle).
Stage it: dormant on the carpet in the lit room next to the stage's puddles and on the soaked patch in the
corridor; risen in the lit spot and close up.
