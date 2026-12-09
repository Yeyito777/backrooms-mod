#!/bin/sh
# Rebuilds the Lagger from scratch: model + animations, box-UV layout, skin, then the Java model classes.
# Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:lagger >/dev/null
$CUBE entity uvpack backrooms:lagger >/dev/null
python3 paint.py
$CUBE entity export backrooms:lagger --package com.yeyito.backrooms.client.entity.lagger --dir "$(cd ../../.. && pwd)/src/client/java"
