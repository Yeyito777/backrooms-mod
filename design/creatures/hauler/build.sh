#!/bin/sh
# Rebuilds the Hauler from scratch: model + animations, box-UV layout, skin, eyeshine and spawn egg, then the Java
# model classes. Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:hauler >/dev/null
$CUBE entity uvpack backrooms:hauler >/dev/null
python3 paint.py
$CUBE entity export backrooms:hauler --package com.yeyito.backrooms.client.entity.hauler --dir "$(cd ../../.. && pwd)/src/client/java"
