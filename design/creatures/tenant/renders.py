#!/usr/bin/env python3
"""Every render of the Tenant, as cube commands: `python3 renders.py [OUT_DIR] | cube batch`.

Stage views (tools/stage.py) with the Tenant alone in each spot it is met, the turnaround sheet with vanilla
references, and each animation as a ticks sheet and a GIF. OUT_DIR defaults to this directory.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '../tools'))
import stage  # noqa: E402

ID = 'backrooms:tenant'
EYE = '0 2.12 0'


def cam(pos, look, path, w=960, h=540):
    return [f'camera pos {pos}', f'camera lookat {look}', f'render {path} {w} {h}']


def main(out):
    o = lambda n: os.path.join(out, n)  # noqa: E731
    L = [f'render entity {o("sheet.png")} {ID},minecraft:enderman,minecraft:creaking '
         f'--views scale,front,three,side,back --cell 300']

    # the spots, one Tenant at a time, in the game's Level 0 light and fog
    spots = [
        ('lit', f'scene entity 0 1 -5 {ID} --anim idle --time 4.5', [('lit', None)]),
        ('wall', f'scene entity -6.2 1 -5 {ID} --yaw 90 --anim idle --time 1', [
            ('wall', (EYE, '-6 1.6 -5')),                                  # looking left into the lit room
            ('wall-near', ('-3 2.12 -2', '-6.2 1.7 -5'))]),               # closer, along the wall
        ('dim', f'scene entity -3 1 -10 {ID} --anim idle --time 4.5', [('dim', None)]),
        ('far', f'scene entity 0 1 -20 {ID} --anim idle', [('far', None)]),
        ('close', f'scene entity 0 1 -2.5 {ID} --yaw 180 --anim turn_head --time 3', [('close', None)]),
        # facing the west wall, its right is north: the player behind-right sees turn_head, behind-left turn_head_left
        ('wall-turned', f'scene entity -6.2 1 -5 {ID} --yaw 90 --anim turn_head --time 3', [
            ('wall-turned', ('-2.5 2.12 -8', '-6.2 1.7 -5'))]),
        ('wall-turned-left', f'scene entity -6.2 1 -5 {ID} --yaw 90 --anim turn_head_left --time 3', [
            ('wall-turned-left', ('-3 2.12 -2', '-6.2 1.7 -5'))]),
    ]
    for _, ent, views in spots:
        L += stage.setup([ent])
        for name, pl in views:
            if pl is None:
                L += stage.views(o('stage'), [name])
            else:
                L += cam(pl[0], pl[1], o(f'stage-{name}.png'))

    # animations, in a plain view from the front three-quarter
    anims = [('idle', 0, 160, 10, 30), ('walk', 0, 32, 2, 70), ('turn_head', 0, 60, 4, 30),
             ('turn_head_left', 0, 60, 4, 30)]   # walk from the side
    L += ['scene clear', 'grid on', 'bg #303030', 'light off', 'light fog off', 'camera fov 40']
    for a, t0, t1, step, yaw in anims:
        L += [f'show entity {ID} --anim {a}', f'camera orbit {yaw} 8 5.2', 'camera lookat 0 1.35 0', 'anim pause',
              f'render ticks {o(f"anim-{a}-ticks.png")} --from {t0} --to {t1} --step {step} --cell 240x340 --cols 9',
              f'render gif {o(f"anim-{a}.gif")} 300 420 --from {t0} --to {t1} --step {max(1, step // 2)}']
    # turn_head from behind, as the player sees it (it faces the wall, the player is behind it)
    for a, yaw in (('turn_head', 200), ('turn_head_left', 160)):        # each from behind its own shoulder
        L += [f'show entity {ID} --anim {a}', f'camera orbit {yaw} 8 5.2', 'camera lookat 0 1.5 0',
              f'render ticks {o(f"anim-{a}-back-ticks.png")} --from 0 --to 60 --step 5 --cell 240x340 --cols 7']
    print('\n'.join(L))


if __name__ == '__main__':
    main(os.path.abspath(sys.argv[1]) if len(sys.argv) > 1 else HERE)
