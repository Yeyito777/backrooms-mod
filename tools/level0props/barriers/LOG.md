# Barriers lane: check log

Regenerate: `python3 tools/level0props/barriers/gen_all.py` (textures, models, blockstates, items, loot, tool tags,
lang). Scenes: `python3 tools/level0props/barriers/scene.py room OUT [main|up|wall|door|cage|debris|props|hole]`,
`scene.py lineup OUT`, `scene.py lineup_b OUT` (needs `cube serve` on $CUBE_SOCKET). Best renders in `renders/`.

References: iron_bars (mesh/pipe greys), oak/spruce planks (boards), orange/white concrete (sawhorse stripes),
oak_sign + lantern (sign scale), white_carpet (fallen tile), the shell's own wallpaper/ceiling_tile PNGs (variants
are drawn on top of those files' pixels so they tile into the shell).

1. Chain-link mesh: period-4 diamonds read as TV static/dither in the room; period 8 (two diamonds a block) reads as
   chain-link and tiles vertically. Lighter wires (galvanised, not iron) so it doesn't go dark against wallpaper.
   Dull spots on the pipe read as rings on the posts: removed.
2. Barricade: boards first too dark (chocolate) at the doorway, then lighter weathered pine; geometry nail heads
   (1x1 px studs) read as big black rivets -> painted single nail pixels on the front sheet only (back sheet plain).
   Boards kept to 16 px (18 px overhang stretched texels). Doorway still renders darker than open-room boards:
   cube's light inside a wall gap, same boards in open light match oak's brightness.
3. Sawhorse: legs reuse the fence pipe texture; legs lengthened so the rotated feet reach the floor; model had no
   parent -> item had no display transforms (huge in GUI): parent block/block.
4. Wet floor sign: first build had the panels' rotations swapped (pictogram on the inside of the A). Pictogram went
   through ~9 drafts at 7x8 px; the "J" figure (leaning back, leg kicked up, floor line) is the one that reads.
   Panel 12 tall so the floor line isn't the panel's bottom edge.
5. Peeling wallpaper: first a blob with a white torn rim and a roll under it read as red cupcakes/mushrooms. Redone
   as dog-ears: the paper torn over a triangle and folded back along the diagonal (mirrored flap of the paper's back,
   shorter tip = curl), a darker lifted edge instead of a white rim, shadow under the flap. Made bigger; one variant
   mirrored so they don't all fold the same way; tear jaggedness only bites into the paper (no crimson spikes).
6. Broken ceiling tile: texture variants (cracked, corner, hole) on the down face only; 'missing' variants are
   geometry (T-bar flanges sampling the tile texture's own grid edge, dark cavity 9 px deep, optional hanging cable).
   Corner break was a thin hook shape -> bigger triangle with a ragged diagonal. Item shows the hole on its top face.
7. Fallen tile: pieces were scraps -> one tile's worth of pieces (quartered / half + bits / scattered), bigger
   pieces lose a corner (L of two boxes) so outlines aren't all rectangles; overlapping pieces offset 0.02 to avoid
   z-fighting; side uv clamped inside the sheet (check warning).
8. Sheets with unused areas (sawhorse, fallen) were flagged off-style for their black fill: filled with the sheet's
   own colours.
9. Peeling wallpaper rework (owner: the dog-ears read as red-and-white stickers / candy flags). Now vertical strips
   let go at the top edge and hang curled (dull manila back of the paper, lit on top, shaded under, one shadow row),
   plus a seam lifting as a long ragged lens with its curled edge. Crimson darker and greyer, its own 4 px stripe.
   Caught on the way: a seam sliver + tiny strip read as a stick figure / cross; a 5x6 strip read as a hanging bat
   with a bright motif dot as its eye (motif replaced by stripes, strips made longer than wide); 1 px per-row edge
   jitter read as zigzag (edges now hold a few rows, then jog); a second random shadow row under the roll read as
   teeth. Strips start at the block's top edge, so they belong in the top wall row under the ceiling (or under
   another peeling block). Renders: renders/peeling_wallpaper_room.png, renders/peeling_wallpaper_textures.png.

Final: `cube check backrooms` 0 errors, 3 warnings (all pre-existing fluorescent_light "shade"); `cube lint project`
0/662 faces off 16 px/block, 0/83 textures off-style. Remaining "check" flags are deliberate: chain_link_mesh (a
1 px wire lattice, like iron bars), broken_ceiling_tile_hole/corner (black hole on a white tile), sawhorse/sign
(high-contrast stripes and black print), peeling_wallpaper_heavy (crimson on yellow), item/chain_link_fence (mesh
sprite has no outline, like vanilla iron_bars).
