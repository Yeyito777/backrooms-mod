#!/usr/bin/env python3
"""Level 2 things' names, Codex lines, subtitles and sound events: merged into en_us.json and sounds.json after an
anchor key, so other lanes' lines stay where they are. python3 tools/level2things/lang.py (idempotent)."""
import json, os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'backrooms')

ITEMS = {
    'pipe_wrench': ('Pipe Wrench', 'Backs out bolts: floor hatches, tool cribs.',
                    'A heavy steel wrench with jaws that bite. The bolts down here were never meant to come out by hand.'),
    'rag': ('Rag', 'Soak it in water.', 'An oily scrap of cotton. Wet, it is the coolest thing in the tunnels.'),
    'wet_rag': ('Wet Rag', 'Wring it out round your neck to cool off.',
                'Cold water in cloth. Round your neck it keeps the heat off you for a few minutes; then it is just a rag again.'),
    'plumbers_tape': ("Plumber's Tape", 'Wraps a cracked joint shut for a few minutes.',
                      'Thin white tape for threads. Wound tight round a cracked joint it holds the steam in, until it gives with a pop.'),
    'pressure_gauge': ('Pressure Gauge', 'Clamp it on any pipe of a line to read it.',
                       'A dial on a short hose. Clamped onto a painted pipe it tells you whether that line is up, wherever you are on it.'),
    'heat_suit': ('Heat Suit', 'Steam barely touches the body inside. Hot to wear, and loud: you thirst faster and every step swishes.',
                  'An aluminised coat for firebox work. Jets roll off it; the sweat inside does not, and it swishes at every stride. Crouch and it keeps quiet.'),
    'steam_mask': ('Steam Mask', 'Steam can\'t reach your face. You only see through the lenses, and you hear yourself breathe.',
                   'A rubber hood with two glass lenses and a filter. In a curtain of steam you can still see and breathe; outside it, all you hear is your own breath.'),
    'portable_valve_handle': ('Portable Valve Handle', 'Fits the bare stems of gate valves on the lines.',
                              'A loose handwheel with a square socket. Every gate valve out on the lines lost its wheel; this fits them all.'),
    'master_valve_key': ('Master Valve Key', 'Cranks any pressure door open by hand for a minute.',
                         'A long brass key stamped with no line at all. It fits the crank behind every pressure door.'),
}
BLOCKS = {
    'gate_valve': ('Gate Valve', 'A bare stem in a line. A portable valve handle turns the line here.'),
    'relief_valve': ('Relief Valve', 'Pull it and its line blows down for a while.'),
    'sump_pump': ('Sump Pump', 'Pull the cord. It drains the water it can reach.'),
    'floor_hatch': ('Floor Hatch', 'Bolted down. A pipe wrench opens it.'),
    'tool_crib': ('Tool Crib', 'Bolted shut. A pipe wrench opens it.'),
    'shower': ('Shower', 'Cold water. Stand under it.'),
    'junction_box': ('Junction Box', None),
    'fallen_pipe': ('Fallen Pipe', None),
    'rag_pile': ('Rag Pile', None),
    'tunnel_puddle': ('Tunnel Puddle', None),
    'tunnel_soot': ('Sooty Floor', None),
    'drain_grate': ('Drain Grate', None),
}
LANG = {}
for k, (name, desc, codex) in ITEMS.items():
    LANG[f'item.backrooms.{k}'] = name
    LANG[f'item.backrooms.{k}.desc'] = desc
    LANG[f'codex.backrooms.items.{k}'] = codex
for k, (name, desc) in BLOCKS.items():
    LANG[f'block.backrooms.{k}'] = name
    if desc:
        LANG[f'block.backrooms.{k}.desc'] = desc
LANG.update({
})

# event: (file stem under sounds/, volume, takes, subtitle)
SOUNDS = {
    'item.pipe_wrench.turn': ('item/pipe_wrench/turn', 1.0, 2, 'Wrench ratchets'),
    'item.plumbers_tape.wrap': ('item/plumbers_tape/wrap', 0.8, 1, 'Tape wraps'),
    'item.plumbers_tape.pop': ('item/plumbers_tape/pop', 1.0, 1, 'Tape gives'),
    'item.pressure_gauge.tick': ('item/pressure_gauge/tick', 0.5, 1, 'Gauge ticks'),
    'item.rag.wring': ('item/rag/wring', 0.8, 1, 'Rag wrung out'),
    'item.rag.soak': ('item/rag/soak', 0.7, 1, 'Rag soaks'),
    'item.portable_valve_handle.fit': ('item/portable_valve_handle/fit', 0.9, 1, 'Handle clanks on'),
    'item.master_valve_key.crank': ('item/master_valve_key/crank', 1.0, 1, 'Door cranked'),
    'item.heat_suit.rustle': ('item/heat_suit/rustle', 0.6, 4, 'Heat suit rustles'),
    'item.steam_mask.breathe': ('item/steam_mask/breathe', 1.0, 3, 'Breathing through a mask'),
    'block.sump_pump.pull': ('block/sump_pump/pull', 1.0, 2, 'Pump cord pulled'),
    'block.sump_pump.start': ('block/sump_pump/start', 1.0, 1, 'Pump starts'),
    'block.sump_pump.run': ('block/sump_pump/run', 0.8, 2, 'Pump chugs'),
    'block.sump_pump.stop': ('block/sump_pump/stop', 0.9, 1, 'Pump stops'),
    'block.shower.chain': ('block/shower/chain', 0.8, 1, 'Shower chain pulled'),
    'block.shower.run': ('block/shower/run', 0.7, 2, 'Shower runs'),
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


for k, (_, _, _, sub) in SOUNDS.items():
    LANG['subtitles.backrooms.' + k] = sub
merge(os.path.join(ROOT, 'lang', 'en_us.json'), LANG, 'block.backrooms.valve_wheel.desc')
ev = {}
for k, (f, vol, n, _) in SOUNDS.items():
    names = [f'backrooms:{f}' if n == 1 else f'backrooms:{f}_{i + 1}' for i in range(n)]
    ev[k] = {'sounds': [{'name': nm, 'volume': vol} for nm in names], 'subtitle': 'subtitles.backrooms.' + k}
merge(os.path.join(ROOT, 'sounds.json'), ev, 'block.boiler.roar')
print('lang and sounds merged')
