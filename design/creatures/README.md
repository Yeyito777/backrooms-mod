# Level 0 creatures: round 1

Four original creatures, one for each part of Level 0 a player learns to trust: the walls, the carpet, the
ceiling and the lights. Each hides in its feature, so the level stays empty-looking until something in it moves.
Built with cube's entity support (`cube -h`, `cube brief`); every model is the game's own format and exports to
Java with `cube entity export`. Not in the game yet: these are designs.

Level 0 constraints every design follows: 3 blocks of room (floor top y 0, ceiling at 3 blocks), no sky light,
fluorescent fixtures at light 15, unlit patches, the dimension's yellow-brown fog from 12 to 72 blocks. The
Level 0 blocks are the mod's own (`src/main/resources/assets/backrooms`).

| Creature | Hides in | Role |
| --- | --- | --- |
| Tenant | the wallpaper | stalker: moves only when unseen |
| Sop | soaked carpet | ambusher: a wet patch that gets up |
| Dangler | the drop ceiling | trap: arms hang through a missing tile |
| Hummer | the fluorescent lights | ambient: harmless, a sign a light is near |

Files per creature: `assets/backrooms/cube/entity/NAME.json`, `textures/entity/NAME/`, renders and notes in
`design/creatures/NAME/`. Stage for renders: `tools/stage.py` (the lit room, the dim back and an unlit corridor
with Level 0 lighting and fog).

## Results

`overview.png`: each creature in Level 0. The first column shows where it hides, the next two show it revealed. Full renders, animation sheets and gifs, and the implementation notes are in each folder's `NOTES.md`.

| Creature | Size | Animations |
| --- | --- | --- |
| Tenant | 2.7 tall, thin; wallpaper skin; two faint glow-layer eyes | idle, walk, turn_head |
| Sop | dormant: a 1.5-block carpet slab; risen: about 1 tall, 2.6 across the feet | dormant, rise, crawl, flatten |
| Dangler | two pale arms hanging nearly to the floor through a missing ceiling tile (hitbox 0.75 × 2.9) | idle, reach, retract |
| Hummer | a moth just under a block across that rests on and circles the fluorescent fixtures | rest, hover, fly |

## Open questions

- Dangler: it needs a missing or open ceiling tile, either a new variant of `broken_ceiling_tile` or a property on it. `retract` assumes it starts from the end of `reach`, and there is no lowering animation.
- Tenant: `turn_head` only turns over the right shoulder. Mirror it in code, or add a second animation.
- Sop: during rise and flatten the legs briefly spread about 3.75 blocks, which is wider than a 3-wide corridor. The risen hitbox should switch in code (about 1.4 × 1.0).
- None of these has been checked in the game. Brightness was matched against cube's lighting only.
- `models/block/fluorescent_light.json` (existing, not part of this round) uses `shade`, which 26.x ignores; `cube check` gives 3 warnings for it.
