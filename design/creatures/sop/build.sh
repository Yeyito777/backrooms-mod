#!/bin/sh
# Regenerate backrooms:sop: model + animations, box-UV layout, texture. Needs a cube server on $CUBE_SOCKET.
set -e
cd "$(dirname "$0")"
python3 gen_model.py | cube entity set backrooms:sop
cube entity uvpack backrooms:sop --size 128x64 >/dev/null
python3 paint.py
cube reload >/dev/null
