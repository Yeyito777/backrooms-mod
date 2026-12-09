# Gameplay loop

Owner Dec 8 2026: "wire this in" for the plan below. Choices made without his pick (open to change): one-way descent
with a real ending, the Codex carries over between worlds, co-op is a bonus (no exit needs two people).

## The run

One life. Getting out is the goal:

**wake → scavenge → work out how this level lets you leave → leave → wake somewhere worse**

- Moment to moment (minutes): push into a few rooms, loot, read or dodge a creature, get back to light.
- A level (15-25 min): find its way out. Every level has its own verb and its own exit; that is where the variety is.
- A run (1-2 h): go deeper until you die or reach the Key to the Exit.
- Across runs: the Codex carries over. Knowledge is the progression: creatures' rules, each level's exit.

Leaving always goes one level deeper (`world/Levels.java`: `register`, `travel`, `descend`). Where you arrive is a
function of the seed and the column you left from, so people leaving through the same exit arrive together. The
client's Waking entry plays on any dimension change.

## Levels

| Level | Verb | Pressure | Way out |
|---|---|---|---|
| 0 The Lobby | orient: map, listen | sanity, wandering | noclip through a **thin wall**; rarer, a **keycard** opens a locked door with an exit sign over it; rarest, a **stairwell** that only goes down |
| 1 Habitable Zone | power: fuses into breaker boxes light districts | the dark holds the danger | a freight lift that runs once its district has power |
| 2 Pipe Dreams | plumbing: valve keys route steam, pipe patches seal leaks | heat (thirst) | the boiler room, which holds the Key to the Exit |
| deeper | one new verb each | | the stopped clock and noclip compass pay off here |

### Level 0
- Thin walls: wall columns in high-decay stretches (`Level0Props.thin`), about one per 100 x 100 blocks, none near the
  spawn. They look like peeling wallpaper and you can walk into them; doing so drops you into Level 1. A faint
  warble comes from them; with sanity under half they bleed crimson dust and warble louder (low sanity shows you
  the way out, and the dark is where sanity goes).
- Keycard: use one on a locked door with an exit sign over it. The keycard is spent, the door stands open for 30 s,
  and anyone who steps into the doorway goes down.
- Stairwell (a landmark, `world/Level0Landmarks`): a concrete stair core standing in a room, an exit sign over its
  door. Its stairs only go down: six flights, 30 blocks below the floor into the dark (the dimension goes down to
  y -32 for it). Reaching the bottom landing (or falling down the well) goes down a level. Rare (about one per
  800-1000 blocks), never within 400 of the spawn, and one is always 400-700 blocks out. It shows on the Level tab once
  you've seen the light at its top.
- A note lies on the carpet 2-3 blocks from where you wake (`Level0Props.looseNote`, block `loose_note`; using it
  picks it up). The first note a player reads ends on the pencilled line THERE IS A WAY OUT. THE WALLS GO SOFT, so a
  run starts with a goal. Loose notes also lie about elsewhere, about two per 100 x 100 blocks.
- Rarer ways out (design/rarity/WORLD.md): a hall of doors (epic) has a signed keycard door among its locked ones;
  the reception (mythical, once per world, 1000-1400 blocks out) is the building's front lobby, and its glass front
  doors let you out of the Backrooms altogether, the same ending as the Key to the Exit.
- Sanity drains in 40 min in the light (was 2 h), 10 min in the dark, so a lost player crosses the reveal line on their
  own around 20 min in.

### Level 1
- Districts of 48 x 48 blocks, most of them dark. You arrive at a lit landing with a small camp (a fuse in the first
  pallet crate) beside its breaker box. Sanity only drains in the dark here and comes back under working lamps, so
  light is where you rest and the dark is where you spend it.
- Power: a district's breaker box (on its middle pillar, emergency light above) needs 1-3 fuses; fuses come from
  crates, shelves and cages. Throw the handle and the district's lamps strike on, outward from the box. Pulling a
  fuse back out darkens a district you have finished with and lends the fuse to the next one.
- Freight lift: one per 4 x 4 districts, signposted by FREIGHT arrows and amber beacons that turn even unpowered. Its
  breaker needs 3 fuses. Call it, step in, the gate shuts after two seconds and everyone in the car goes down to
  Level 2; whoever is outside stays behind.

### Level 2
- Every 128 x 128 sector is one puzzle around a boiler room in its middle; the rumble comes from its direction from
  anywhere in the sector, louder as you near it, and the three line pipes thicken into trunks for the last stretch.
- Three steam lines (red, yellow, blue) run along the tunnel ceilings from a valve wheel deep in the sector to the
  boiler room's wall. A valve key turns a line live or dead. Live lines jet steam from their cracked joints (1 s
  hiss, 3 s curtain across the tunnel, 2 s rest; scalds head, torso and arms) and lift their stash room's pressure
  door; a pipe patch seals a joint for good. One or two lines start live.
- The boiler room's door lifts only with all three lines at full pressure (two gauge panels beside it read the
  three needles), which also blows the latch of the key cage in front of the firebox: one Key to the Exit per boiler
  room. An iron door with an exit sign stands in its far wall to use it on.
- You arrive at the sector's lift landing (a freight lift gate, a crate with a valve key, two patches, water and a
  note), out at the sector's edge on the boiler door's side.
- The Knocker lives in the live lines: it knocks along the pipe after you and bites out of open cracked joints. A
  dead line holds it; a patched joint is shut to it.
- A note lies on the landing's floor in front of you. Level 2 has 15 notes; in story order they cover the boiler
  puzzle, the heat, each creature's tell and way out, then the rarer exits (the outfall, the overseer's wheel, the
  hatch).
- The tunnels are never quiet: far taps, clanks, water hammer, steam, a shovel, steps passing. Something you can't
  place is always somewhere down the line.

### The ending
The Key to the Exit (mythical) lies in Level 2's boiler room. Use it on any door: everyone within 8 blocks gets out.
The screen goes bright, "You got out.", then Go outside / Title Screen. Going outside wakes you in the overworld,
which is the outside. (`player/Run.java`; `Run.DEEPEST` keeps the deepest level reached.)

## Level tab
Exits found in this world show under the map with distance and direction and a marker on it (`client/level/KnownExits`).
Levels add their exit kinds there.
