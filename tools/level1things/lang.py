#!/usr/bin/env python3
"""Level 1 things' names, Codex lines, subtitles and sound events: merged into en_us.json and sounds.json after an
anchor key, so other lanes' lines stay where they are. python3 tools/level1things/lang.py (idempotent)."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'backrooms')

LANG = {
    'item.backrooms.wire_spool': 'Wire Spool',
    'item.backrooms.wire_spool.desc': 'Copper wire on a reel. Cables, alarms, repairs.',
    'item.backrooms.work_gloves': 'Work Gloves',
    'item.backrooms.work_gloves.desc': 'Held in the other hand, a sparking breaker can\'t bite you.',
    'item.backrooms.road_flare': 'Road Flare',
    'item.backrooms.road_flare.desc': 'Strike it for a minute of hard red light. Use it again to throw it.',
    'block.backrooms.work_light': 'Work Light',
    'block.backrooms.work_light.desc': 'Set it down and switch it on. A battery fills it.',
    'item.backrooms.multimeter': 'Multimeter',
    'item.backrooms.multimeter.desc': 'Read a breaker before you touch it: a beep for each fuse it needs.',
    'item.backrooms.multimeter.reading': '%s / %s  %s %s',
    'item.backrooms.multimeter.live': 'live',
    'item.backrooms.multimeter.dead': 'dead',
    'item.backrooms.multimeter.faulty': 'faulty',
    'item.backrooms.jumper_cables': 'Jumper Cables',
    'item.backrooms.jumper_cables.desc': 'Clip onto a dark breaker next to a lit district to borrow its power.',
    'item.backrooms.bolt_cutters': 'Bolt Cutters',
    'item.backrooms.bolt_cutters.desc': 'Cuts padlocks and chain-link.',
    'item.backrooms.master_fuse': 'Master Fuse',
    'item.backrooms.master_fuse.desc': 'Fills any breaker on its own.',
    'block.backrooms.tool_cage': 'Tool Cage',
    'block.backrooms.tool_cage.desc': 'Padlocked. Bolt cutters open it.',
    'block.backrooms.extinguisher_cabinet': 'Extinguisher Cabinet',
    'block.backrooms.first_aid_station': 'First-Aid Station',
    'block.backrooms.vending_machine': 'Vending Machine',
    'block.backrooms.vending_machine.desc': 'Works when its district has power.',
    'block.backrooms.conveyor': 'Conveyor',
    'block.backrooms.conveyor.desc': 'Runs when its district has power.',
    'block.backrooms.portable_generator': 'Portable Generator',
    'block.backrooms.portable_generator.desc': 'Powers its district while the fuel lasts.',
    'block.backrooms.forklift': 'Forklift',
    'block.backrooms.scissor_lift': 'Scissor Lift',
    'block.backrooms.pallet_jack': 'Pallet Jack',
    'block.backrooms.cardboard_heap': 'Cardboard Heap',
    'block.backrooms.oil_stain': 'Oil Stain',
    'block.backrooms.floor_drain': 'Floor Drain',
    'block.backrooms.trailer_siding': 'Trailer Siding',
    'block.backrooms.trailer_window': 'Trailer Window',
    'block.backrooms.trailer_roof': 'Trailer Roof',
    'block.backrooms.trailer_door': 'Trailer Door',
    'codex.backrooms.items.wire_spool': 'Copper wire, wound tight. Strip a little and it makes cables, alarms, even a fuse that holds.',
    'codex.backrooms.items.work_gloves': 'Thick leather. Some breakers here spit sparks; with these in your other hand you can work them anyway.',
    'codex.backrooms.items.road_flare': 'A minute of red light, brighter than anything else you can carry. Thrown, it keeps burning where it lands, and what lives in the dark keeps away from it.',
    'codex.backrooms.items.work_light': 'A battery lamp on a tripod. A small lit circle for four minutes, wherever you set it down.',
    'codex.backrooms.items.multimeter': 'Touch the leads to a breaker: a beep for every fuse it still needs, one long one if it has them all, a buzz if it\'s faulty.',
    'codex.backrooms.items.jumper_cables': 'Clip them on a dark breaker beside a lit district and the dark one comes on, as long as its neighbour stays lit.',
    'codex.backrooms.items.bolt_cutters': 'For the padlocked tool cages, and for chain-link.',
    'codex.backrooms.items.master_fuse': 'One of these does the work of a whole row of fuses.',
    'subtitles.backrooms.item.road_flare.strike': 'Flare strikes',
    'subtitles.backrooms.item.road_flare.hiss': 'Flare hisses',
    'subtitles.backrooms.item.road_flare.throw': 'Flare thrown',
    'subtitles.backrooms.item.multimeter.beep': 'Multimeter beeps',
    'subtitles.backrooms.item.multimeter.buzz': 'Multimeter buzzes',
    'subtitles.backrooms.item.bolt_cutters.snap': 'Bolt cutters snap',
    'subtitles.backrooms.block.breaker_box.clamp': 'Cables clamp on',
    'subtitles.backrooms.block.breaker_box.shock': 'Breaker shocks',
    'death.attack.backrooms.shock': '%1$s touched a live breaker',
    'backrooms.you.death.attack.backrooms.shock': 'The breaker was live',
    'subtitles.backrooms.block.breaker_box.crackle': 'Breaker crackles',
    'subtitles.backrooms.block.tool_cage.rattle': 'Padlock rattles',
    'subtitles.backrooms.block.vending_machine.dispense': 'Can drops',
    'subtitles.backrooms.block.vending_machine.thump': 'Vending machine thumps',
    'subtitles.backrooms.block.vending_machine.empty': 'Vending machine whirs',
    'subtitles.backrooms.block.vending_machine.hum': 'Vending machine hums',
    'subtitles.backrooms.block.conveyor.run': 'Conveyor rattles',
    'subtitles.backrooms.block.portable_generator.pull': 'Pull cord',
    'subtitles.backrooms.block.portable_generator.start': 'Generator starts',
    'subtitles.backrooms.block.portable_generator.run': 'Generator chugs',
    'subtitles.backrooms.block.portable_generator.stop': 'Generator stops',
    'subtitles.backrooms.block.forklift.horn': 'Forklift horn',
    'subtitles.backrooms.block.floor_drain.drip': 'Drain drips',
}

# event -> (file under sounds/, volume, variants)
SOUNDS = {
    'item.road_flare.strike': ('item/road_flare/strike', 0.9, 1), 'item.road_flare.hiss': ('item/road_flare/hiss', 0.6, 2),
    'item.road_flare.throw': ('item/road_flare/throw', 0.7, 1), 'item.multimeter.beep': ('item/multimeter/beep', 0.6, 1),
    'item.multimeter.buzz': ('item/multimeter/buzz', 0.6, 1), 'item.bolt_cutters.snap': ('item/bolt_cutters/snap', 0.9, 1),
    'block.breaker_box.clamp': ('block/breaker_box/clamp', 0.8, 1), 'block.breaker_box.shock': ('block/breaker_box/shock', 1.0, 1),
    'block.breaker_box.crackle': ('block/breaker_box/crackle', 0.5, 3), 'block.tool_cage.rattle': ('block/tool_cage/rattle', 0.8, 1),
    'block.vending_machine.dispense': ('block/vending_machine/dispense', 0.9, 1),
    'block.vending_machine.thump': ('block/vending_machine/thump', 0.8, 1), 'block.vending_machine.empty': ('block/vending_machine/empty', 0.7, 1),
    'block.vending_machine.hum': ('block/vending_machine/hum', 0.5, 1), 'block.conveyor.run': ('block/conveyor/run', 0.4, 2),
    'block.portable_generator.pull': ('block/portable_generator/pull', 0.9, 2),
    'block.portable_generator.start': ('block/portable_generator/start', 1.0, 1),
    'block.portable_generator.run': ('block/portable_generator/run', 0.8, 2),
    'block.portable_generator.stop': ('block/portable_generator/stop', 0.9, 1), 'block.forklift.horn': ('block/forklift/horn', 1.0, 1),
    'block.floor_drain.drip': ('block/floor_drain/drip', 0.4, 3),
}


def merge(path, new, anchor):
    with open(path) as f:
        d = json.load(f)
    out = {}
    for k, v in d.items():
        if k in new:
            continue
        out[k] = v
        if k == anchor:
            out.update(new)
    if anchor not in d:
        out.update(new)
    with open(path, 'w') as f:
        json.dump(out, f, indent=2, ensure_ascii=False)
        f.write('\n')


merge(os.path.join(ROOT, 'lang', 'en_us.json'), LANG, 'item.backrooms.fuse.desc')
ev = {}
for k, (f, vol, n) in SOUNDS.items():
    names = [f'backrooms:{f}' if n == 1 else f'backrooms:{f}_{i + 1}' for i in range(n)]
    ev[k] = {'sounds': [{'name': nm, 'volume': vol} for nm in names], 'subtitle': 'subtitles.backrooms.' + k}
merge(os.path.join(ROOT, 'sounds.json'), ev, 'block.breaker_box.fuse_in')
print('lang and sounds merged')
