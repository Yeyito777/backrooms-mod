"""scrap_metal, pipe_patch."""
import math
from PIL import Image, ImageDraw
from common import render, save

def poly_mask(pts):
    im = Image.new('L', (16, 16), 0)
    ImageDraw.Draw(im).polygon(pts, fill=1)
    return [[im.getpixel((x, y)) for x in range(16)] for y in range(16)]

def side(p, a, b):
    return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0])

def scrap_metal():
    """a bent, drilled strip of sheet steel in front of a creased, jagged offcut plate."""
    pal = {
        'w': ('#ffffff', 'steel'), 'L': ('#d8d8d8', 'steel'), 'l': ('#a8a8a8', 'steel'), 'm': ('#828282', 'steel'),
        'd': ('#727272', 'steel'), 'o': ('#5e5e5e', 'steel'), 'O': ('#353535', 'steel'),
    }
    mats = {'steel': ('#5e5e5e', '#353535')}
    rows = [
        '................',
        '......Llm.LL....',
        '......LlmOlLLL..',
        '......LOmOlllll.',
        '.....LlmOlllll..',
        '.....LlmOllllll.',
        '.....LlmOLLLLL..',
        '....LwlmOmmmmmm.',
        '...LllmOdmmdmmm.',
        '..LlmmOdmmmmmm..',
        '.LlOmOdmmmmmm...',
        '.LlmO.ddmmmd....',
        'LlmO....ddm.....',
        'lmO.............',
        '................',
        '................',
    ]
    save('scrap_metal', render(rows, pal, mats))

def pipe_patch():
    """a rolled-up black rubber sheet lying on its side, held by a steel worm-drive hose clamp.
    Left: the roll's open end (cut edge catches light, dark core); right: the sheet's last-wrap seam."""
    pal = {
        'H': ('#5c5c62', 'rubber'), 'h': ('#48484e', 'rubber'), 'm': ('#38383c', 'rubber'), 'd': ('#2a2a2e', 'rubber'),
        'k': ('#1c1c20', 'rubber'),
        'w': ('#ffffff', 'steel'), 'L': ('#d8d8d8', 'steel'), 'l': ('#a8a8a8', 'steel'), 's': ('#828282', 'steel'),
        'S': ('#5e5e5e', 'steel'),
    }
    mats = {'rubber': ('#141416', '#0a0a0c'), 'steel': ('#3a3a3a', '#242424')}
    rows = [
        '................',
        '................',
        '......wLls......',
        '......LSSs......',
        '..HH..Llls......',
        '.HmmHhhLlhhhhh..',
        'HmkkmHHLlHHHmHh.',
        'HmkkmhhLlhhhkhm.',
        'HmkkmmmLlmmmkmm.',
        'Hmkkmmmlsmmmkmd.',
        'HmmmmddlsdddkdD.',
        '.HmmHddlsdddkd..',
        '..HH.kkSskkkk...',
        '.......ss.......',
        '................',
        '................',
    ]
    pal['D'] = ('#222226', 'rubber')
    save('pipe_patch', render(rows, pal, mats))

if __name__ == '__main__':
    scrap_metal(); pipe_patch()
