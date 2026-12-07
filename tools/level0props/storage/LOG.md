# Storage lane check log

Scripts: `gen_textures.py` (all textures), `gen_models.py` (models, blockstates, item definitions),
`scenes.py` (Level 0 room + daylight line-up renders). Unit tests: `src/test/.../Level0StorageTest.java`.

1. First textures, sheet view. Crate stencil arrows read as crosses (3 px heads); cardboard flute lines and light
   streaks too busy; chair fabric checker too regular. Fixed: one 8 px stencil arrow on the crate, two 5 px arrows
   over a bar on the box, soft fabric clumps.
2. State sheets (`cube render states`). Cabinet open/closed and all facings fine; desk left/right parts in the
   right places; chair legs read as a spider and the back as a flat board. Rebuilt the chair: 1 px legs with
   casters under the ends, hub, shroud, thin chrome gas lift, tilt plate, seat with a soft rim, stepped back top,
   L-shaped arms.
3. Level 0 room (sky 0, fluorescent lights at --light 15). Boxes read as dark brown cubes, tape invisible; cabinet
   drawer gaps pure black. Fixed: lighter, more orange kraft, lighter tape, putty-dark gaps.
4. `cube lint project`: one face off scale (the pencil drawer stretched when joined) -> fixed width. Most flat
   materials flagged "same high" (large flat areas). Added `mottle` (1-3 px clumps): first pass with high-contrast
   shades made paint and fabric blotchy in the room; now clumps use shades 6-7 levels from the base (paint
   `A`/`C`), cardboard clumps a narrow ramp like sandstone. Cardboard creases at the fold rows, crushed corners.
5. Palette key clash found by lint (desk steel contrast jumped to 32): the desk palette merges the steel one and
   `o`/`q` meant coffee ring/laminate there. Renamed the paint clump keys.
6. Unit tests (7): desks join only with same-facing neighbours, left/right ends, updateShape both ways, top flush
   with the block top, modesty panel away from the sitter, cabinet back flush opposite its front, chair back behind
   the seat for every facing (pins Shapes.rotateHorizontal to the models' y rotations).
7. Tiling wall (6x3 crates, box stacks, daylight on stone): weighted variants x 4 y rotations break the grid; the
   brace/patched/stencil crates show about one in three, the frame repeats as a real crate stack would.
8. Items (`cube render item`, next to the barrel): all use their block models; the cabinet/desk GUI shows the
   front on the right face, as vanilla's furnace does. Desk item = a single desk.
9. Below angles (`--angle ...,-35`): chair base, desk undersides and pedestal bottoms have faces; no holes.
10. Final views: `/tmp/storage-r/CONTACT_level0_room.png` (Level 0 room, lights at --light 15, sky 0) and
    `/tmp/storage-r/CONTACT_daylight.png` (line-up beside barrel, planks, composter, iron block, lectern,
    crafting table; tiling wall). `cube check`: 0 errors, no warnings from this lane (3 pre-existing
    fluorescent_light "shade" warnings). `cube lint project`: 0/885 faces off 16 px/block, 0/98 textures
    off-style; a few flat materials still sit just above vanilla's "same" p95 (0.55-0.58) and the desk edge strip
    is deliberately two-tone.
