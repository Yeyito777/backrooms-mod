#!/usr/bin/env python3
"""Level 1 container loot tables -> data/backrooms/loot_table/chests/level_1/. Regenerate: python3 gen.py

Which container gets which table (or none) is decided in world/Level1Loot.java. Entries: (item, weight, min, max);
"empty" entries make the roll count uneven. A table may carry fixed entries (each always given, its own pool).
Level 1 is where you catch your breath: more water, almond water and food than Level 0. Fuses are scarce on purpose
so each is a choice: light a district to rest, or keep three for the freight lift. A table in FUSE also gets a
"<name>_fuse" copy holding one fuse more; Level1Loot picks the copy, by the table's odds and the distance from the
nearest landing (none near a landing). Batteries and glowsticks come slowly enough that the dark still Batteries and glowsticks come slowly enough that the dark still
counts. Tuned by the play-through (scripts/test playthrough, design/levels/level1/PLAYTHROUGH.md).
"""
import json, os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/data/backrooms/loot_table/chests/level_1")

B = lambda s: "backrooms:" + s
M = lambda s: "minecraft:" + s

TABLES = {
    # The landing camp's first pallet: always one fuse (the first breaker you meet), and something to drink and eat.
    "camp": ([(B("fuse"), 1, 1, 1)], (2, 3), [
        (B("bottled_water"), 10, 1, 2), (B("almond_water"), 6, 1, 1), (B("canned_food"), 8, 1, 2), (B("energy_bar"), 6, 1, 2),
        (B("bandage"), 5, 1, 2), (B("glowstick"), 3, 1, 2), (B("battery"), 3, 1, 2),
        (B("road_flare"), 3, 1, 2), (B("work_gloves"), 2, 1, 1)]),
    # A trailer camp's crates: the camp's supplies, without its sure fuse.
    "camp_supplies": (None, (2, 3), [
        (B("bottled_water"), 10, 1, 2), (B("almond_water"), 6, 1, 1), (B("canned_food"), 8, 1, 2), (B("energy_bar"), 6, 1, 2),
        (B("bandage"), 5, 1, 2), (B("glowstick"), 3, 1, 2), (B("battery"), 3, 1, 2),
        (B("road_flare"), 3, 1, 2), (B("work_gloves"), 2, 1, 1)]),
    # Warehouse stock on pallets: provisions first, some electrical spares.
    "stores": (None, (1, 4), [
        (B("bottled_water"), 12, 1, 3), (B("almond_water"), 6, 1, 2), (B("canned_food"), 11, 1, 3), (B("energy_bar"), 8, 1, 2),
        (B("energy_drink"), 4, 1, 2), (B("battery"), 3, 1, 1), (B("glowstick"), 3, 1, 2),
        (B("duct_tape"), 4, 1, 2), (B("rope"), 3, 1, 2), (B("scrap_metal"), 4, 1, 3), (B("bandage"), 3, 1, 2),
        (B("empty_bottle"), 4, 1, 2), (B("empty_can"), 5, 1, 2), (B("note"), 3, 1, 1), (B("box_cutter"), 1, 1, 1),
        (B("wire_spool"), 4, 1, 2), (B("road_flare"), 3, 1, 2), (B("work_gloves"), 2, 1, 1), ("empty", 6)]),
    # Pallets someone already went through.
    "empties": (None, (1, 3), [
        (B("empty_can"), 10, 1, 3), (B("empty_bottle"), 8, 1, 2), (M("paper"), 6, 1, 3), (B("cloth_scrap"), 4, 1, 2),
        (B("scrap_metal"), 4, 1, 2), (M("cobweb"), 4, 1, 1), (B("note"), 1, 1, 1), ("empty", 8)]),
    # Locked-away stores in the chain-link cages: the good stuff.
    "cage": (None, (2, 4), [
        (B("almond_water"), 10, 1, 2), (B("bottled_water"), 10, 1, 3), (B("canned_food"), 8, 1, 3), (B("energy_drink"), 5, 1, 2),
        (B("battery"), 4, 1, 2), (B("flashlight"), 2, 1, 1), (B("first_aid_kit"), 1, 1, 1),
        (B("bandage"), 5, 1, 2), (B("painkillers"), 3, 1, 1), (B("splint"), 2, 1, 1), (B("thermos"), 1, 1, 1),
        (B("moth_jelly"), 1, 1, 1), (B("crowbar"), 1, 1, 1), (B("note"), 3, 1, 1), (B("work_light"), 2, 1, 1),
        (B("multimeter"), 1, 1, 1), (B("bolt_cutters"), 1, 1, 1), ("empty", 4)]),
    # Labelled cases on the racks: parts and spares.
    "parts": (None, (1, 4), [
        (B("battery"), 5, 1, 2), (B("fluorescent_tube"), 6, 1, 2), (B("duct_tape"), 6, 1, 2),
        (B("scrap_metal"), 6, 1, 3), (B("rope"), 4, 1, 2), (B("glowstick"), 2, 1, 2), (B("pipe_patch"), 2, 1, 2),
        (B("valve_key"), 1, 1, 1), (B("walkie_talkie"), 1, 1, 1), (B("box_cutter"), 2, 1, 1), (B("note"), 2, 1, 1),
        (M("paper"), 4, 1, 3), (B("wire_spool"), 7, 1, 2), (B("multimeter"), 1, 1, 1), (B("bolt_cutters"), 1, 1, 1),
        ("empty", 6)]),
    # Padlocked tool cages (bolt cutters): Level 1's own tools. Never empty, one or two good finds.
    "tool_cage": (None, (2, 3), [
        (B("wire_spool"), 10, 1, 3), (B("work_gloves"), 8, 1, 1), (B("multimeter"), 6, 1, 1), (B("work_light"), 6, 1, 1),
        (B("jumper_cables"), 4, 1, 1), (B("road_flare"), 6, 1, 2), (B("duct_tape"), 5, 1, 2),
        (B("battery"), 3, 1, 2), (B("crowbar"), 2, 1, 1), (B("master_fuse"), 1, 1, 1)]),
    # The Machine hall's: parts and power.
    "tool_cage_machine": (None, (2, 4), [
        (B("wire_spool"), 10, 1, 3), (B("multimeter"), 7, 1, 1), (B("jumper_cables"), 6, 1, 1),
        (B("work_gloves"), 6, 1, 1), (B("work_light"), 5, 1, 1), (B("battery"), 3, 1, 2), (B("master_fuse"), 2, 1, 1)]),
    # Extinguisher cabinets: safety kit.
    "safety": (None, (1, 2), [
        (B("road_flare"), 10, 1, 3), (B("work_gloves"), 6, 1, 1), (B("bandage"), 5, 1, 2), (B("glowstick"), 4, 1, 2),
        (B("duct_tape"), 3, 1, 1), ("empty", 3)]),
    # First-aid stations.
    "first_aid": (None, (2, 4), [
        (B("bandage"), 12, 1, 3), (B("antiseptic"), 6, 1, 2), (B("painkillers"), 6, 1, 2), (B("splint"), 5, 1, 1),
        (B("tourniquet"), 4, 1, 1), (B("suture_kit"), 2, 1, 1), (B("first_aid_kit"), 1, 1, 1), (B("tweezers"), 2, 1, 1)]),
    # The filing cabinet in a site trailer: paperwork, a few useful things in the drawers.
    "office": (None, (1, 3), [
        (M("paper"), 10, 1, 4), (B("note"), 6, 1, 1), (B("battery"), 3, 1, 1), (B("multimeter"), 2, 1, 1),
        (B("energy_bar"), 4, 1, 1), (B("road_flare"), 3, 1, 1), (B("painkillers"), 2, 1, 1), ("empty", 5)]),
    # Region versions of the pallet stores (Level1Loot.themed).
    "stores_cold": (None, (1, 4), [
        (B("canned_food"), 14, 1, 3), (B("energy_bar"), 10, 1, 3), (B("thermos"), 2, 1, 1), (B("bottled_water"), 6, 1, 2),
        (B("cloth_scrap"), 6, 1, 3), (B("work_gloves"), 4, 1, 1), (B("almond_water"), 3, 1, 1), ("empty", 6)]),
    "stores_drainage": (None, (1, 3), [
        (B("dirty_water"), 10, 1, 2), (B("pipe_patch"), 6, 1, 2), (B("rope"), 6, 1, 2), (B("duct_tape"), 5, 1, 2),
        (B("bottled_water"), 5, 1, 2), (B("road_flare"), 3, 1, 1), (B("canned_food"), 4, 1, 1), ("empty", 8)]),
    "stores_parking": (None, (1, 4), [
        (B("road_flare"), 10, 1, 3), (B("battery"), 4, 1, 2), (B("jumper_cables"), 2, 1, 1), (B("work_gloves"), 4, 1, 1),
        (B("bottled_water"), 8, 1, 2), (B("energy_drink"), 5, 1, 2), (B("scrap_metal"), 5, 1, 3), (B("bolt_cutters"), 1, 1, 1),
        ("empty", 6)]),
    "stores_offices": (None, (1, 3), [
        (M("paper"), 10, 1, 4), (B("note"), 5, 1, 1), (B("bottled_water"), 8, 1, 2), (B("energy_bar"), 6, 1, 2),
        (B("bandage"), 6, 1, 2), (B("painkillers"), 4, 1, 1), (B("multimeter"), 2, 1, 1), (B("battery"), 2, 1, 1),
        ("empty", 6)]),
    "parts_machine": (None, (2, 4), [
        (B("wire_spool"), 10, 1, 3), (B("battery"), 4, 1, 2), (B("scrap_metal"), 8, 1, 3),
        (B("fluorescent_tube"), 4, 1, 2), (B("duct_tape"), 5, 1, 2), (B("jumper_cables"), 1, 1, 1), (B("multimeter"), 1, 1, 1),
        ("empty", 4)]),
}


