"""Crafting mockups. The inventory has no crafting grid, so crafting lives somewhere else. All in the approved
paper-doll inventory screen (regular light)."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import pdoll
from pdoll import *
from containers import cgrid, GX, GY

DIR_K = f'{OUT}/crafting'
def save_k(sc, title, sub, out):
    os.makedirs(DIR_K, exist_ok=True)
    sc.compose(title, sub, '__tmp')
    os.replace(f'{OUT}/inventory/inv-__tmp.png', f'{DIR_K}/{out}.png')
def big_slot(cv, x, y, tex=None):
    rect(cv, x - 5, y - 5, x + 21, y + 21, (2, 2, 2, 245)); ring(cv, x - 5, y - 5, 26, 26, GOLD_D + (255,))
    if tex: paste(cv, item(tex), x, y)
def arrow(cv, x, y, col_):
    rect(cv, x, y + 5, x + 14, y + 8, col_ + (255,))
    for i in range(7): rect(cv, x + 14 + i, y + i - 0, x + 15 + i, y + 13 - i, col_ + (255,))
def free_top(): return IY, GY - 8          # free-space band of the Inventory tab

def c1():
    """Workbench: crafting needs a table in the world. Using one fills the free space with a 3x3 grid and a result,
    exactly the way a crate fills it (approved containers K1)."""
    sc, cv = doll_screen('inventory')
    y0, y1 = free_top()
    gx = IX + IW // 2 - 62; gy = (y0 + y1) // 2 - 27
    recipe = {1: ('iron_nugget', 1, -1), 3: ('iron_nugget', 1, -1), 4: ('candle', 1, -1), 5: ('iron_nugget', 1, -1), 7: ('glass_bottle', 1, -1)}
    cgrid(cv, gx, gy, 3, 3, recipe)
    arrow(cv, gx + 54 + 10, gy + 20, TAN)
    big_slot(cv, gx + 54 + 44, gy + 19, 'lantern')
    divider(cv, IX + 10, IX + IW - 10, GY - 11)
    grid13(cv, GX, GY)
    save_k(sc, 'Crafting C1  Workbench', 'use a table in the world; its 3 x 3 grid and result fill the free space, like a crate', 'C1-workbench')

RECIPES = [('Bandage', True), ('Splint', True), ('Lantern', True), ('Almond Water', True), (None, False), (None, False)]
def c2():
    """Known recipes: no grid at all. Recipes you have learned are a text list in the free space; pick one, see what
    it takes against what you carry, Craft. Unlearned ones are ? ? ?. Works anywhere."""
    sc, cv = doll_screen('inventory')
    y0, y1 = free_top()
    x = IX + 8; y = y0 + 8; sel = 2
    for i, (name, known) in enumerate(RECIPES):
        if not known: text(cv, x, y, '? ? ?', TAN_D); y += 13; continue
        if i == sel:
            rect(cv, x, y + 3, x + 4, y + 5, VAL + (255,)); text(cv, x + 8, y, name, VAL)
        else: text(cv, x, y, name, TAN)
        y += 13
    # selected recipe: result, then each ingredient as have / need
    rx = IX + 120
    big_slot(cv, rx + 5, y0 + 13, 'lantern')
    ings = [('candle', 1, 0), ('iron_nugget', 4, 7), ('glass_bottle', 1, 9)]
    iy = y0 + 46
    for j, (tex, need, have) in enumerate(ings):
        sx = rx + j * 40
        pslot(cv, sx, iy); paste(cv, item(tex), sx, iy)
        s = f'{have}/{need}'; text(cv, sx + 8 - tw(s) // 2, iy + 21, s, GOOD if have >= need else BAD)
    ok = all(h >= n for _, n, h in ings)
    text(cv, rx, iy + 42, 'Craft', VAL if ok else TAN_D)
    divider(cv, IX + 10, IX + IW - 10, GY - 11)
    grid13(cv, GX, GY)
    save_k(sc, 'Crafting C2  Known recipes', 'learned recipes in the free space; have / need per ingredient, then Craft', 'C2-known-recipes')

def c3():
    """Combine: no crafting screen. Drop one item onto another in your inventory; if they make something, the target
    slot lights and a tooltip names the result (Resident Evil / Casualties: Unknown). The free space stays free."""
    sc, cv = doll_screen('inventory')
    y0, y1 = free_top()
    dashed(cv, IX, IY, IX + IW, y1, (0x4A, 0x40, 0x2C, 140))
    inv = dict(INV13); inv[1] = ('stick', 7, -1)
    saved = dict(pdoll.INV13); pdoll.INV13.clear(); pdoll.INV13.update(inv)
    grid13(cv, GX, GY)
    pdoll.INV13.clear(); pdoll.INV13.update(saved)
    tx, ty = GX + 3 * 18, GY                    # target: the leather
    ring(cv, tx - 2, ty - 2, 20, 20, GOLD + (255,)); ring(cv, tx - 3, ty - 3, 22, 22, GOLD_D + (255,))
    paste(sc.top, item('stick'), tx + 9, ty + 8)  # the held stick, on the cursor over the leather
    RA.tooltip(sc.top, tx + 26, ty - 22, 0, 'Splint', ['Stick + Leather'], 0)
    save_k(sc, 'Crafting C3  Combine', 'no crafting screen: drop an item on another; the slot lights and names the result', 'C3-combine')

# ---------- C1 v2: workbench with recipe book (owner brief, Dec 7) ----------
LANTERN = {1: 'iron_nugget', 3: 'iron_nugget', 4: 'candle', 5: 'iron_nugget', 7: 'glass_bottle'}
GENERAL = ['Bandage', 'Splint', 'Lantern', 'Almond Water']
LEVEL = ['Valve Key', 'Pipe Patch']
def ghost_item(cv, tex, x, y, a=80):
    g = item(tex).copy(); g.putalpha(g.getchannel('A').point(lambda v: v * a // 255)); paste(cv, g, x, y)
def search_bar(cv, x, y, w, typed=None):
    rect(cv, x, y, x + w, y + 12, (1, 1, 1, 255)); ring(cv, x, y, w, 12, EDGE + (255,))
    if typed is None: text(cv, x + 3, y + 2, 'Search', TAN_D)
    else:
        text(cv, x + 3, y + 2, typed, VAL); rect(cv, x + 4 + tw(typed), y + 2, x + 5 + tw(typed), y + 10, VAL + (255,))
def recipe_rows(cv, x, y, names, hover=None, gap=11):
    for n in names:
        if n == hover: rect(cv, x, y + 3, x + 4, y + 5, VAL + (255,)); text(cv, x + 8, y, n, VAL)
        else: text(cv, x, y, n, TAN)
        y += gap
    return y
def craft_button(cv, cx, y, ready):
    w = 54; x = cx - w // 2
    rect(cv, x, y, x + w, y + 14, (3, 3, 3, 255)); ring(cv, x, y, w, 14, (GOLD if ready else EDGE) + (255,))
    text(cv, cx - tw('Craft') // 2, y + 3, 'Craft', VAL if ready else TAN_D)
def workbench(state):
    sc, cv = doll_screen('inventory')
    y0, y1 = free_top()
    lx = IX + 6; ly = y0 + 6; lw = 112
    gx = IX + IW - 54 - 26; gy = y0 + (y1 - y0 - 76) // 2
    if state == 'hover':
        search_bar(cv, lx, ly, lw)
        y = ly + 18
        text(cv, lx, y, 'General', TAN_D); rect(cv, lx + tw('General') + 4, y + 4, lx + lw, y + 5, EDGE + (255,)); y += 12
        y = recipe_rows(cv, lx, y, GENERAL, hover='Lantern') + 4
        text(cv, lx, y, 'Level 2', TAN_D); rect(cv, lx + tw('Level 2') + 4, y + 4, lx + lw, y + 5, EDGE + (255,)); y += 12
        recipe_rows(cv, lx, y, LEVEL)
        placed = {4: 'candle'}                       # the player has put the candle in; the rest is a ghost of the recipe
        cgrid(cv, gx, gy, 3, 3, {})
        for i, tex in LANTERN.items():
            x, yy = gx + (i % 3) * 18, gy + (i // 3) * 18
            if i in placed: paste(cv, item(tex), x, yy)
            else: ghost_item(cv, tex, x, yy)
        craft_button(cv, gx + 27, gy + 62, False)
        sub = 'hover a recipe: it ghosts into the grid; you place the items, then Craft'
    else:
        search_bar(cv, lx, ly, lw, typed='lan')
        recipe_rows(cv, lx, ly + 18, ['Lantern', 'Soul Lantern', 'Lantern Oil'], hover=None, gap=11)
        cgrid(cv, gx, gy, 3, 3, {i: (t, 1, -1) for i, t in LANTERN.items()})
        craft_button(cv, gx + 27, gy + 62, True)
        sub = 'search finds any recipe, vanilla or Backrooms; grid filled, Craft ready'
    rect(cv, IX + 124, y0 + 8, IX + 125, y1 - 8, EDGE + (255,))      # quiet split between book and bench
    divider(cv, IX + 10, IX + IW - 10, GY - 11)
    grid13(cv, GX, GY)
    save_k(sc, 'Crafting C1 v2  Workbench + recipes', sub, f'C1v2-{"a-hover" if state == "hover" else "b-search"}')

if __name__ == '__main__':
    set_light('regular')
    if 'alts' in sys.argv: c1(); c2(); c3()
    workbench('hover'); workbench('search'); print('ok')
