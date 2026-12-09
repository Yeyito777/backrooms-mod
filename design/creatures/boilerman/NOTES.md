# The Boilerman (Level 2, mythical)

A hunched giant of riveted boiler plate grown into the firebox of one boiler in the whole of Level 2: no legs, its
base a skirt of slag and plate, a flexible flue running from its spine back into the fire. A barrel chest with a little
furnace door where a heart would be, a domed head with one round glass port. Asleep it is slumped over its knuckles in
front of the firebox, the key cage at its feet, and passes for more of the boiler.

Files: `model.py` (parts and animations), `paint.py` (skin, glow layer, spawn egg), `heart.py` (the drop's sprite and
item files), `build.sh` (all of it through a cube server, then the Java model classes). Sounds:
`tools/creaturesounds/boilerman.py`. Code: `entity/Boilerman.java`, `item/BoilermansHeartItem.java`,
`client/entity/boilerman/BoilermanRenderer.java`.

## The one idea: it breathes the boiler at you

The bar is Level 0's: suspected more than seen, sound first. The only sign of it is sound. Every boiler in Level 2
rumbles from its direction (Level2Pressure). Under its boiler's rumble, and only that boiler's, a slow double
heartbeat comes from the same direction, out to 200 blocks, faint at the edge (`Boilerman.heartbeat`, every 3 s
between the rumbles; every second once it is awake). You hear it before you know what it is, and the only way to find
out is to fill that sector's three lines and open its boiler room.

- A survival player within 16 blocks in its sight wakes it: 2.5 s of plate groaning as it heaves up (`wake`).
- Then over and over:
  - It turns to them and draws breath, 1.5 s: the flue swells, the port and the heart's grate light, a loud
    rising suck. The aim locks for the last 0.4 s.
  - It breathes for 2 s: a 25° cone, 15 blocks. A burn every half second to the head, torso or an arm, and each
    one breathed in scalds the lungs. It turns only 0.8°/tick while breathing, so a step out of the cone as the aim
    locks gets you out.
  - It sags, spent, for 2.5 s and takes double damage: the time to hit it.
- Ways out: the drum behind it (the breath can't reach round it), the side walls (step out of the cone), the door. It
  never moves. One breath never kills from full; about five do (BoilermanTests).
- Nobody within 28 blocks for 10 s and it slumps back to sleep, mending in the fire (1 HP a second).
- 150 health, armour 8, immune to fire and knockback.

## Once per world

`Boilerman.Data` (saved data, `backrooms:boilerman`):
- The first time anyone is in Level 2, a boiler is picked from the seed, 450-900 blocks from where that player came
  down (its room's middle at least 450).
- The Boilerman is put in that room (asleep, facing the door) whenever a player comes within 96 blocks of the boiler,
  and is not saved with the chunk: walk away and come back and it is there again, mended.
- Killed, the stage goes to 2: no heartbeat, never again.

Rarity arithmetic (also above `Codex.CREATURE_RARITY`):
- The ring is π × (900² − 450²) ≈ 1.9M blocks², about 116 sectors of 128 × 128.
- Its heartbeat carries 200 blocks, about 8 sectors' worth of ground.
- A player wandering out there first hears it after combing about half the ring: about 7 patches of about 8 sectors at
  about 7 minutes a sector, so about 7 h.
- Add getting 450+ blocks out and filling that sector's three lines to open its boiler room: 10 h or more, and once
  only.

## Its drop: the Boilerman's Heart (mythical)

A heart of riveted boiler iron, two pipe stubs for vessels, the fire showing through a little furnace door in it.
Pressed to the pipe of a live line (pressure up), it takes the line's whole head of steam, and you with it. You come out
at the line's far end, 1.5 blocks short of its end node: the valve end or the inlet by the boiler room, whichever is
farther from you along the line.

The cost (help that costs you comfort): the line is left dead and empty. Its doors drop, its laggers fall, and the
lines you had filled for the boiler room are undone. The rush also rings the line for any Plumber on it
(`Plumber.ring`), so you arrive somewhere you didn't choose, having told the line where. On a dead line it only knocks.
It rests 10 s between rides.

## Sounds (from scratch, levelled against the warden's heartbeat and the ravager)

- heartbeat (2 variants): a soft blow inside a great iron drum, twice, the shell answering.
- wake: plate grinding on plate, rivets pinging, the fire drawing up, a slam.
- inhale: a long suck opening and rising, the flue rattling.
- breath: steam and fire roaring, cracking, throbbing.
- spent: the roar falling to a hiss, the plate ticking as it cools.
- hurt (2 variants): a dull clang on plate and a spit of steam.
- death: metal sinking, a long hiss running down, plates settling, the fire guttering, one last beat.
- rush: the heart's ride, steam roaring down a pipe that rings.

## Checks

`BoilermanTests` (headless):
- site: picked 450-900 out; put in its room when someone is within 96 blocks, in front of the firebox, asleep, facing
  the door, clear of the drum and the cage, not saved; put back when gone; killed, done for good.
- behaviour: woken by a player in its sight; the inhale, breath, spent cycle; burns to the head, torso and arms; one
  breath doesn't kill from full; a steam mask keeps the lungs whole; it never moves; double damage while spent; the drum stops the breath; a step out of
  the cone at the lock dodges it; the breath can kill (5 breaths).
- settles: with nobody near it goes back to sleep.
- heart: knocks on a dead line; on a live one takes you to the far end, standing clear in a tunnel; leaves the line
  dead and empty; a Plumber on the line hears it; then it rests.

`DropsTests`: 100 killed drop 100 hearts.

`BoilermanQa` (in game): asleep, inhale, the breath from the side, spent close up, the heart at a pipe, the ride,
its Codex page.

## Cut or changed

- It doesn't wander or reach: one idea, the breath, with the room as the arena.
- The breath lands through the things lane's `Level2Pressure.scald` (a mask keeps it off the head and halves the
  rest, a heat suit takes four fifths off). Burns alone only weep, so each one breathed in also scalds the lungs
  (`LUNG_SCALD`), which is what kills. A steam mask keeps the lungs whole: the mask is the counter to it.
