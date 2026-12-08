#!/bin/sh
# Rebuilds the Burnout from scratch: model + animations, box-UV layout, skin, glow layers and spawn egg, then the
# Java model classes. Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
python3 model.py | cube entity set backrooms:burnout >/dev/null
cube entity uvpack backrooms:burnout >/dev/null
python3 paint.py
cube entity export backrooms:burnout --package com.yeyito.backrooms.client.entity.burnout --dir "$(cd ../../.. && pwd)/src/client/java"
