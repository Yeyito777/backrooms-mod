"""Bakes the title screen's lit room (design/tools/menus.py scene() at full light) into the mod's textures.
The flicker is applied at runtime by tinting. python3 tools/gen_title_room.py"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'design', 'tools'))
import menus
out = os.path.join(HERE, '..', 'src/main/resources/assets/backrooms/textures/gui/title')
os.makedirs(out, exist_ok=True)
im = menus.scene(0, 1.0).convert('RGB')
im.save(os.path.join(out, 'room.png'), optimize=True)
print(im.size, os.path.getsize(os.path.join(out, 'room.png')))
