#!/usr/bin/env python3
"""chain_link_fence: galvanised diamond mesh panels between pipe posts, with a top rail.

Blockstate properties (code: ChainLinkFenceBlock): north/east/south/west (connections, iron-bars rules), post (ends,
turns, crossings and every 4th block of a straight run), top (no chain-link fence above: draw the top rail and caps),
waterlogged.
"""
import numpy as np

from common import *

# galvanised steel ramp, dark -> light (vanilla iron_bars structure: 5 greys, a touch cooler)
G = [(78, 83, 86), (101, 107, 110), (127, 133, 135), (152, 158, 159), (178, 183, 183), (204, 208, 206)]
P = 8      # diamond period (px): two diamonds across a block
TEX = 'backrooms:block/chain_link_mesh'
PIPE = 'backrooms:block/chain_link_pipe'


def mesh():
    """Diamond mesh made of vertical zigzag wires that hook into each other at the bends."""
    t = blank()
    r = rng(7)
    for y in range(N):
        for x in range(N):
            a = (x - y) % P == 0      # wire running down-right
            b = (x + y) % P == 0      # wire running down-left
            if not (a or b):
                continue
            if a and b:
                c = G[5] if y % P == 0 else G[2]   # knuckle: bright hook on top, shadowed bend at the side
            elif a:
                c = G[4]
            else:
                c = G[3]
            t[y, x] = rgba(c)
    # a few strands catch more light / are dulled, in short runs (not per pixel)
    for _ in range(5):
        x, y = r.integers(0, N, 2)
        for k in range(2):
            xx, yy = (x + k) % N, (y + k) % N
            if t[yy, xx, 3]:
                t[yy, xx, :3] = G[4] if r.random() < 0.5 else G[1]
    return t


def pipe():
    """Sheet for posts and rails: 2 px pipes, lit column then shaded column; caps on the right."""
    t = np.zeros((N, N, 3), dtype=np.uint8)
    # pipe body: columns repeat [light, mid] every 2 px so any 2-wide region reads as a round pipe
    for x in range(N):
        t[:, x] = G[4] if x % 2 == 0 else G[2]
    # region 8..16 x 0..4: cap top (dome) — bright centre, mid rim
    t[0:4, 8:12] = G[3]
    t[1:3, 9:11] = G[5]
    t[0, 8] = t[0, 11] = t[3, 8] = t[3, 11] = G[2]
    # region 8..16 x 4..8: cap sides — a 1 px darker band at the bottom (the cap's lip)
    t[4:8, 8:16] = G[3]
    t[4, 8:16] = G[4]
    t[7, 8:16] = G[1]
    return t


def models():
    # mesh arm toward north, a zero-thickness double-sided plane like vanilla iron bars
    model('chain_link_fence_side', {
        'textures': {'particle': PIPE, 'mesh': TEX},
        'elements': [box([8, 0, 0], [8, 16, 8], {
            'west': face([16, 0, 8, 16], '#mesh'),
            'east': face([8, 0, 16, 16], '#mesh')})]})
    # top rail toward north, a 2x2 pipe under the top edge
    model('chain_link_fence_rail', {
        'textures': {'particle': PIPE, 'pipe': PIPE},
        'elements': [box([7, 14, 0], [9, 16, 8], {
            'up': face([0, 0, 2, 8], '#pipe', rot=0),
            'down': face([2, 0, 4, 8], '#pipe'),
            'west': face([0, 0, 2, 8], '#pipe', rot=90),
            'east': face([0, 0, 2, 8], '#pipe', rot=90)})]})
    # post: a 2x2 pipe through the whole block
    model('chain_link_fence_post', {
        'textures': {'particle': PIPE, 'pipe': PIPE},
        'elements': [box([7, 0, 7], [9, 16, 9], {
            d: face([0 + 4 * i, 0, 2 + 4 * i, 16], '#pipe') for i, d in enumerate(['north', 'east', 'south', 'west'])})]})
    # cap on a post's top end: a dome a size up
    model('chain_link_fence_cap', {
        'textures': {'particle': PIPE, 'pipe': PIPE},
        'elements': [box([6, 14, 6], [10, 17, 10], {
            'up': face([8, 0, 12, 4], '#pipe'),
            'down': face([8, 0, 12, 4], '#pipe'),
            'north': face([8, 4, 12, 7], '#pipe'), 'south': face([12, 4, 16, 7], '#pipe'),
            'east': face([8, 4, 12, 7], '#pipe'), 'west': face([12, 4, 16, 7], '#pipe')})]})


def states():
    parts = [
        {'when': {'post': 'true'}, 'apply': {'model': 'backrooms:block/chain_link_fence_post'}},
        {'when': {'post': 'true', 'top': 'true'}, 'apply': {'model': 'backrooms:block/chain_link_fence_cap'}},
    ]
    for d, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        a = {'model': 'backrooms:block/chain_link_fence_side'}
        b = {'model': 'backrooms:block/chain_link_fence_rail'}
        if y:
            a['y'] = y
            b['y'] = y
        parts.append({'when': {d: 'true'}, 'apply': a})
        parts.append({'when': {d: 'true', 'top': 'true'}, 'apply': b})
    blockstate('chain_link_fence', {'multipart': parts})


def item_sprite():
    """Inventory sprite: a panel of mesh between a post on the left, top rail across."""
    t = mesh()
    t[0:2] = 0
    s = t.copy()
    s[:, 0:3] = 0
    # post at x 1..2 with a cap, rail at y 1..2
    for y in range(N):
        s[y, 1] = rgba(G[4])
        s[y, 2] = rgba(G[2])
    s[1, 3:16] = rgba(G[4])
    s[2, 3:16] = rgba(G[2])
    s[0, 0:4] = rgba(G[3])
    s[0, 1:3] = rgba(G[5])
    s[1, 0] = s[1, 3] = rgba(G[1])
    s[15, 1:3] = rgba(G[1])
    # outline the rail end and post foot a shade darker (item style)
    s[1:3, 15] = rgba(G[1])
    save_tex('chain_link_fence', s, 'item')
    flat_item_model('chain_link_fence', 'backrooms:item/chain_link_fence')
    item('chain_link_fence', 'backrooms:item/chain_link_fence')


def main():
    save_tex('chain_link_mesh', mesh())
    save_tex('chain_link_pipe', pipe())
    models()
    states()
    item_sprite()
    loot_self('chain_link_fence')


if __name__ == '__main__':
    main()
