# Fridge lane check log

Scripts: `gen_textures.py` (all textures; borrows `Tex`/`mottle`/`streaks` from ../storage), `gen_models.py`
(models, blockstates, item definitions), `scenes.py` (Level 0 break room, a power-cut room, daylight line-up,
open/closed close-ups). Unit tests: the fridge tests in `src/test/.../Level0StorageTest.java`.

The office fridge is built once in a 32-tall space and cut at y 16 into `office_fridge_lower*` / `_upper*`; its
tall textures are painted as 16x32 pictures and saved as `_lower`/`_upper` halves (faces take v = 32 - y, so the
cut keeps every texel in place). Doors hinge on the viewer's right and the open models draw them turned 90
degrees about the hinge (no element rotation).

1. First pass (daylight close-ups). Reads as a fridge at once; the open door's inside had a heavy near-black
   gasket frame. Lightened the gasket to two greys; cut the main door's bins from three to two.
2. East faces: the side picture mirrors (front to the right) with reversed u; the open door's end faces had
   shell/gasket swapped. Fixed by working out each face's left edge.
3. Level 0 room (sky 0, lights at --light 15): the first almond read cold grey under the warm light. Warmed the
   enamel ramp a little toward smooth sandstone; daylight next to quartz/white concrete still reads as off-white.
4. `cube lint project`: 0 faces off 16 px/block from the start. Flat enamel flagged "same high" (0.55-0.65):
   more clumps, then narrowed the clump shades (A/C about 3 levels from the base) because close up the sides
   looked sandy. Fronts, sides, tops, backs, liners now pass. Still flagged and deliberate: the part sheets
   (`fridge_parts`, `fridge_shelf`, `mini_fridge_icebox`: small regions + transparency), the door insides (gasket
   ring round a plain liner) and `mini_fridge_back` (black condenser coil, high contrast, faces the wall).
5. `cube check`: two unused halves (note only on the upper, rust only on the lower) -> only those halves saved.
   0 errors; the 3 remaining warnings are the pre-existing fluorescent_light "shade" ones.
6. Variants on a schedule: lower 3:1 plain/rusty kick, upper 3:1 plain/"label your food" note, mini 3:1
   plain/rusty. The halves pick independently, so each detail lives entirely in one half.
7. Inside light: the open lower half casts 7 (code), the main compartment's liner skins, shelves, crisper and
   door bins carry light_emission 6; the freezer is unlit. Power-cut render: the open fridge is the brightest thing
   in the room without glaring.
8. Items: the office fridge item is the whole closed fridge at half scale (gui 0.42, head/ground/fixed tuned);
   mini uses its block model. Checked beside iron door and barrel.
9. Unit tests (4 new, 11 total pass): shapes (door flush to the front, 30 px tall, 14 px wide, mini 13 px with a
   front gap) for every facing; the upper follows the lower's open/facing; halves vanish without a partner;
   light only in the open lower half.

Final renders: /tmp/fridge-r/CONTACT_daylight.png, CONTACT_level0_room.png, CONTACT_open_closed.png.
Not checked without the game: sounds (copper door open/close, pitch 0.95 / 1.2), placement needing room above,
breaking either half dropping exactly one fridge (mirrors vanilla doors: lower-half loot condition +
creative upper-break removal without drops).
