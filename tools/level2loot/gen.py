#!/usr/bin/env python3
"""Level 2 container loot tables -> data/backrooms/loot_table/chests/level_2/. Regenerate: python3 gen.py

Which container gets which table is decided in world/Level2Layout.storage (landing crate, valve-room cabinet,
stash-room crates behind a pressure door, crates at dead ends), world/Level2Details (tool cribs, hatch cubbies, the
workbench nook's toolbox) and the places lane's landmarks (locker room lockers, the overseer's desk). Entries: (item, weight, min, max); "empty" entries
make the roll count uneven. A table may start with "always" entries (item, count): the landing crate always holds
a valve key, two pipe patches, water and a note, so the level's verb is in hand from the first minute.
Notes are plain backrooms:note; the Codex gives them Level 2's hint texts when first held here.
"""
import json, os

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../src/main/resources/data/backrooms/loot_table/chests/level_2")

B = lambda s: "backrooms:" + s
M = lambda s: "minecraft:" + s

TABLES = {
    # The crate at the lift landing: the tools for the level, guaranteed, and a little more.
    "landing": ([(B("valve_key"), 1), (B("pipe_patch"), 2), (B("bottled_water"), 1), (B("rag"), 1), (B("note"), 1)], (0, 2), [
        (B("bottled_water"), 6, 1, 1), (B("energy_bar"), 4, 1, 1), (B("bandage"), 4, 1, 2), (B("duct_tape"), 3, 1, 1),
        (B("scrap_metal"), 3, 1, 2), (B("plumbers_tape"), 3, 1, 1), ("empty", 6)]),
    # The cabinet in a valve room: maintenance odds and ends, burn care, water.
    "locker": ([], (2, 4), [
        (B("pipe_patch"), 8, 1, 2), (B("duct_tape"), 6, 1, 2), (B("scrap_metal"), 6, 1, 3), (B("bottled_water"), 7, 1, 2),
        (B("note"), 5, 1, 1), (B("bandage"), 5, 1, 2), (B("antiseptic"), 3, 1, 1), (B("painkillers"), 3, 1, 1),
        (B("battery"), 3, 1, 2), (B("flashlight"), 1, 1, 1), (B("valve_key"), 1, 1, 1), (B("thermos"), 1, 1, 1),
        (B("plumbers_tape"), 6, 1, 2), (B("rag"), 5, 1, 1), (B("pipe_wrench"), 2, 1, 1), (B("pressure_gauge"), 1, 1, 1),
        (B("heat_suit"), 1, 1, 1), ("empty", 5)]),
    # Behind a line's pressure door: what was worth locking up.
    "stash": ([], (3, 5), [
        (B("pipe_patch"), 10, 1, 3), (B("bottled_water"), 9, 1, 2), (B("almond_water"), 5, 1, 1), (B("canned_food"), 5, 1, 2),
        (B("first_aid_kit"), 2, 1, 1), (B("antiseptic"), 4, 1, 1), (B("bandage"), 6, 1, 3), (B("painkillers"), 4, 1, 2),
        (B("energy_drink"), 4, 1, 1), (B("thermos"), 2, 1, 1), (B("note"), 4, 1, 1), (B("flashlight"), 2, 1, 1),
        (B("battery"), 3, 1, 2), (B("plumbers_tape"), 5, 1, 2), (B("wet_rag"), 3, 1, 1), (B("pressure_gauge"), 2, 1, 1),
        (B("heat_suit"), 2, 1, 1), (B("steam_mask"), 1, 1, 1), (B("portable_valve_handle"), 1, 1, 1), ("empty", 3)]),
    # A crate left at the end of a tunnel: scrap, tape, the odd drink.
    "toolbox": ([], (1, 4), [
        (B("scrap_metal"), 10, 1, 3), (B("duct_tape"), 7, 1, 2), (B("pipe_patch"), 5, 1, 1), (B("empty_bottle"), 5, 1, 1),
        (B("dirty_water"), 4, 1, 1), (B("bottled_water"), 4, 1, 1), (B("empty_can"), 6, 1, 2), (B("note"), 4, 1, 1),
        (B("rope"), 3, 1, 2), (B("battery"), 3, 1, 1), (B("crowbar"), 1, 1, 1), (B("valve_key"), 1, 1, 1),
        (M("cobweb"), 3, 1, 1), (B("pipe_wrench"), 3, 1, 1), (B("plumbers_tape"), 5, 1, 1), (B("rag"), 4, 1, 2), ("empty", 7)]),
    # A tool crib (bolted; a pipe wrench opens it): the level's tools. The master valve key's one generated source
    # besides the overseer's desk: weight 1 of 54 a roll, 2-4 rolls, about one crib in nine.
    "tool_crib": ([], (2, 4), [
        (B("pipe_wrench"), 6, 1, 1), (B("plumbers_tape"), 8, 1, 3), (B("pressure_gauge"), 5, 1, 1), (B("portable_valve_handle"), 3, 1, 1),
        (B("pipe_patch"), 6, 1, 2), (B("duct_tape"), 4, 1, 2), (B("scrap_metal"), 5, 1, 3), (B("crowbar"), 2, 1, 1),
        (B("valve_key"), 2, 1, 1), (B("steam_mask"), 1, 1, 1), (B("heat_suit"), 2, 1, 1), (B("master_valve_key"), 1, 1, 1),
        (B("work_gloves"), 3, 1, 1), ("empty", 6)]),
    # The crate in a floor hatch's cubby, or a rest nook's: somebody's private stock.
    "cubby": ([], (1, 3), [
        (B("rag"), 5, 1, 2), (B("plumbers_tape"), 4, 1, 1), (B("bottled_water"), 7, 1, 2), (B("canned_food"), 4, 1, 1),
        (B("note"), 4, 1, 1), (B("battery"), 3, 1, 2), (B("pipe_patch"), 4, 1, 1), (B("energy_bar"), 4, 1, 1),
        (B("almond_water"), 1, 1, 1), (B("painkillers"), 2, 1, 1), (B("lighter"), 1, 1, 1), ("empty", 7)]),
    # A worker's locker (the places lane's locker room): a shift's kit, often cleared out.
    "lockers": ([], (1, 3), [
        (B("rag"), 6, 1, 2), (B("wet_rag"), 2, 1, 1), (B("plumbers_tape"), 5, 1, 2), (B("bottled_water"), 5, 1, 1),
        (B("bandage"), 4, 1, 2), (B("antiseptic"), 2, 1, 1), (B("painkillers"), 2, 1, 1), (B("heat_suit"), 2, 1, 1),
        (B("pressure_gauge"), 1, 1, 1), (B("pipe_wrench"), 2, 1, 1), (B("note"), 3, 1, 1), (B("energy_drink"), 2, 1, 1),
        ("empty", 12)]),
    # The overseer's desk (legendary place): a note, and the gang's best kit.
    "overseer": ([(B("note"), 1)], (3, 5), [
        (B("master_valve_key"), 4, 1, 1), (B("steam_mask"), 4, 1, 1), (B("pressure_gauge"), 3, 1, 1),
        (B("portable_valve_handle"), 3, 1, 1), (B("first_aid_kit"), 3, 1, 1), (B("almond_water"), 4, 1, 1), (B("thermos"), 2, 1, 1),
        (B("painkillers"), 3, 1, 2), (B("bottled_water"), 5, 1, 2), (B("heat_suit"), 2, 1, 1), ("empty", 2)]),
}

def entry(e):
    if e[0] == "empty":
        return {"type": "minecraft:empty", "weight": e[1]}
    name, weight, lo, hi = e
    out = {"type": "minecraft:item", "name": name, "weight": weight}
    if hi > 1:
        out["modifier"] = {"type": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}
    return out

def always(name, count):
    out = {"type": "minecraft:item", "name": name}
    if count > 1:
        out["modifier"] = {"type": "minecraft:set_count", "count": count}
    return {"rolls": 1, "entries": [out]}

os.makedirs(OUT, exist_ok=True)
for name, (fixed, (lo, hi), entries) in TABLES.items():
    pools = [always(n, c) for n, c in fixed]
    pools.append({"rolls": {"type": "minecraft:uniform", "min": lo, "max": hi}, "entries": [entry(e) for e in entries]})
    table = {"type": "minecraft:chest", "random_sequence": f"backrooms:chests/level_2/{name}", "pools": pools}
    with open(os.path.join(OUT, name + ".json"), "w") as f:
        json.dump(table, f, indent=2)
        f.write("\n")
print("wrote", len(TABLES), "tables to", os.path.normpath(OUT))
