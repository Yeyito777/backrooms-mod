#!/bin/sh
# Rebuilds the Boilerman from scratch: model + animations, box-UV layout, skin + glow + egg, the Heart's sprite, then
# the Java model classes.
# Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:boilerman >/dev/null
$CUBE entity uvpack backrooms:boilerman --size 256x128 >/dev/null
python3 paint.py
[ -f heart.py ] && python3 heart.py
$CUBE entity export backrooms:boilerman --package com.yeyito.backrooms.client.entity.boilerman --dir "$(cd ../../.. && pwd)/src/client/java"
