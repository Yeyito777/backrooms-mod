#!/usr/bin/env python3
"""Level 0 container loot tables -> data/backrooms/loot_table/chests/level_0/. Regenerate: python3 gen.py

Which container gets which table (or none) is decided in world/Level0Loot.java. Entries: (item, weight, min, max);
"empty" entries make the roll count uneven so two containers of a theme rarely look alike. RARE adds, per table,
items rolled on their own with a fixed chance per container (epic and better finds stay rare however many rolls the
main pool gets). Rough census within 100 blocks of spawn: 30-70 junk, 20-60 supplies, 25-40 maintenance,
10-30 office, 5-13 medical, 1-5 fridges.
"""
import json, os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/data/backrooms/loot_table/chests/level_0")

B = lambda s: "backrooms:" + s
M = lambda s: "minecraft:" + s

TABLES = {
    # Forgotten in a corner long ago: cobwebs and dust, the odd can.
    "cobwebs": ((1, 3), [
        (M("cobweb"), 12, 1, 2), (M("string"), 4, 1, 2), (B("empty_can"), 3, 1, 1), (M("paper"), 3, 1, 2),
        ("empty", 6)]),
    # What people threw in boxes: trash, scraps, the occasional useful thing.
    "junk": ((2, 5), [
        (B("empty_can"), 14, 1, 3), (M("cobweb"), 8, 1, 1), (M("paper"), 8, 1, 4), (B("empty_bottle"), 7, 1, 2),
        (B("cloth_scrap"), 6, 1, 2), (B("wallpaper_scrap"), 6, 1, 3), (M("string"), 4, 1, 2), (M("stick"), 3, 1, 2),
        (B("note"), 2, 1, 1), (B("duct_tape"), 2, 1, 1), (B("battery"), 2, 1, 2), (B("dirty_water"), 2, 1, 1),
        (B("bottled_water"), 1, 1, 1), (B("box_cutter"), 1, 1, 1), ("empty", 8)]),
    # Filing cabinets: paperwork, desk drawer odds and ends.
    "office": ((2, 5), [
        (M("paper"), 16, 2, 6), (M("book"), 3, 1, 1), (B("note"), 4, 1, 1), (M("cobweb"), 5, 1, 1),
        (B("battery"), 4, 1, 2), (B("fuse"), 3, 1, 2), (B("lighter"), 2, 1, 1), (B("painkillers"), 2, 1, 1),
        (B("bandage"), 2, 1, 1), (B("energy_bar"), 2, 1, 1), (B("empty_can"), 3, 1, 1), (B("box_cutter"), 1, 1, 1),
        (B("keycard"), 1, 1, 1), (B("sedatives"), 1, 1, 1), (B("walkie_talkie"), 1, 1, 1), ("empty", 6)]),
    # Crates of stores: food, water, tools, light.
    "supplies": ((1, 4), [
        (B("canned_food"), 9, 1, 3), (B("bottled_water"), 9, 1, 3), (B("almond_water"), 4, 1, 2),
        (B("energy_bar"), 6, 1, 2), (B("rope"), 4, 1, 3), (B("duct_tape"), 4, 1, 2), (B("scrap_metal"), 5, 1, 3),
        (B("fuse"), 3, 1, 3), (B("battery"), 5, 1, 3), (B("glowstick"), 4, 1, 3), (B("fluorescent_tube"), 3, 1, 2),
        (B("bandage"), 4, 1, 2), (B("splint"), 2, 1, 1), (B("box_cutter"), 2, 1, 1), (B("flashlight"), 1, 1, 1),
        (B("crowbar"), 1, 1, 1), (B("thermos"), 2, 1, 1), (M("cobweb"), 4, 1, 1), (B("empty_can"), 4, 1, 2), ("empty", 6)]),
    # Level 0's own spare parts: tubes, fuses, ceiling tiles, wallpaper, the yellow sign.
    "maintenance": ((2, 5), [
        (B("fluorescent_tube"), 12, 1, 4), (B("fuse"), 7, 1, 3), (B("fallen_ceiling_tile"), 7, 1, 4),
        (B("wallpaper_scrap"), 7, 1, 4), (B("wet_floor_sign"), 3, 1, 1), (B("electrical_outlet"), 3, 1, 2),
        (B("duct_tape"), 4, 1, 2), (B("pipe_patch"), 3, 1, 2), (B("scrap_metal"), 4, 1, 2), (B("valve_key"), 1, 1, 1),
        (M("cobweb"), 3, 1, 1), ("empty", 5)]),
    # A toolbox on a workbench: what the bench's recipes need (tape, scrap, rope, string, sticks), the odd tool.
    "workshop": ((3, 6), [
        (B("duct_tape"), 10, 1, 2), (B("scrap_metal"), 10, 1, 3), (B("rope"), 5, 1, 2), (M("string"), 6, 1, 3),
        (M("stick"), 6, 2, 4), (B("cloth_scrap"), 5, 1, 2), (B("battery"), 3, 1, 2), (B("fuse"), 3, 1, 2),
        (B("box_cutter"), 3, 1, 1), (B("crowbar"), 1, 1, 1), (B("empty_can"), 3, 1, 2), ("empty", 4)]),
    # A first-aid box someone left behind.
    "medical": ((2, 4), [
        (B("bandage"), 12, 1, 3), (B("antiseptic"), 5, 1, 1), (B("painkillers"), 5, 1, 2), (B("splint"), 4, 1, 1),
        (B("tourniquet"), 3, 1, 1), (B("tweezers"), 3, 1, 1), (B("suture_kit"), 2, 1, 1), (B("first_aid_kit"), 1, 1, 1),
        (B("sedatives"), 3, 1, 1), (B("adrenaline"), 2, 1, 1), (B("blood_bag"), 1, 1, 1),
        (B("empty_bottle"), 3, 1, 1), (M("cobweb"), 2, 1, 1), ("empty", 4)]),
    # The break-room fridge: drinks, cans, a jar of something.
    "fridge": ((1, 6), [
        (B("bottled_water"), 10, 1, 3), (B("almond_water"), 8, 1, 2), (B("energy_drink"), 6, 1, 2),
        (B("dirty_water"), 4, 1, 1), (B("canned_food"), 5, 1, 2), (B("energy_bar"), 3, 1, 1), (B("moth_jelly"), 1, 1, 1), (B("blood_bag"), 1, 1, 1),
        (B("empty_can"), 8, 1, 3), (B("empty_bottle"), 5, 1, 2), (M("cobweb"), 2, 1, 1), ("empty", 6)]),
    # Under-desk mini fridge: drinks only.
    "mini_fridge": ((1, 4), [
        (B("energy_drink"), 8, 1, 2), (B("bottled_water"), 8, 1, 2), (B("almond_water"), 5, 1, 1),
        (B("dirty_water"), 3, 1, 1), (B("empty_can"), 8, 1, 2), ("empty", 5)]),
}

