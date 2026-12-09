# What a level must have

The foundation every level is built to, taken from Level 0 (`LEVEL0.md`). The numbers are a guide to how full a level
should feel, not quotas: cut or swap anything that doesn't serve the north star below.

## North star

Owner, Dec 9 2026, after playing Level 0 through ("a masterclass"): constant dread you can never pin on anything
specific, even knowing every feature; threats you suspect more than see (the Tenant had him crafting with his back in a
corner); ambience that carries it; items whose help costs you comfort (the walkie warns of creatures but sounds
horrible, so carrying it is a choice). Level 0 got there on designers' judgement, without bot play-throughs or rigid
rules: build every level to that feel, the same way. Tiers are the six item tiers (Common .. Mythical); world features get theirs from spacing
(`design/rarity/WORLD.md`), creatures from spawn rates (`Codex.CREATURE_RARITY`).

## 0. Identity

- One look, one sound, one verb, one pressure (design/LOOP.md): the verb is the reason you cross the level, the
  pressure is what makes you hurry.
- A careful first-timer leaves in 15-25 minutes.
- One life: every threat telegraphs, gives a way out, and never one-shots from full health.

## 1. Generation

| Part | Minimum | Notes |
|---|---|---|
| Layout | 1 | Pure function of seed and column (`world/LevelNLayout`), no world reads, so it can be mapped and counted. Shell blocks unbreakable in survival. |
| Regions | 5-6 | Biome-sized (~150-250 block cells), each changing look, props, light and danger; borders blend; the arrival region is the gentle one. |
| Sub-biome | 1 | A patch (epic) where the level's usual structure breaks. |
| Space shapes | 6 | Height and width variation: things above and below the floor, tight and huge spaces, long sight lines, dead ends. |
| Room furnishings | 8 | Themed fills for ordinary spaces. |
| Details | 12 | Single fixtures and props that make rooms read as places. |
| Landmarks | 6 kinds | One-off set pieces, no two touching, none right at the arrival. |
| Tiered features | 35-40 | Common 5+, Uncommon 10+, Rare 10+, Epic 6+, Legendary 2, Mythical 1 (once per world). |
| Codex places | 10+ | `world/Place`, each with a picture (`scripts/qa places`). |
| Guaranteed | 2+ | A note near the arrival; something that makes the first minutes safe (a lit landing, a workbench, a camp). |
| Blocks | ~40+ | All made with cube, in the level's own creative tab; `cube check` and `cube zfight --between` clean (no flush faces that flicker). |

## 2. Creatures: 7, one per tier

| Tier | Role | Rate |
|---|---|---|
| Common | harmless, a sign of something (a light, a safe spot, a danger) | always around |
| Uncommon x2 | the level's everyday threats, each hiding in one of its own features | a few per run |
| Rare | a stalker or puzzle threat with rules to learn | about one per run |
| Epic | strange and memorable, about one per hour of play | |
| Legendary | about one per 3-4 hours, far from the arrival; drops a legendary item | |
| Mythical | once per world at most; drops a mythical item | |

Every creature: hides in a feature of the level, is tied to its verb or pressure where possible, has a readable
tell (sound first), a counter, drops (`loot_table/entities`), a Codex entry and portrait, made with cube, own QA mode.
A spawn rule per creature (try period, chance, cap within 64 blocks, minimum distance from the arrival).

## 3. Items

| Part | Minimum |
|---|---|
| Level items | 8+ new items of the level's own, across tiers: 3 common, 2 uncommon, 2 rare, 1 epic+. Each has a behaviour or a recipe use; at least two change how you do the verb. |
| Creature drops | legendary and mythical creatures each drop a matching-tier item. |
| Loot tables | 6+ themed container tables, some containers empty, scarce by design; distinct items 30+. |
| Recipes | 8+ in `recipe/level_N`, shown on the workbench's current-level side. |
| Every item has a source | `DropsQa` fails otherwise. |

## 4. Mechanics

| Kind | Minimum |
|---|---|
| Verb | 1 system the level is built around, with something to do in every region. |
| Pressure | A vital the level leans on (sanity, thirst, warmth, light), set through a per-dimension hook in `player/Vitals`. |
| Exits | 4 on a ladder: a common one every player can find, a rare one, a legendary one, a mythical one (Level 0's is an ending). All listed by `world/LevelExits` for the compass and shown on the Level tab. |
| Signposting | Exits findable without a wiki: sound, light, layout, notes. |
| Fixtures | 4+ things in the world you can use (sit, switch, pry, refill...). |
| Ambience | A loop per level (per region where it matters) and a distant-sound layer, one sound a minute or so, biased by area and vitals. |
| Notes | 10+, story order, hinting at each exit (`Codex.NOTES_BY_LEVEL`). |
| Codex | Level, items, creatures, places, notes all findable. |

## 5. Tests and tools

- A QA mode per system (`scripts/qa`), headless tests for layout rules (`scripts/test`).
- A map tool and a census tool for the layout, so tiers are measured, not guessed.
- Generators for loot, sounds and block art under `tools/levelN*/`.
- README section and a section in design/LOOP.md.
