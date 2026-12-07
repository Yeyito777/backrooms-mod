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
Use your own socket: export CUBE_SOCKET=/tmp/cube-tenant.sock and run
`cube serve --headless --project /home/yeyito/Workspace/active-development/backrooms-creatures/src/main/resources`
in the background. The mod's Level 0 blocks are in that project. design/creatures/tools/stage.py builds the
Level 0 stage (read its docstring): `python3 stage.py setup "scene entity ..." | cube batch`, then
`python3 stage.py views PREFIX | cube batch`.

Your files (tenant is your creature's id, lower case):
- src/main/resources/assets/backrooms/cube/entity/tenant.json (backrooms:tenant), textures under
  src/main/resources/assets/backrooms/textures/entity/tenant/ (e.g. tenant.png, tenant_eyes.png)
- design/creatures/tenant/: your renders, your scripts (texture painting etc., so it can be regenerated), NOTES.md

Bar: it must look like it belongs in vanilla Minecraft next to the warden, the creaking and the enderman: box
model, 1 texel per model pixel, a vanilla-style mob texture (few flat ramps, readable shapes, no noise), and a
silhouette that reads at the distances it is met in Level 0's light and fog. Unsettling, not gory. Restraint:
one clear idea per creature; no extra gimmicks. It must fit in 3 blocks of room.

Deliver in design/creatures/tenant/:
- sheet.png: `cube render entity` of yours plus 1-2 vanilla references in the same sheet (scale view included)
- stage views from stage.py in the places this creature is met (lit, dim, far/dark, close as relevant)
- every animation as a `render ticks` sheet and a `render gif` (in a fitting view)
- NOTES.md, short: the idea in 2-4 lines, size in blocks and hitbox, parts, animations (name, length, loop),
  how it behaves in the game in 2-4 lines (for whoever implements it), the `cube check` result, a log of your
  check passes (what each render caught), and what in cube was missing, wrong or awkward for this work.
Run `cube check` (0 errors) before handing over. Report at the end: files, render paths, open questions, and
cube gaps. Aim for about an hour.
Your creature: the TENANT (id tenant). Hides in the wallpaper; a stalker.
A very tall, thin humanoid, about 2.6-2.8 blocks tall (it must stand under the 3-block ceiling; head nearly
brushing the tiles), narrow shoulders, arms hanging to its knees, long fingers, a slight forward stoop. Small
smooth head with no features except two dim pinpoint eyes on a glow layer (faint warm white: in the unlit
corridor you see only two points; in the light you barely notice them). Its skin carries the wallpaper's own
palette and faint vertical stripe (look at backrooms:block/wallpaper and the baseboard), so flat against a wall
under the lights it nearly disappears; damp darker staining low on the legs like the baseboard. Behaviour (for
notes): moves only while unseen; stands flat against walls. It must read differently from the creaking (no
bark, no wood) and the enderman (not black, not lanky-alien): it is wallpaper that stood up.
Animations: idle (almost still: a slow head tilt and a faint sway), walk (long stiff strides, arms barely
swinging), and turn_head (non-looping: the head turns to face the player, a little too far).
Stage it: lit spot, flat against a wall in the light (e.g. scene entity -6 1 -5 --yaw 90 against the west
wall), and in the unlit corridor (far) where only the eyes show.
