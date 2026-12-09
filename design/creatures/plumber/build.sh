#!/bin/sh
# Rebuilds the Plumber from scratch: model + animations, box-UV layout, skin, then the Java model classes.
# Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:plumber >/dev/null
$CUBE entity uvpack backrooms:plumber --size 128x64 >/dev/null
python3 paint.py
python3 wrench.py
$CUBE entity export backrooms:plumber --package com.yeyito.backrooms.client.entity.plumber --dir "$(cd ../../.. && pwd)/src/client/java"
