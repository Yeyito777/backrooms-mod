modeling_start 2026-12-07T08:40:43-05:00
modeling_end 2026-12-07T09:10:33-05:00
done 2026-12-07T09:10:55-05:00

(The modeling pair covers everything from reading the brief to the final jar: mod skeleton, texture and model
generators, the preview renderer and all iterations. After modeling_end: only SCENE.md/TIMING.md writing.)

Preview / check iterations (all images in previews/, rendered by tools/render.py from the real mod JSON + PNGs,
next to vanilla 26.3 blocks rendered by the same code):

1. it1 (whole scene, 10 views): wallpaper, carpet and concrete far too noisy (wallpaper read as sand, carpet as
   dirt, stripes invisible); gauge dial texture mapped to the wrong UV area and needle red; pipe rust too saturated;
   several cameras aimed at nothing.
2. it2 (studio close-ups: pipe wall, fixture, block row): pipe connection logic assembles correctly (runs, elbow,
   tee, wall plates, vertical valve) but a flange + bolts at every block boundary was cluttered; emissive tubes/lens
   would get vanilla's 0.5 down-face shade and look grey (=> shade:false); lens checker read as a grate.
3. it3: flanged joints only where a fitting/valve/gauge/leak/wall is involved (new JOINT connection value, plain
   straight runs continue as one pipe); new prismatic lens (lamps visible through it); room + corridor read as
   Backrooms; close-up cameras still mis-aimed => added a look-at camera.
4. it4 (7 targeted close-ups + tools/check_models.py): corner elbow, tee down into another run, riser into a tee,
   valve, two gauges verified. The validator caught: drip planes with faces on the wrong axis (UV 2 px on a 0 px
   face), unresolved #tube/#lens in the abstract fixture parent, and pipe states (all sides none, fitting=false)
   with no model. Concrete tie-hole variant read as a repeated "J" glyph => redrawn.
5. Animations (GIFs): puddle glint and drip OK; flicker GIF showed no change because the variants in view were
   steady in that tick window => re-rendered with all three schedules; flicker too subtle => darker dim/off frames.
6. it5 (line-up + inventory icons): icon camera direction fixed in my preview tool (twice); soaked-carpet glints
   read as gravel => fewer, dimmer glints.
7. final_*: everything re-rendered; check_models.py reports 0 problems (every face 1 texel = 1/16 block, UVs in
   range, all textures exist, all 16384 pipe states + valve/gauge/fixture states have models, items resolve).
