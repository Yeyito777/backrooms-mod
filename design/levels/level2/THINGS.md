# Level 2's things: details, furnishings, fixtures, items

What lies about in the tunnels, what the tunnels are fitted with, and what you can carry. Placement is a pure
function (`world/Level2Details`, block states in `world/Level2DetailStates`), filled into each column last by one hook
line in `Level2ChunkGenerator.column`. Blocks in `block/level2/Level2Things`, items in `item/Level2Items`. Anything
touching steam goes through `world/Level2Pressure`.

## Items, and what each costs you

| Item | Tier | Does | Costs |
|---|---|---|---|
| Pipe wrench | common | unbolts floor hatches and tool cribs; a tool on pipework | |
| Rag | common | dip it in water: a wet rag cools you (thirst back to normal for 3 min) and turns dry again | a trip to water |
| Plumber's tape | common | wraps a cracked joint: sealed for 3 min, then it pops | it lets go when you're past it, or not |
| Pressure gauge | uncommon | clamp it on any pipe of a line: the needle shows its pressure, a tick per step | nothing on screen: you read the dial |
| Heat suit | uncommon | steam hits the body at a fifth | thirst x1.25, and every stride swishes (crouch to keep it quiet) |
| Steam mask | rare | steam can't reach the face; the body takes half | the world shrinks to two fogged lenses, and your own breathing fills your ears (faster when you run) |
| Portable valve handle | rare | turns a gate valve set in a line's pipe, mid-tunnel | |
| Master valve key | epic | cranks a line's pressure door open for a minute, whatever the line | the only generated sources: a tool crib (about one in nine) and the overseer's desk |

The mask is the level's walkie-talkie: in a curtain of steam it's the thing to have, but outside it you can't see the
edges of the tunnel and can't hear what's knocking along the pipe over your breath. The suit is the quieter
trade: safe to walk through a jet, but everything nearby hears you coming and you drink a quarter more.

Recipes (`recipe/level_2`, `tools/level2things/data.py`): rag, wet rag (rag + dirty water), plumber's tape, pipe patch
from tape, pipe wrench, pressure gauge, heat suit, steam mask, portable valve handle (plus the two older ones).

## Fixtures

- **Gate valve** (in a line's pipe, mid-stretch): the portable valve handle turns the whole line from here; by hand it
  won't move, nor while a valve chain holds the line's wheel.
- **Relief valve** (on the wall beside a line, a pull lever): pulled with 2+ pressure in the line, it blows down: a roar
  and a column of steam out of the horn for two seconds (it scalds), then the line has nothing for 30 s and builds back
  by itself. A way through a live stretch, if you stand aside. A third of them weep: a harmless hiss now and then.
- **Sump pump**: pull the cord (it catches two times in three); it runs a minute, loud, and drains the water it reaches,
  highest first. Pumps sit in pump rooms and lean toward the flooded sumps.
- **Floor hatch**: bolted; a pipe wrench unbolts it, then it opens onto a cubby crate (`cubby` table).
- **Tool crib**: a bolted cage; it rattles if you try it, the wrench unbolts it (`tool_crib` table).
- **Shower**: pull its chain: twenty seconds of water; standing in it cools you, soaks every rag you carry and puts out
  fire.
- **Cracked joints** take plumber's tape (`CrackedJointBlock.TAPED`); a pipe patch replaces the tape.

Steam damage (`Level2Pressure.scald`): picks a part (head, torso, an arm), then the mask (head x0, rest x0.5) and the
suit (body x0.2). Before this lane, steam (`backrooms:scalded`) passed straight through to vanilla health and the health
model scored it blunt; it now hurts a body part as a burn (`health/Health.passThrough`, `health/Damage.kind`).

## Details and furnishings

Tunnels between nodes (`stretch`): a gate valve at the middle of a coloured line's stretch, a relief valve on the wall
beside a line, a junction box, a fallen length of pipe. Floors (`floor`): puddles, soot, rag piles against a wall, a
drain grate at some node centres, and in the furnace works coal spilled against the walls (the places lane's coal
heap). Nothing stands in the sumps' water, and nothing goes inside the places lane's sites (`Level2Landmarks.covers`).

Furnishings take a plain node with a blind side (dead ends first, then bends and junctions now and then): showers,
tool crib, pump set, floor hatch, junction bank, workbench (with a toolbox), rest nook (a bedroll, and at its head the sleeper's locker, `lockers` table, or a crate), pipe stock.
The layout has no plain 5 x 5 rooms today, so these sit in 3 x 3 dead ends and junction bays.

Region leanings (`Level2Details.PUDDLE_LEAN`, `SOOT_LEAN`, faded in from the border): puddles x3 by the sumps and x2 in
the cold mains, soot x4 round the furnaces and x2 in the steam galleries. Pump sets x3 in the flooded sumps, showers
x2.5 in the furnace works, junction banks x2 in the galleries, workbenches and rest nooks x1.6 in old brick, pipe stock
x1.8 in the cold mains.

## Census (seed 0, 1024 x 1024; N = sqrt(area / count), design/rarity/WORLD.md)

`scripts/test level2things` (`detail_tiers`) prints it and checks each tier.

| Thing | N | Tier |
|---|---|---|
| puddle | 13 | common |
| soot | 13 | common |
| drain grate | 18 | common |
| rag pile | 22 | common |
| fallen pipe | 30 | uncommon |
| junction box | 30 | uncommon |
| coal heap | 31 | uncommon (furnace works only: common there) |
| gate valve | 44 | uncommon |
| junction bank (room) | 40 | uncommon |
| pipe stock (room) | 52 | uncommon |
| pump set (room) / sump pump | 53 / 62 | uncommon |
| hatch (room) / floor hatch | 59 / 65 | uncommon / rare |
| workbench (room) | 62 | uncommon |
| rest nook (room) | 65 | rare |
| showers | 68 | rare |
| tool crib | 74 | rare |
| relief valve | 101 | rare |
| a sleeper's locker (half the rest nooks) | 153 | rare |

Furnishings counted by room (`room:`) include rooms whose pieces a shape or a site later kept out.

## Loot (`tools/level2loot/gen.py`)

landing (always a rag now), locker, stash, toolbox, and new: tool_crib, cubby, lockers (the places lane's locker
room), overseer (its desk: always a note, the master valve key at weight 4).

## Assets and checks

`python3 tools/level2things/gen.py` (textures, models, blockstates, item sprites, the gauge's needle dispatch,
equipment layers, the mask's lens overlay; `cube check` 0 errors), `tools/level2things/sounds.py` (from scratch),
`tools/level2things/lang.py` (names, Codex lines, subtitles, sounds.json), `tools/level2things/data.py` (recipes,
the rag pile's drops). Headless: `scripts/test level2things`. In game: `scripts/qa level2things` (each furnishing and
detail where generated, a joint jetting bare and through the mask, a taped joint, a relief valve blowing, a shower
running, a pump draining its flooded room, the items).
