#!/bin/sh
# Rebuilds the Bellows from scratch: model + animations, box-UV layout, skin and glow, then the Java model classes.
# Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:bellows >/dev/null
$CUBE entity uvpack backrooms:bellows >/dev/null
python3 paint.py
$CUBE entity export backrooms:bellows --package com.yeyito.backrooms.client.entity.bellows --dir "$(cd ../../.. && pwd)/src/client/java"
