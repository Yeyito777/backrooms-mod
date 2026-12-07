"""Container screens (crates, cabinets) in the approved paper-doll inventory style. Regular-light palette."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pdoll
from pdoll import *

DIR_C = f'{OUT}/containers'
# crate contents: slot -> (texture, count, rarity tier index into LADDER or -1 for common)
CRATE = {1: ('candle', 3, -1), 2: ('paper', 11, 0), 5: ('potion', 2, 1), 9: ('bread', 4, -1), 14: ('string', 6, -1),
         17: ('bone', 2, -1), 20: ('glass_bottle', 3, -1), 24: ('trial_key', 1, 2), 28: ('rotten_flesh', 5, -1),
         33: ('iron_nugget', 7, -1), 36: ('map', 1, -1)}
CABINET = dict(CRATE); CABINET.update({41: ('book', 2, -1), 45: ('writable_book', 1, -1), 52: ('paper', 23, 0),
                                       60: ('name_tag', 1, -1), 66: ('compass_16', 1, 3), 71: ('copper_ingot', 2, -1)})
HOVER_SLOT = 5   # almond water

def cgrid(cv, x, y, cols, rows, items, hover=None):
    for i in range(cols * rows):
        sx, sy = x + (i % cols) * 18, y + (i // cols) * 18
        pslot(cv, sx, sy)
        it = items.get(i)
        if it:
            tex, n, tr = it; k = inv_tier(tr)
            RA.slot(cv, sx, sy, k, 0, 0)
            if i == hover: paste(cv, HL_BACK, sx - 4, sy - 4)
            paste(cv, item(tex), sx, sy); count(cv, sx, sy, n)
            if i == hover: paste(cv, HL_FRONT, sx - 4, sy - 4)
def save_c(sc, title, sub, out):
    os.makedirs(DIR_C, exist_ok=True)
    sc.compose(title, sub, '__tmp')
    os.replace(f'{OUT}/inventory/inv-__tmp.png', f'{DIR_C}/{out}.png')

GX = PX + (PW - 234) // 2; GY = PY + PH - 12 - 76      # where the inventory grid sits in the Inventory tab

def k1():
    """The crate takes the Inventory tab's free space, right above your own grid. Doll and tabs unchanged."""
    sc, cv = doll_screen('inventory')
    cy = GY - 74
    dashed(cv, IX, IY, IX + IW, cy - 8, (0x4A, 0x40, 0x2C, 140))
    cgrid(cv, GX, cy, 13, 3, CRATE, hover=HOVER_SLOT)
    divider(cv, IX + 10, IX + IW - 10, GY - 11)
    grid13(cv, GX, GY)
    tooltip_at(sc.top, GX + (HOVER_SLOT % 13) * 18 + 16, cy + (HOVER_SLOT // 13) * 18 - 12, 1)
    save_c(sc, 'Containers K1  In the free space', 'crate fills the Inventory tab above your grid; doll and tabs stay', 'K1-free-space')
def k2():
    """Stash beside you: the doll steps aside for a second panel holding the container (Diablo stash + bag)."""
    sc, cv = doll_screen('inventory')
    sc.models.clear(); sc.post = [p for p in sc.post if p is not pdoll.injured_doll]
    # cover the gear slots drawn around the doll: rebuild the fg without them
    sc.fg = Image.new('RGBA', sc.fg.size); cv = sc.fg
    for i, (icon, name) in enumerate(TABS):
        tx = PX + 6 + i * 28; sel = name == 'inventory'; ty = PY - 22
        rect(cv, tx, ty, tx + 26, PY + (2 if sel else 0), PANEL_BG[:3] + (250,) if sel else TAB_BG)
        ring(cv, tx, ty, 26, 23 + (2 if sel else 0), (GOLD_D if sel else EDGE) + (255,))
        im = item(icon); g = im.copy()
        if not sel: g.putalpha(im.getchannel('A').point(lambda v: v * 120 // 255))
        paste(cv, g, tx + 5, ty + 4)
    frame(cv, PX, PY, PW, PH); rect(cv, PX + 7, PY, PX + 31, PY + 3, PANEL_BG[:3] + (255,))
    dashed(cv, IX, IY, IX + IW, GY - 8, (0x4A, 0x40, 0x2C, 140))
    grid13(cv, GX, GY)
    lx = PX - PW - 8; rows = 6
    frame(cv, lx, PY, PW, rows * 18 + 22)
    cgrid(cv, lx + (PW - 234) // 2, PY + 12, 13, rows, CABINET, hover=HOVER_SLOT)
    tooltip_at(sc.top, lx + (PW - 234) // 2 + (HOVER_SLOT % 13) * 18 + 16, PY + 12 - 12, 1)
    save_c(sc, 'Containers K2  Beside you', 'the doll steps aside; the container gets its own panel on the left (cabinet, 13 x 6)', 'K2-beside')
def k3():
    """Quick loot: one centred panel, container over your inventory, nothing else (closest to vanilla)."""
    sc = Screen(blur=2.6, dark=0.42); cv = sc.fg
    h = 12 + 54 + 14 + 54 + 4 + 18 + 12
    x, y = 320 - PW // 2, 180 - h // 2
    frame(cv, x, y, PW, h)
    gx = x + (PW - 234) // 2
    cgrid(cv, gx, y + 12, 13, 3, CRATE, hover=HOVER_SLOT)
    divider(cv, x + 22, x + PW - 22, y + 12 + 54 + 6)
    grid13(cv, gx, y + 12 + 54 + 14)
    tooltip_at(sc.top, gx + (HOVER_SLOT % 13) * 18 + 16, y + 12 - 12, 1)
    save_c(sc, 'Containers K3  Quick loot', 'one centred panel: crate over your inventory, no doll, no tabs', 'K3-quick-loot')

if __name__ == '__main__':
    set_light('regular'); k1(); k2(); k3(); print('ok')
