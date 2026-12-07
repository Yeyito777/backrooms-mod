"""Vanilla 26.3 client assets (font, GUI sprites, items, skins), extracted once from the Fabric Loom cache."""
import os, zipfile
JAR = os.path.expanduser('~/.gradle/caches/fabric-loom/26.3/minecraft-client.jar')
CACHE = os.path.expanduser('~/.cache/backrooms-design/mc')
ASSETS = CACHE + '/assets/minecraft'
OUT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RESEARCH = os.path.join(OUT, 'research')   # earlier block/level modelling rounds (screenshots used as backgrounds)
if not os.path.exists(ASSETS + '/textures/font/ascii.png'):
    with zipfile.ZipFile(JAR) as z:
        for n in z.namelist():
            if n.startswith(('assets/minecraft/textures/font/', 'assets/minecraft/textures/gui/',
                             'assets/minecraft/textures/item/', 'assets/minecraft/textures/entity/player/')):
                z.extract(n, CACHE)
