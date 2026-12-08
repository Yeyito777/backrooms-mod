# Backrooms general items (44)

id | name | suggested default rarity | held preset | notes
backrooms:almond_water | Almond Water | uncommon | generated | drink: sanity + thirst
backrooms:bottled_water | Bottled Water | common | generated | drink: thirst
backrooms:dirty_water | Dirty Water | common | generated | drink: thirst, risky
backrooms:empty_bottle | Empty Bottle | common | generated | refillable
backrooms:empty_can | Empty Can | common | generated | junk found in Level 0 containers (sprite: src/level0/paint.py)
backrooms:canned_food | Canned Food | common | generated | 
backrooms:energy_bar | Energy Bar | common | generated | 
backrooms:energy_drink | Energy Drink | uncommon | generated | 
backrooms:moth_jelly | Moth Jelly | rare | generated | food: sanity; fridge loot; 30% drop from a Hummer killed by a player
backrooms:thermos | Thermos | uncommon | generated | source: supplies loot
backrooms:bandage | Bandage | common | generated | 
backrooms:splint | Splint | common | generated | 
backrooms:tourniquet | Tourniquet | uncommon | generated | 
backrooms:antiseptic | Antiseptic | uncommon | generated | 
backrooms:painkillers | Painkillers | uncommon | generated | 
backrooms:sedatives | Sedatives | rare | generated | source: medical + office loot
backrooms:adrenaline | Adrenaline | rare | handheld | source: medical loot
backrooms:suture_kit | Suture Kit | uncommon | generated | 
backrooms:first_aid_kit | First Aid Kit | rare | generated | 
backrooms:tweezers | Tweezers | common | generated | health: pull a shard safely
backrooms:blood_bag | Blood Bag | rare | generated | health: +0.375 L blood, injected; source: medical + fridge loot
backrooms:flashlight | Flashlight | uncommon | generated | tag backrooms:gear/light; right click on/off, beam = real block light 14 where the look ray lands (18 blocks) + 6 at the holder; 12 min charge (bar), flickers under 40 s, flat: right click puts in a battery (or drop a battery onto it); worn = on (item/Lights)
backrooms:battery | Battery | common | generated | recharges a flashlight (consumed)
backrooms:glowstick | Glowstick | common | generated | tag backrooms:gear/light; right click cracks one (lit sprite, unstackable): light 10 held, worn or on the floor for 9 min, then gone
backrooms:lighter | Lighter | common | generated | right click lit/shut: light 8 + 2 C warmth in hand, 5 min fuel (bar), shuts when put away; lights candles/campfires, fire on things that burn
backrooms:fluorescent_tube | Fluorescent Tube | common | handheld | right click a dead or flickering fixture from below: new tube, steady for good 
backrooms:fuse | Fuse | common | generated | 
backrooms:walkie_talkie | Walkie-Talkie | rare | generated | creature detector: static rises within 24 blocks of a hostile; use = key chirp (curio/Walkie); source: office loot; supplies 1.5% per container
backrooms:keycard | Keycard | rare | generated | source: office loot; Dangler killed by a player 12%
backrooms:noclip_compass | Noclip Compass | epic | compass frames | needle on the nearest exit (world/LevelExits); 32 frames by src/curios/compass.py; source: office 2.5% / maintenance 1% per container
backrooms:stopped_clock | Stopped Clock | legendary | generated | use: freezes hostiles within 32 blocks for 8 s, 10 min cooldown (curio/TimeStop); source: office 0.6% per container
backrooms:exit_key | Key to the Exit | mythical | generated | 
backrooms:crowbar | Crowbar | uncommon | handheld | 
backrooms:box_cutter | Box Cutter | common | handheld | 
backrooms:duct_tape | Duct Tape | common | generated | 
backrooms:rope | Rope | common | generated | use: rope barricade recipe (4 barricades); source: supplies, string recipe, Dangler drop 30%
backrooms:valve_key | Valve Key | uncommon | generated | 
backrooms:pipe_patch | Pipe Patch | common | generated | 
backrooms:cloth_scrap | Cloth Scrap | common | generated | source: Sop drop (1-3)
backrooms:wallpaper_scrap | Wallpaper Scrap | common | generated | source: Level 0 junk/maintenance; Tenant drop (2-5); box cutter or crowbar on peeling wallpaper
backrooms:scrap_metal | Scrap Metal | common | generated | 
backrooms:note | Note | common | generated | readable note; source: Tenant killed by a player 35%
backrooms:backpack | Backpack | uncommon | generated | tag backrooms:gear/backpack; worn: a 13 x 7 grid in the free space, stored on the item (curio/Backpack); source: supplies 4% / junk 2% per container
backrooms:crafting_backpack | Crafting Backpack | rare | generated | tag backrooms:gear/backpack; worn: the inventory opens as the workbench, anywhere; no storage (curio/CraftingPack); source: recipe empty backpack + #backrooms:workbenches; sprite src/curios/crafting_backpack.py

Sprites: `src/main/resources/assets/backrooms/{items,models/item,textures/item}/`, names in `lang/en_us.json`.
`items.png`: all 40 at GUI 3x, vanilla items in the bottom row. `src/batch-*/` are the scripts (batch-E: tweezers, blood bag, painted straight into the mod) that painted them
(made with cube in staging folders under ~/Workspace/research/backrooms-items; paths in them point there).
Not registered in Java yet; the rarity column is the suggested default backrooms:rarity.
