#!/bin/sh
# Rebuilds the Stowaway from scratch: model + animations, box-UV layout, skin, eyeshine layer and spawn egg, then the
# Java model classes. Needs a cube server: CUBE_SOCKET=/tmp/cube-NAME.sock cube serve --headless --project <repo>/src/main/resources
set -e
cd "$(dirname "$0")"
python3 model.py | cube entity set backrooms:stowaway >/dev/null
cube entity uvpack backrooms:stowaway >/dev/null
python3 paint.py
cube entity export backrooms:stowaway --package com.yeyito.backrooms.client.entity.stowaway --dir "$(cd ../../.. && pwd)/src/client/java"
