# Backrooms general items (43)

id | name | suggested default rarity | held preset | notes
backrooms:almond_water | Almond Water | uncommon | generated | drink: sanity + thirst
backrooms:bottled_water | Bottled Water | common | generated | drink: thirst
backrooms:dirty_water | Dirty Water | common | generated | drink: thirst, risky
backrooms:empty_bottle | Empty Bottle | common | generated | refillable
backrooms:empty_can | Empty Can | common | generated | junk found in Level 0 containers (sprite: src/level0/paint.py)
backrooms:canned_food | Canned Food | common | generated | 
backrooms:energy_bar | Energy Bar | common | generated | 
backrooms:energy_drink | Energy Drink | uncommon | generated | 
backrooms:moth_jelly | Moth Jelly | rare | generated | food: sanity; 30% drop from a Hummer killed by a player
backrooms:thermos | Thermos | uncommon | generated | 
backrooms:bandage | Bandage | common | generated | 
backrooms:splint | Splint | common | generated | 
backrooms:tourniquet | Tourniquet | uncommon | generated | 
backrooms:antiseptic | Antiseptic | uncommon | generated | 
backrooms:painkillers | Painkillers | uncommon | generated | 
backrooms:sedatives | Sedatives | rare | generated | 
backrooms:adrenaline | Adrenaline | rare | handheld | 
backrooms:suture_kit | Suture Kit | uncommon | generated | 
backrooms:first_aid_kit | First Aid Kit | rare | generated | 
backrooms:tweezers | Tweezers | common | generated | health: pull a shard safely
backrooms:blood_bag | Blood Bag | rare | generated | health: +0.375 L blood, injected
backrooms:flashlight | Flashlight | uncommon | generated | tag backrooms:gear/light
backrooms:battery | Battery | common | generated | 
backrooms:glowstick | Glowstick | common | generated | 
backrooms:lighter | Lighter | common | generated | 
backrooms:fluorescent_tube | Fluorescent Tube | common | handheld | 
backrooms:fuse | Fuse | common | generated | 
backrooms:walkie_talkie | Walkie-Talkie | rare | generated | 
backrooms:keycard | Keycard | rare | generated | 
backrooms:noclip_compass | Noclip Compass | epic | generated | 
backrooms:stopped_clock | Stopped Clock | legendary | generated | 
backrooms:exit_key | Key to the Exit | mythical | generated | 
backrooms:crowbar | Crowbar | uncommon | handheld | 
backrooms:box_cutter | Box Cutter | common | handheld | 
backrooms:duct_tape | Duct Tape | common | generated | 
backrooms:rope | Rope | common | generated | 
backrooms:valve_key | Valve Key | uncommon | generated | 
backrooms:pipe_patch | Pipe Patch | common | generated | 
backrooms:cloth_scrap | Cloth Scrap | common | generated | 
backrooms:wallpaper_scrap | Wallpaper Scrap | common | generated | 
backrooms:scrap_metal | Scrap Metal | common | generated | 
backrooms:note | Note | common | generated | readable note
backrooms:backpack | Backpack | uncommon | generated | tag backrooms:gear/backpack

Sprites: `src/main/resources/assets/backrooms/{items,models/item,textures/item}/`, names in `lang/en_us.json`.
`items.png`: all 40 at GUI 3x, vanilla items in the bottom row. `src/batch-*/` are the scripts (batch-E: tweezers, blood bag, painted straight into the mod) that painted them
(made with cube in staging folders under ~/Workspace/research/backrooms-items; paths in them point there).
Not registered in Java yet; the rarity column is the suggested default backrooms:rarity.
