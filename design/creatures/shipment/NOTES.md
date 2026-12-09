# The Shipment (Level 1, mythical)

Once per world, out in the container yard, one rust-red container has a fresh bolt seal on its doors, and something
in it knocks when you walk past. Open it and what is inside is for you. The event to tell someone about: the knocking
stopping the moment you touch the seal; the doors swinging open on a figure wrapped head to foot in film and
strapping, standing very still at the far end; then the plastic tearing. After that it is yours: it shuffles after you,
slow, and it never stops. Run far enough and you hear something heavy set down in the dark behind you.

Files: `model.py` (parts and animations), `paint.py` (skin, spawn egg), `waybill.py` (the drop's sprite, item and egg
JSON), `seal.py` (the bolt seal block), `build.sh` (model, skin, Java export). Sounds: `tools/creaturesounds/shipment.py`.
Code: `entity/Shipment.java`, `entity/ShipmentData.java` (the container, the knocking, once-per-world state, redelivery
of a Shipment left behind unloaded), `block/level1/BoltSealBlock.java`, `item/WaybillItem.java`,
`client/entity/shipment/`. Tests: `ShipmentTests` (headless: `scripts/test shipment`), `ShipmentQa` (`scripts/qa shipment`).

## The container
- Its slot is the world lane's `Level1Layout.shipmentSlot()`: {x0, z0, x1, z1, facing}, a 3 x 12 ground slot in the
  container yard whose middle is 450-1100 blocks from the origin, left empty by the generator (no container, no lamp)
  with clear floor in front of its doors.
- `ShipmentData` stamps it there the first time a player comes within 112 blocks (dark: no one sees it appear): the
  world lane's `SHIPPING_CONTAINER` in rust (COLOR 3) three high, `CONTAINER_DOORS` across its door end, a passage one
  wide and two high up its middle inside, and the bolt seal (`backrooms:bolt_seal`: a steel bolt through the lock
  rod's handle, a yellow plastic barrel, a numbered tag) hanging on the middle door at chest height.
- Sealed, it knocks: three dull blows on the steel, the box booming round them, every 5-12 s while a player is within
  20 blocks; within 6 now and then instead something shifting inside (film crackling, feet dragging on the steel).
- The seal: use it three times (it creaks and rattles), or once with a crowbar. The knocking stops at the first touch,
  for good. The third pull snaps it: a crack, the bolt pinging off the concrete, the lock rods turning, a long hinge
  groan and the door banging on its stop. The door end's middle opens two high. It is inside, at the far end.

## The Shipment
- Model (cube, 128 x 64): about a man's height, stooped, hitbox 0.8 x 1.9. Milky grey stretch film wound round and
  round, yellow strapping round the chest, waist and over the shoulders with steel seals, kraft card corner boards on
  the shoulders, brown tape round the jaw, a shipping label on its left breast. The film is pulled tight over a face:
  a brow and a nose press out through it, shadows where the eyes and mouth are. Legs wrapped together at the shins.
- Animations: `bound` (packed: upright, arms strapped to its sides, still; a slow weight shift now and then), `wake`
  (1.6 s: shudders, wrenches its arms out of the straps, torn film left hanging at the wrists, the head comes up),
  `walk` (short shuffled steps, the whole body rocking side to side, arms swinging dead), `idle` (head tilting as if
  listening through the film), `windup` (both arms up over its head, the body leaning back; holds), `strike`.
- Packed it waits until someone comes within 6 blocks in its sight, 8 s pass (`WAKE_AFTER` 160 ticks), or it is hit;
  then it tears free (`TEAR` 32 ticks: film stretching, splitting, a strap snapping).
- Then it delivers itself to its consignee, the one who opened it: about 2.6 blocks a second (a walking player pulls
  away; a sprinting one easily), ignoring light. In reach (2.4) both arms go up (`WINDUP` 24 ticks, the time to step
  back) and come down: blunt, 9, to the head, torso or an arm; 2.5 s between. Never kills from full.
- Redelivery: when its consignee is more than 56 blocks off, or more than 20 off and out of its sight 10 s, it is
  picked up and set down again 24-34 blocks from them, out of their sight, behind them if it can be, with a heavy thud
  (a pallet jack's valve, something set down) heard ~48 blocks: at most once every 30 s (`REDELIVER_GAP`). Left behind
  in chunks no one has loaded, `ShipmentData` redelivers a copy with the health it had; the stale one, if its chunk
  ever loads, discards itself. Only ever one.
- With its consignee gone (dead, out of Level 1, in creative) it takes anyone within 24 as its consignee; with no one,
  it stands where it is until someone comes.
- 140 health, 6 armour, no knockback. Killed, it is done for the world (`ShipmentData.DONE`): nothing comes again.
- The way out (one life): it is slow, it telegraphs every blow, and each redelivery is announced by the thud. You can
  outwalk it for good by leaving Level 1, keep ahead of it while you look for a way out, or stand and fight it.

## Drop: the Waybill (mythical)
The paperwork that came off it: a carbon-set waybill with your name in the consignee box. Held up and read through in
Level 1 (3 s), it delivers whoever holds it, and anyone within 4 blocks, to where it is made out to: the dispatch bay,
on the hazard paint at the trailer's open doors (the places lane's `Level1Landmarks.dispatchStand()`), Level 1's
once-a-world way out, 1000-1400 blocks from the origin. One use. Anywhere else, or in a world with no dispatch bay, it
is only paper. Why this: the Shipment and the dispatch bay are the two halves of the same freight; killing what was
delivered to you gets you its route out. It doesn't end the run for you: you still have to climb into the truck.

## How rare (the arithmetic)
Once per world, never again. Its knocking is heard within 20 blocks, so a player finds it by passing within about 20
blocks of one container in a ring 450-1100 blocks from the origin: sweeping 40 blocks wide over
pi (1100^2 - 450^2) = 3.2 million square blocks is about 79,000 blocks of walking, about 11 hours at 2 blocks a second,
counted from first reaching the ring. A player who goes looking in the container yards (the note "Sealed" points
there) finds it sooner. Most players 10+ hours into Level 1; many never.

## Sounds (tools/creaturesounds/shipment.py, levelled against vanilla)
knock (2), shift (2), seal_tug, seal_snap, doors, tear, step (4, a shuffle: feet dragging, a weight set down),
crinkle (3), windup (film stretching), strike (a heavy dull blow), hurt (3, a crunch of plastic, a muffled sound
under it), death (it folds over, a long crackle settling), delivered (heard far). The item: unfold (stiff paper).

## Tests
Headless (`ShipmentTests`): its slot (450-1100 out, 3 x 12, doors at an end, clear floor in front), nothing stamped
while no one is near, stamped (steel, doors, seal) when someone comes within 112; the Waybill is only paper outside
Level 1. In the yard: knocking while a player is near; two pulls don't break the seal and the knocking stops; the
third snaps it and opens a doorway two high; it is inside packed, addressed to the opener; it stays packed with no one
close and tears free after `WAKE_AFTER`; it comes out to the player, winds up and strikes the head/torso/arms without
killing; a step back makes it miss; left 70 blocks behind it is redelivered 24-34 blocks off out of sight, not again
for 30 s; left behind unloaded, a copy is redelivered with its health and only one is about; killed it is done for the
world and leaves the Waybill; the Waybill delivers its holder and a friend 2 blocks off to the dispatch bay, not
someone 12 off. `DropsTests`: 100 killed drop 100 Waybills. In game (`ShipmentQa`): the sealed container in a
flashlight's beam, the seal close, the doors open on it packed, close up as it comes, the Waybill in hand, its Codex page.
