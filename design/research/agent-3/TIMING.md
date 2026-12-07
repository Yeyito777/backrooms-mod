modeling_start 2026-12-07T08:42:54-05:00
modeling_end 2026-12-07T09:01:02-05:00

Iterations (10 preview/check passes; all previews in previews/, made with cube headless renders + PIL sheets):
1. tex_v1_a/b (flat texture sheets, 8x): palettes OK; ceiling stain blobby, pipe rust too orange.
2. i1_* (single blocks in cube): fixture lens too opaque and dark (down faces get 0.5 shade; cube flagged
   "shade" as ignored in 26.x -> switched to shade_direction_override); flange outer faces missing.
3. i2_room / i2_corridor (whole scene, approximate lighting): Level 0 already read right; carpet looked like
   gravel; Level 2 had a flange on every block (ladder look) and noisy concrete.
4. i3_* : joints reworked (flanged fittings only at bends/tees/ends, a coupling collar every 4 blocks);
   puddles read as grey holes, ceiling tile grey camouflage, concrete still noisy.
5. tex_v2 + i4_lineup (daylight next to vanilla): soaked carpet repeated a puddle grid every block.
6. i5_lineup / i5_pipes_close: soaked carpet fixed (3 variants, darker wet pile); wall plate looked hollow
   -> own escutcheon texture.
7. cube lint project: 41 faces off 16 px/block (fixture frame bars, gauge case) -> fixed to 0/954.
8. gradle test (Minecraft's own codecs on every blockstate/model + pipe joining rules): first run failed in
   the harness (frozen registry), then 3/3 pass.
9. i6_* : Level 2 layout simplified; fixture flicker frames too subtle -> darker dim/off frames; leak drip small
   (dripping-water particles carry it in game).
10. i7_items + final_*: item views; final viewpoints from SCENE.md.
done 2026-12-07T09:01:22-05:00
