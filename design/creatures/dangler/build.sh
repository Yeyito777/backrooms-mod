#!/bin/sh
# Rebuild the Dangler: model + animations, box-UV layout, texture. (CUBE_SOCKET set, cube on PATH)
set -e
D=$(cd "$(dirname "$0")" && pwd)
python3 "$D/make_model.py" | cube entity set backrooms:dangler
cube entity uvpack backrooms:dangler --map "$D/uv-map.png"
python3 "$D/paint.py"
