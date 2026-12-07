"""note, wallpaper_scrap, cloth_scrap, backpack: hand-drawn maps."""
from PIL import Image
from common import render, save

def note():
    pal = {
        'W': ('#fcfcf2', 'paper'), 'w': ('#e9eaeb', 'paper'), 's': ('#d6d6d6', 'paper'), 'S': ('#c1c1c1', 'paper'),
        'p': ('#8f8f8f', 'paper'), 'q': ('#acacac', 'paper'),
    }
    mats = {'paper': ('#aeaeae', '#878787')}
    rows = [
        '................',
        '...WWWWWswww....',
        '..WWWWWWswwwS...',
        '..WqppWWswwSs...',
        '..WWWWWWswwwsw..',
        '..WppWppspqpww..',
        '...WWWWWswwwww..',
        '..WpppqpspwwS...',
        '..WWWWWWswwwww..',
        '..WqpWWpspppww..',
        '..WWWWWWswwwwS..',
        '..WppqWWsppwww..',
        '..WWWWWWswwwww..',
        '...WWWWWswwwS...',
        '...WWW.Wsww.....',
        '................',
    ]
    save('note', render(rows, pal, mats))

WALLPAPER = '/home/yeyito/Workspace/active-development/backrooms/design/research/agent-3/mod/src/main/resources/assets/backrooms/textures/block/wallpaper.png'

def wallpaper_scrap():
    """a strip torn off the wall: straight top, ragged torn sides showing the white paper core,
    one corner curled back."""
    wp = Image.open(WALLPAPER).convert('RGB')
    cols = {(0xb2, 0x9d, 0x5a): '0', (0xbf, 0xaa, 0x65): '1', (0xc9, 0xb5, 0x6e): '2', (0xd3, 0xc0, 0x7a): '3'}
    pal = {
        '0': ('#b29d5a', 'wall'), '1': ('#bfaa65', 'wall'), '2': ('#c9b56e', 'wall'), '3': ('#d3c07a', 'wall'),
        'f': ('#eee6c8', 'back'), 'b': ('#ddd3b0', 'back'), 'B': ('#c2b791', 'back'),
    }
    mats = {'wall': ('#857540', '#5c5030'), 'back': ('#8c8366', '#6a6248')}
    # f = torn edge (white paper core), b/B = the curled-back corner showing the paper's back
    mask = [
        '................',
        '................',
        '..#########f....',
        '..########fbb...',
        '..#######fbbbB..',
        '..########fbBB..',
        '..############..',
        '..###########f..',
        '..###########...',
        '..##########f...',
        '..###########f..',
        '..ff#########...',
        '....f###f###f...',
        '.....ff.f.ff....',
        '................',
        '................',
    ]
    rows = []
    for y, r in enumerate(mask):
        rows.append(''.join(cols[wp.getpixel((x + 2, y + 1))] if c == '#' else c for x, c in enumerate(r)))
    save('wallpaper_scrap', render(rows, pal, mats))

def cloth_scrap():
    """a rag: torn-off cloth with soft folds, a frayed bottom edge with loose threads."""
    pal = {
        'h': ('#e4e0d4', 'cloth'), 'l': ('#cfcabc', 'cloth'), 'm': ('#b9b4a6', 'cloth'), 'd': ('#a09a8c', 'cloth'),
        'D': ('#857f72', 'cloth'), 't': ('#7a7468', 'thread'),
    }
    mats = {'cloth': ('#7a7468', '#55514a'), 'thread': None}
    rows = [
        '................',
        '................',
        '..hhhhh.hhh.....',
        '..hlllllllll....',
        '..hllllllllhd...',
        '.hlllllllOllmd..',
        '..hllllldOlmmd..',
        '..hllllllOmmdd..',
        '...lllldlOmdd...',
        '..hlllllldOdd...',
        '..hmllllllldmm..',
        '..lmmllllllmmd..',
        '..mmm.mmd.mmdd..',
        '..t..t..t..t.t..',
        '..t.....t....t..',
        '................',
    ]
    pal['O'] = ('#6a655a', 'cloth')
    save('cloth_scrap', render(rows, pal, mats))

def backpack():
    pal = {
        'h': ('#9aa45c', 'canvas'), 'l': ('#808a46', 'canvas'), 'm': ('#68713a', 'canvas'), 'd': ('#525a2e', 'canvas'),
        'D': ('#3e4422', 'canvas'),
        'w': ('#5a4a2c', 'strap'), 'W': ('#76603a', 'strap'),
        'L': ('#d8d8d8', 'steel'), 'k': ('#828282', 'steel'),
    }
    mats = {'canvas': ('#30361a', '#20240f'), 'strap': ('#30361a', '#20240f'), 'steel': ('#30361a', '#20240f')}
    rows = [
        '................',
        '......WWww......',
        '......w..w......',
        '....hhWllwhh....',
        '...hlllllllmd...',
        '..hllWlllWlmmd..',
        '..hllWlllWmmmd..',
        '..hllWlllWmmmd..',
        '..lmhkhhhkhhmd..',
        '..lmlllllllmmd..',
        '..lmlWmmmWmldd..',
        '..lmlWmmmWmldd..',
        '..lmlmmmmmmldd..',
        '..lmddddddddDd..',
        '...mmmmmmmddd...',
        '................',
    ]
    save('backpack', render(rows, pal, mats))

if __name__ == '__main__':
    note(); wallpaper_scrap(); cloth_scrap(); backpack()
