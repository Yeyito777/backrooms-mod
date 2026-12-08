#!/bin/sh
# Rebuilds the Linesman from scratch: model + animations, box-UV layout, skin, glow layers and spawn egg, then the Java
# model classes. Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:linesman >/dev/null
$CUBE entity uvpack backrooms:linesman >/dev/null
python3 paint.py
$CUBE entity export backrooms:linesman --package com.yeyito.backrooms.client.entity.linesman --dir "$(cd ../../.. && pwd)/src/client/java"