# Tables that come with a "_fuse" copy (one fuse more). The odds of the copy are Level1Loot.Table's, by distance.
FUSE = {"stores", "stores_cold", "stores_drainage", "stores_parking", "stores_offices", "camp_supplies",
        "cage", "parts", "tool_cage", "office", "parts_machine", "tool_cage_machine"}


def entry(e):
    if e[0] == "empty":
        return {"type": "minecraft:empty", "weight": e[1]}
    name, weight, lo, hi = e
    out = {"type": "minecraft:item", "name": name, "weight": weight}
    if hi > 1:
        out["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}
    return out


os.makedirs(OUT, exist_ok=True)
written = 0
for name, (fixed, (lo, hi), entries) in TABLES.items():
    pools = []
    for e in fixed or []:
        pools.append({"rolls": 1, "entries": [entry(e)]})
    pools.append({"rolls": {"type": "minecraft:uniform", "min": lo, "max": hi}, "entries": [entry(e) for e in entries]})
    for out, extra in [(name, [])] + ([(name + "_fuse", [{"rolls": 1, "entries": [entry((B("fuse"), 1, 1, 1))]}])] if name in FUSE else []):
        table = {"type": "minecraft:chest", "random_sequence": f"backrooms:chests/level_1/{out}", "pools": pools + extra}
        with open(os.path.join(OUT, out + ".json"), "w") as f:
            json.dump(table, f, indent=2)
            f.write("\n")
        written += 1
print("wrote", written, "tables to", os.path.normpath(OUT))
