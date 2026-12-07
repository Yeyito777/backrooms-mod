# Fixtures lane: check log

Regenerate: `python3 tools/level0props/fixtures/gen.py` (all textures, models, blockstates, items), then
`python3 tools/level0props/fixtures/scenes.py OUTDIR all` (Level 0 room, close-ups, daylight line-up; needs a cube
server on $CUBE_SOCKET with this worktree's src/main/resources as project). Desk under the computers is a stand-in
(stripped birch wood) for the storage lane's desk. Judged renders are in `renders/`.

References: iron/birch door (door palette depth, handle/hinge columns), stone button + lever (wall-plate scale),
oak wall sign + lantern (sign/hanging scale), the Level 0 shell textures (wallpaper, ceiling_tile T-bar, carpet).

1. First state sheets + room: shapes and facings right. Caught: outlet slots read as a big black glyph; wall vent
   slots black bars; CRT lit screen text rows touching, reading as blobs; CRT grey next to the yellow wallpaper; my
   scene door faced away from the room (recessed 13 px into the wall plane, black).
   Fixed: outlet plate 5x9 with 1 px mid-dark slots and a 1 px ground hole; vent slots mid-tone; text one row every
   other row; beige ramp warmed; door placed facing into the wall so it sits flush (see placement note).
2. Lint: 4 faces off 16 px/block (case back used an 8 px region on a 14 px face). Fixed with its own 14x4 region.
3. Items: outlet sprite slots were 3x2 blocks; redrawn with 1 px slots. Vent sprite slots softened.
4. Door pair next to iron doors (front and back): handle landed on the hinge side for both hinge states. Mirrored the
   door textures (vanilla's door models put texture column 15 at the latch side). Now matches iron doors.
5. Ceiling grille looked at straight up in the tile grid: column 15 / row 15 carry the tiles' T-bar, so the grid runs
   through the grille. Screens: 8 lit computers in a row over 5 s: the three variants (prompt, scrolling listing, menu)
   mix by position and never blink in step across variants.

Final: `cube check backrooms` 0 errors, 3 warnings (all pre-existing `"shade"` in fluorescent_light.json, not mine).
`cube lint project`: 0/532 faces off 16 px/block; 2 textures off-style = crt_computer_bezel(_on): mostly-empty sheets
(the bezel's screen opening and unused area), flagged for 'same' 0.74, deliberate.

Not checkable in cube: the rattle and click sounds, block light falloff from the screens/signs beyond cube's
approximation, door behaviour (Java, not run: the game was not launched).
