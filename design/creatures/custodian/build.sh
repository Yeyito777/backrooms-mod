#!/bin/sh
# Rebuilds the Custodian from scratch: model + animations, box-UV layout, skin and spawn egg, then the Java model
# classes. Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
CUBE=${CUBE:-$HOME/Workspace/exocortex/helper-tools/cube/cube}
python3 model.py | $CUBE entity set backrooms:custodian >/dev/null
$CUBE entity uvpack backrooms:custodian --size 128x64 >/dev/null
python3 paint.py
$CUBE entity export backrooms:custodian --package com.yeyito.backrooms.client.entity.custodian --dir "$(cd ../../.. && pwd)/src/client/java"
