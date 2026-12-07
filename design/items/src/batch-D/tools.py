"""crowbar, box_cutter: handheld tools, tip to the top right."""
from common import render, save

RED = {'mats': {'red': ('#6a1812', '#3e0e0a'), 'steel': ('#5e5e5e', '#353535')}}

def crowbar():
    pal = {
        'h': ('#d24a36', 'red'), 'R': ('#a8281e', 'red'), 'r': ('#7e1c16', 'red'),
        'S': ('#d8d8d8', 'steel'), 's': ('#a8a8a8', 'steel'), 'k': ('#828282', 'steel'),
    }
    rows = [
        '................',
        '...........hRR..',
        '..........hR..R.',
        '.........hR...R.',
        '.........hR..S..',
        '........hR......',
        '.......hR.......',
        '......hR........',
        '.....sR.........',
        '....hR..........',
        '...hr...........',
        '..hR............',
        '.Sk.............',
        'Sk..............',
        '................',
        '................',
    ]
    save('crowbar', render(rows, pal, RED['mats']))

def box_cutter():
    pal = {
        'y': ('#f2cc3a', 'yel'), 'Y': ('#d6a824', 'yel'), 'b': ('#a87e18', 'yel'), 'H': ('#fbe68a', 'yel'),
        'g': ('#4a4a4a', 'grip'), 'G': ('#6e6e6e', 'grip'),
        'S': ('#ffffff', 'steel'), 'L': ('#d8d8d8', 'steel'), 'l': ('#a8a8a8', 'steel'), 'm': ('#828282', 'steel'),
    }
    mats = {'yel': ('#7a5c10', '#4e3a0a'), 'grip': ('#2a2a2a', '#1a1a1a'), 'steel': ('#5e5e5e', '#353535')}
    rows = [
        '................',
        '.............S..',
        '............SL..',
        '...........SLl..',
        '..........SLm...',
        '.........yYb....',
        '........Hgb.....',
        '.......yGYb.....',
        '......yYYb......',
        '.....yYYb.......',
        '....yYYb........',
        '...yYYb.........',
        '..yYbb..........',
        '..Ybb...........',
        '................',
        '................',
    ]
    save('box_cutter', render(rows, pal, mats))

if __name__ == '__main__':
    crowbar(); box_cutter()
