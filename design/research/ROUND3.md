ROUND 3 (fresh agents; same for both). NO RUNNING GAME: do not launch Minecraft in any form (no client, no
runClient, no dedicated server, no headless game). The owner finds a running game too resource-heavy; you must get
the look and geometry right without it. Compiling the mod (`./gradlew build`, no run tasks) is allowed and required.

Do not read /home/yeyito/Workspace/research/backrooms/agent-1 or agent-2 (earlier attempts), nor other agents' dirs.

Model as Minecraft blocks, in one Fabric 26.3 mod (namespace `backrooms`):
1. Level 0's manila/mono-yellow wallpaper wall (faint vertical pattern, discoloration), with a baseboard variant.
2. Level 0's moist carpet, with wet patches / small puddles that visibly glisten (an animated texture), plus a
   separate "wet floor" variant that looks soaked. A ceiling tile block.
3. The buzzing fluorescent light fixture as a real 3D model (not a flat panel): a recessed housing, a prismatic
   diffuser and visible tubes, with an irregular flicker animation (not a uniform blink). It emits light.
4. Level 2 ("Pipe Dreams") pipes: a pipe block that connects to neighbouring pipes and walls automatically in all 6
   directions (straight runs, elbows, T- and cross-junctions all come from one block via its blockstate), with flanges
   and bolts at the joints; a valve wheel and a pressure gauge with angled (rotated) details; rusty/grimy metal
   textures; and water slowly dripping from a leaking joint (animated).
5. A Level 2 concrete wall/floor block to mount them on.

QUALITY BAR (this is what is judged): everything must look like it belongs in vanilla Minecraft. Put next to vanilla
blocks, nobody should be able to tell it is modded from its art style: same pixel scale on every face, same kind of
palette, shading and texture style as vanilla blocks. It still has to read clearly as the Backrooms. The owner will
place your blocks in a real world next to vanilla blocks and compare.

DELIVERABLES in your working directory:
- mod/ : the Fabric mod; `./gradlew build` must succeed (jar in mod/build/libs/). Blocks registered with block items,
  correct blockstates/models/textures, light emission on the fixture, connection logic on the pipe.
- SCENE.md : exact in-game commands to build your showcase in a superflat creative world, relative to an origin the
  owner picks (write them as `/setblock ~X ~Y ~Z backrooms:...` / `/fill ...` with blockstate properties where needed):
  a Level 0 room (walls, carpet with wet patches, ceiling with fixtures) and a Level 2 corridor with pipes along walls
  and ceiling turning corners and branching, with a valve, a gauge and a leaking joint. Put a few vanilla blocks in
  view for comparison (e.g. smooth sandstone, stone bricks, iron blocks).
- previews/ : the images you used to check your work (how you make them is up to you).
- TIMING.md : `date -Is` lines "modeling_start"/"modeling_end" around the time you spend designing textures/models
  (extra pairs if you return to it), and "done" at the very end. Also note how many preview/check iterations you did
  and what each one caught.

FINAL REPORT (your last message): what you made (files), TIMING.md contents, how you checked looks and geometry
without the game, what was hard, and honestly which tools helped or got in the way.

Environment: see /home/yeyito/Workspace/research/backrooms/BRIEF-common.md (but ignore its game-launch parts: no game
this round). Kill only processes you started; stop any dwm env you start.
