# Level 1: details, furnishings, items, fixtures

What the things lane built, how often each turns up, and why. Code: `world/Level1Details` (pure placement),
`world/Level1DetailStates` (blocks), `block/level1/Level1Things` and friends, `item/Level1Items`,
`world/Level1Power` (jumper cables, generators, followers). Art, models, lang and sounds come from
`tools/level1things/{gen,lang,sounds}.py`; loot from `tools/level1loot/gen.py`. Proof: `Level1ThingsTests`
(headless) and `BACKROOMS_QA=things`.

## Rarity

Spacing N = sqrt(area / count), tiers as in `design/rarity/WORLD.md`. A district is 48 x 48 = 2304 columns.
`Level1ThingsTests.detailTiers` measures every row below on seed 0 (furnishings from the plan over 48 x 48
districts, column things over 12 x 12 districts) and fails outside the band.

| Thing | Where | Rate | Count (test) | N | Tier |
|---|---|---|---|---|---|
| Oil stain | open floor columns | 1/260 x region | 1121 / 331,776 cols | 17 | common |
| Floor drain | cell offset (6, 6), 16 a district | 0.36 x region | 755 | 21 | common |
| Hanging chain | open floor, off the lamp rows | 1/240 x region | 726 | 21 | common |
| Cardboard heap | open floor columns | 1/450 x region | 749 | 21 | common |
| Fire-extinguisher cabinet | one pillar face, y 2 | 7% of pillars x region | 136 | 49 | uncommon |
| Locked tool cage | one pillar face, floor | 5% (12% cage districts) | 121 | 52 | uncommon |
| Pallet jack | cell bay | 0.11 x region | 1770 / 2304 districts | 55 | uncommon |
| Dead forklift | cell bay | 0.13 open, 0.08 else | 1592 | 58 | uncommon |
| Scissor lift | cell bay | 0.09 x region | 1632 | 57 | uncommon |
| Conveyor segment (4-6) | cell bay | 0.09 x region | 1801 | 54 | uncommon |
| Site trailer (3 x 7) | open-floor cell bay | 0.16 x region | 1452 | 60 | uncommon |
| Cardboard pile (furnishing) | cell bay | 0.10 | 1361 | 62 | uncommon |
| First-aid station | one pillar face, y 2 | 1.6% (x3 on landings) | 37 / 12x12 | 95 | rare |
| Security booth (3 x 4) | cell bay | 0.02 x region | 394 | 116 | rare |
| Vending machine | cell bay | 0.018 x region | 359 | 122 | rare |
| Portable generator kit | cell bay | 0.016 x region | 308 | 131 | rare |

Per-cell chances look high because few cells qualify: the 4 middle cells round the breaker's pillar are skipped,
landing and lift districts hold no furnishings, rack districts have only their end lanes, a furnishing must fit
its bay, and one cell holds one thing. Arithmetic, pallet jack: 1770 in 2304 districts is 0.77 a district, so
N = sqrt(2304 / 0.77) = 55.

Region leanings (order Loading, Cold storage, Drainage, Machine hall, Parking, Offices): forklifts and pallet jacks
to Loading; conveyors to the Machine hall (x3.5); scissor lifts to Parking and the Machine hall; trailers and
vending machines to Offices; booths to Parking; drains to Drainage (x3); oil stains to Parking and the Machine
hall, never in Cold storage. A faulty breaker box: about 1 district in 6 (`Level1DetailStates.faulty`), never a
landing's or a lift's.

## Items (8)

| Item | Tier | Source | Does |
|---|---|---|---|
| Wire spool | common | stores, parts, cages; crafted | crafts into fuses, wired can alarms |
| Work gloves | common | stores, cages, safety; crafted | in either hand, a faulty breaker can't shock you (wears 1 a touch) |
| Road flare | common | stores, cages, safety | use: strike one (light 15, red sparks, 60 s); use again: throw it, it burns where it lands |
| Work light | uncommon | stores, cages, parts; generator kits | place it: a battery lamp (light 14, dims on its last step, 8 steps of 30 s); a battery refills it |
| Multimeter | uncommon | cages, parts; crafted | on a breaker: a beep per missing fuse, a buzz if it's faulty, the reading in the action bar |
| Jumper cables | rare | cages, parts; crafted | on a dark box beside a lit district: powers it off the neighbour for as long as that stays lit |
| Bolt cutters | rare | tool cages, parts; crafted | snip a tool cage's padlock; cut chain-link fast |
| Master fuse | epic | tool cage and parts tables (weight 1-2), the Linesman (creatures B) | fills a breaker's whole row at once |

## Fixtures

- Vending machine: runs on its district's power (a `Level1Power.Follower`); lit, a press drops a drink (55% water,
  33% energy drink, 12% almond water) until its stock (0-4) runs out. Dark, it clunks.
- Conveyor: runs on district power; carries anyone or anything standing on it.
- Portable generator: pull-start (45% sputter), runs on fuel (1-4 minutes), powers its district while running.
- Tool cage: locked; bolt cutters open it. Extinguisher cabinet, first-aid station: wall containers.
- Breaker box (shared with the world lane): master fuse, jumper cables, multimeter, faulty boxes that spark and
  shock (60% a touch, 2 damage as a burn on the hand that touched it, the action still goes through; gloves stop it).
- Forklift: the horn works. Site trailer and booth doors open by hand.

## Changes from the plan

- The sorting line and the trailer camp are places lane landmarks (epic, `Level1Landmarks`); their blocks are built
  here in `Level1LandmarkBlocks.trailerCamp` / `sortingLine`. A sorting line's conveyor ignores power, its first
  section feeds it and its last discards what rides off (`ConveyorBlock`). `Level1ThingsTests.campAndLine`.
- Swinging lamp: cut. It needs an animated block renderer; Level 1's ceiling lamps are the world lane's and still.
- Truck trailer at a dock: cut. The dispatch bay (mythical) is the one place a truck stands at a dock; ordinary
  docks with trailers would spend its picture.
- Puddles and pallets were already the world lane's.
