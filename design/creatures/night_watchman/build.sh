#!/bin/sh
# Rebuilds the Night Watchman from scratch: model + animations, box-UV layout, skin, then the Java model classes.
# Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:night_watchman >/dev/null
$CUBE entity uvpack backrooms:night_watchman --size 128x64 >/dev/null
python3 paint.py
$CUBE entity export backrooms:night_watchman --package com.yeyito.backrooms.client.entity.night_watchman --dir "$(cd ../../.. && pwd)/src/client/java"