# (item, chance per container), rolled apart from the table's main pool.
RARE = {
    "junk": [(B("backpack"), 0.02)],
    "supplies": [(B("backpack"), 0.04), (B("walkie_talkie"), 0.015)],
    "maintenance": [(B("noclip_compass"), 0.01)],
    "office": [(B("noclip_compass"), 0.025), (B("stopped_clock"), 0.006)],
}

def entry(e):
    if e[0] == "empty":
        return {"type": "minecraft:empty", "weight": e[1]}
    name, weight, lo, hi = e
    out = {"type": "minecraft:item", "name": name, "weight": weight}
    if hi > 1:
        out["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}
    return out

os.makedirs(OUT, exist_ok=True)
for name, ((lo, hi), entries) in TABLES.items():
    table = {"type": "minecraft:chest", "random_sequence": f"backrooms:chests/level_0/{name}",
             "pools": [{"rolls": {"type": "minecraft:uniform", "min": lo, "max": hi}, "entries": [entry(e) for e in entries]}]
             + [{"rolls": 1, "condition": {"type": "minecraft:random_chance", "chance": c},
                 "entries": [{"type": "minecraft:item", "name": item}]} for item, c in RARE.get(name, [])]}
    with open(os.path.join(OUT, name + ".json"), "w") as f:
        json.dump(table, f, indent=2)
        f.write("\n")
print("wrote", len(TABLES), "tables to", os.path.normpath(OUT))
