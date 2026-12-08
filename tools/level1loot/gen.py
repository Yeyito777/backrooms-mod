#!/usr/bin/env python3
"""Level 1 container loot tables -> data/backrooms/loot_table/chests/level_1/. Regenerate: python3 gen.py

Which container gets which table (or none) is decided in world/Level1Loot.java. Entries: (item, weight, min, max);
"empty" entries make the roll count uneven. A table may carry a fixed first pool (always rolled once).
Level 1 is where you catch your breath: more water, almond water, food, fuses and batteries than Level 0.
"""
import json, os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/data/backrooms/loot_table/chests/level_1")

B = lambda s: "backrooms:" + s
M = lambda s: "minecraft:" + s

TABLES = {
    # The landing camp's first pallet: always one fuse (the first breaker you meet), and something to drink and eat.
    "camp": ([(B("fuse"), 1, 1, 1)], (2, 3), [
        (B("bottled_water"), 10, 1, 2), (B("almond_water"), 6, 1, 1), (B("canned_food"), 8, 1, 2), (B("energy_bar"), 6, 1, 2),
        (B("bandage"), 5, 1, 2), (B("glowstick"), 3, 1, 2), (B("battery"), 3, 1, 2)]),
    # Warehouse stock on pallets: provisions first, some electrical spares.
    "stores": (None, (1, 4), [
        (B("bottled_water"), 12, 1, 3), (B("almond_water"), 6, 1, 2), (B("canned_food"), 11, 1, 3), (B("energy_bar"), 8, 1, 2),
        (B("energy_drink"), 4, 1, 2), (B("fuse"), 6, 1, 1), (B("battery"), 6, 1, 3), (B("glowstick"), 4, 1, 3),
        (B("duct_tape"), 4, 1, 2), (B("rope"), 3, 1, 2), (B("scrap_metal"), 4, 1, 3), (B("bandage"), 3, 1, 2),
        (B("empty_bottle"), 4, 1, 2), (B("empty_can"), 5, 1, 2), (B("note"), 3, 1, 1), (B("box_cutter"), 1, 1, 1), ("empty", 6)]),
    # Pallets someone already went through.
    "empties": (None, (1, 3), [
        (B("empty_can"), 10, 1, 3), (B("empty_bottle"), 8, 1, 2), (M("paper"), 6, 1, 3), (B("cloth_scrap"), 4, 1, 2),
        (B("scrap_metal"), 4, 1, 2), (M("cobweb"), 4, 1, 1), (B("note"), 1, 1, 1), ("empty", 8)]),
    # Locked-away stores in the chain-link cages: the good stuff.
    "cage": (None, (2, 4), [
        (B("almond_water"), 10, 1, 2), (B("bottled_water"), 10, 1, 3), (B("canned_food"), 8, 1, 3), (B("energy_drink"), 5, 1, 2),
        (B("fuse"), 9, 1, 2), (B("battery"), 7, 1, 3), (B("flashlight"), 2, 1, 1), (B("first_aid_kit"), 1, 1, 1),
        (B("bandage"), 5, 1, 2), (B("painkillers"), 3, 1, 1), (B("splint"), 2, 1, 1), (B("thermos"), 1, 1, 1),
        (B("moth_jelly"), 1, 1, 1), (B("crowbar"), 1, 1, 1), (B("note"), 3, 1, 1), ("empty", 4)]),
    # Labelled cases on the racks: parts and spares.
    "parts": (None, (1, 4), [
        (B("fuse"), 10, 1, 2), (B("battery"), 10, 1, 3), (B("fluorescent_tube"), 6, 1, 2), (B("duct_tape"), 6, 1, 2),
        (B("scrap_metal"), 6, 1, 3), (B("rope"), 4, 1, 2), (B("glowstick"), 4, 1, 3), (B("pipe_patch"), 2, 1, 2),
        (B("valve_key"), 1, 1, 1), (B("walkie_talkie"), 1, 1, 1), (B("box_cutter"), 2, 1, 1), (B("note"), 2, 1, 1),
        (M("paper"), 4, 1, 3), ("empty", 6)]),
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
for name, (fixed, (lo, hi), entries) in TABLES.items():
    pools = []
    if fixed:
        pools.append({"rolls": 1, "entries": [entry(e) for e in fixed]})
    pools.append({"rolls": {"type": "minecraft:uniform", "min": lo, "max": hi}, "entries": [entry(e) for e in entries]})
    table = {"type": "minecraft:chest", "random_sequence": f"backrooms:chests/level_1/{name}", "pools": pools}
    with open(os.path.join(OUT, name + ".json"), "w") as f:
        json.dump(table, f, indent=2)
        f.write("\n")
print("wrote", len(TABLES), "tables to", os.path.normpath(OUT))
