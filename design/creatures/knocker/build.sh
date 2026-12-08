#!/bin/sh
# Rebuild the Knocker: model + animations, box-UV layout, texture. (CUBE_SOCKET set)
set -e
D=$(cd "$(dirname "$0")" && pwd)
C=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 "$D/make_model.py" | $C entity set backrooms:knocker
$C entity uvpack backrooms:knocker --map "$D/uv-map.png"
python3 "$D/paint.py"
